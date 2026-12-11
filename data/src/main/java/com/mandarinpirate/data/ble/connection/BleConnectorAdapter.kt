package com.mandarinpirate.data.ble.connection

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import com.mandarinpirate.data.ble.gatt.PineTimeBleManager
import com.mandarinpirate.domain.models.BleConnectionState
import com.mandarinpirate.domain.models.BluetoothDevice
import com.mandarinpirate.domain.models.FailureReason
import com.mandarinpirate.domain.repos.BleConnector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import no.nordicsemi.android.ble.callback.FailCallback
import no.nordicsemi.android.ble.exception.BluetoothDisabledException
import no.nordicsemi.android.ble.exception.DeviceDisconnectedException
import no.nordicsemi.android.ble.exception.InvalidRequestException
import no.nordicsemi.android.ble.exception.RequestFailedException
import no.nordicsemi.android.ble.ktx.state.ConnectionState
import no.nordicsemi.android.ble.ktx.stateAsFlow
import no.nordicsemi.android.ble.ktx.suspend
import android.bluetooth.BluetoothDevice as AndroidBluetoothDevice

private const val TAG = "BleConnectorAdapter"
private const val CONNECT_RETRY_COUNT = 3
private const val CONNECT_RETRY_DELAY_MS = 100
private const val RECONNECT_PAUSE_MS = 2_000L
private const val RESUBSCRIBE_RECONNECT_DELAY_MS = 1_000L
private const val MAX_RESUBSCRIBE_FAILURES = 3

class BleConnectorAdapter(
    private val context: Context,
    private val bluetoothManager: BluetoothManager,
    private val manager: PineTimeBleManager
) : BleConnector {

    private data class Session(
        val connection: ConnectionContext = ConnectionContext(),
        val permissionDenied: Boolean = false,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val session = MutableStateFlow(
        Session(ConnectionContext(bluetoothEnabled = isBluetoothEnabled()))
    )
    private val managerStates = manager.stateAsFlow()

    // guarded by `this`
    private var target: AndroidBluetoothDevice? = null
    private var connectJob: Job? = null
    private var isReceiverRegistered = false

    override val connectionState: StateFlow<BleConnectionState> =
        combine(managerStates, session) { state, current -> toConnectionState(state, current) }
            .onEach { state ->
                if (state == BleConnectionState.ConnectedAndReady) {
                    updateContext { copy(wasReadyInThisSession = true, resubscribeFailureCount = 0) }
                }
            }
            .stateIn(scope, SharingStarted.Eagerly, BleConnectionState.Disconnected)

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)) {
                BluetoothAdapter.STATE_OFF -> updateContext { copy(bluetoothEnabled = false) }
                BluetoothAdapter.STATE_ON -> {
                    updateContext { copy(bluetoothEnabled = true) }
                    // Turning Bluetooth off resets Android's autoConnect.
                    if (!session.value.connection.resubscribeGaveUp) restartConnectJob()
                }
            }
        }
    }

    init {
        scope.launch {
            managerStates.collect { state ->
                // disconnect() from initialize() cancels Nordic's autoConnect, so reconnect here.
                val reconnectEnabled = session.value.connection.reconnectEnabled
                if (state is ConnectionState.Disconnected && manager.resubscribeFailed && reconnectEnabled) {
                    var gaveUp = false
                    updateContext {
                        val count = resubscribeFailureCount + 1
                        gaveUp = count >= MAX_RESUBSCRIBE_FAILURES
                        copy(resubscribeFailureCount = count, resubscribeGaveUp = gaveUp)
                    }
                    if (!gaveUp) restartConnectJob(RESUBSCRIBE_RECONNECT_DELAY_MS)
                }
            }
        }
    }

    override suspend fun connect(device: BluetoothDevice, reconnectEnabled: Boolean) {
        val remote = bluetoothManager.adapter.getRemoteDevice(device.macAddress)
        synchronized(this) {
            target = remote
            session.value = Session(
                ConnectionContext(
                    hasTarget = true,
                    reconnectEnabled = reconnectEnabled,
                    bluetoothEnabled = isBluetoothEnabled()
                )
            )
            registerReceiver()
            restartConnectJob()
        }
    }

    override suspend fun disconnect() {
        synchronized(this) {
            updateContext { copy(hasTarget = false, userRequestedDisconnect = true) }
            target = null
            connectJob?.cancel()
            connectJob = null
            unregisterReceiver()
        }
        disconnectManager()
    }

    private fun toConnectionState(state: ConnectionState, current: Session): BleConnectionState {
        if (current.permissionDenied && current.connection.hasTarget) {
            return BleConnectionState.Failed(FailureReason.UNKNOWN)
        }
        val resubscribeFailed = manager.resubscribeFailed
        // Nordic still reports Ready before the disconnect queued by a failed subscription.
        val effectiveState =
            if (state == ConnectionState.Ready && resubscribeFailed) ConnectionState.Initializing else state
        return ConnectionStateMapper.map(
            effectiveState,
            current.connection.copy(resubscribeFailed = resubscribeFailed)
        )
    }

    /** Cancels the previous connection job and starts a new one, if there is a target. */
    @Synchronized
    private fun restartConnectJob(startDelayMs: Long = 0) {
        val remote = target ?: return
        connectJob?.cancel()
        connectJob = scope.launch {
            delay(startDelayMs)
            connectTo(remote)
        }
    }

    @SuppressLint("MissingPermission") // requested on the scan screen
    private suspend fun connectTo(remote: AndroidBluetoothDevice) {
        while (true) {
            session.first { it.connection.bluetoothEnabled }
            val reconnectEnabled = session.value.connection.reconnectEnabled
            try {
                // Nordic refuses to connect while another device is still connected.
                if (manager.isConnected && manager.bluetoothDevice != remote) disconnectManager()
                manager.connect(remote)
                    .useAutoConnect(reconnectEnabled)
                    .retry(CONNECT_RETRY_COUNT, CONNECT_RETRY_DELAY_MS)
                    .suspend()
                return
            } catch (e: RequestFailedException) {
                Log.w(TAG, "Connection failed, status ${e.status}")
                // Retrying is pointless: the device will not get the missing service.
                if (e.status == FailCallback.REASON_DEVICE_NOT_SUPPORTED) return
            } catch (e: DeviceDisconnectedException) {
                Log.w(TAG, "Device disconnected while connecting", e)
            } catch (e: BluetoothDisabledException) {
                Log.w(TAG, "Bluetooth was disabled while connecting", e)
            } catch (e: InvalidRequestException) {
                Log.w(TAG, "Invalid connection request", e)
            } catch (e: SecurityException) {
                Log.e(TAG, "BLUETOOTH_CONNECT is not granted", e)
                session.update { it.copy(permissionDenied = true) }
                return
            }
            if (!reconnectEnabled) return
            delay(RECONNECT_PAUSE_MS)
        }
    }

    @SuppressLint("MissingPermission") // requested on the scan screen
    private suspend fun disconnectManager() {
        try {
            manager.disconnect().suspend()
        } catch (e: RequestFailedException) {
            Log.w(TAG, "Disconnect failed, status ${e.status}")
        } catch (e: DeviceDisconnectedException) {
            Log.w(TAG, "Device is already disconnected", e)
        } catch (e: BluetoothDisabledException) {
            Log.w(TAG, "Bluetooth is disabled", e)
        } catch (e: InvalidRequestException) {
            Log.w(TAG, "Invalid disconnection request", e)
        } catch (e: SecurityException) {
            Log.e(TAG, "BLUETOOTH_CONNECT is not granted", e)
        }
    }

    private fun updateContext(change: ConnectionContext.() -> ConnectionContext) {
        session.update { it.copy(connection = it.connection.change()) }
    }

    private fun isBluetoothEnabled(): Boolean = bluetoothManager.adapter?.isEnabled == true

    private fun registerReceiver() {
        if (isReceiverRegistered) return
        ContextCompat.registerReceiver(
            context,
            bluetoothStateReceiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isReceiverRegistered = true
    }

    private fun unregisterReceiver() {
        if (!isReceiverRegistered) return
        context.unregisterReceiver(bluetoothStateReceiver)
        isReceiverRegistered = false
    }
}
