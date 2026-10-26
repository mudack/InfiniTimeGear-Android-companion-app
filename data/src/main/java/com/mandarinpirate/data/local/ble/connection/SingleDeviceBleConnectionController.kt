package com.mandarinpirate.data.local.ble.connection

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import com.mandarinpirate.data.local.ble.compat.BluetoothStatusCodes
import com.mandarinpirate.data.local.ble.compat.CompatBluetoothGattCallback
import com.mandarinpirate.data.local.ble.compat.compatWriteCharacteristic
import com.mandarinpirate.data.local.ble.compat.compatWriteDescriptor
import com.mandarinpirate.data.local.ble.gatt.GattClient
import com.mandarinpirate.data.local.ble.models.DescriptorStatus
import com.mandarinpirate.data.local.ble.models.EnableGattNotificationStates
import com.mandarinpirate.data.local.ble.models.EnabledGattNotificationKey
import com.mandarinpirate.data.local.ble.models.GattNotification
import com.mandarinpirate.data.utilConnectGatt
import com.mandarinpirate.domain.models.BleConnectionState
import com.mandarinpirate.domain.models.BluetoothDevice
import com.mandarinpirate.domain.repos.BleConnectionController
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okio.IOException
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

@SuppressLint("MissingPermission")
class SingleDeviceBleConnectionController(
    private val bluetoothAdapter: BluetoothAdapter,
    private val context: Context,
    private val isDebug: Boolean = true
) : BleConnectionController, GattClient {

    /** Hints for my self
     * do not lock the coroutine with a long operation
     * always check a state in locked operation if there is long operation
     */
    private val _connectionState =
        MutableStateFlow<BleConnectionState>(BleConnectionState.Disconnected)

    override val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val connectionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectionMutex = Mutex()

    private var pendingDiscoverStatus: CompletableDeferred<Int>? = null
    private var activeDevice: BluetoothDevice? = null
    private var actualGatt: BluetoothGatt? = null
    private var reconnectEnabled = false
    private val events = Channel<BleEvents>(Channel.Factory.UNLIMITED)

    init {
        connectionScope.launch {
            for (event in events) {
                try {
                    handleEvent(event)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to handle BLE event: $event", e)
                }
            }
        }
    }

    private val bluetoothGattCallback = object : CompatBluetoothGattCallback() {
        override fun onServicesDiscovered(currentGatt: BluetoothGatt?, status: Int) {
            if (currentGatt !== actualGatt) {
                val msg = "Service discovery failed currentGatt is not actualGatt"
                pendingDiscoverStatus?.completeExceptionally(IllegalStateException(msg))
                Log.e(TAG, msg)
                return
            }
            Log.d(TAG, "Discovery status: $status")
            Log.d(TAG, "Device: ${currentGatt?.device?.name}")

            if (status != BluetoothGatt.GATT_SUCCESS || currentGatt == null) {
                val msg = "Service discovery failed"
                pendingDiscoverStatus?.completeExceptionally(IllegalStateException(msg))
                Log.e(TAG, msg)
                return
            }
            pendingDiscoverStatus?.complete(status)
            if (isDebug) {
                currentGatt.services.forEach { service ->
                    Log.d(TAG, "Service: ${service.uuid}")

                    service.characteristics.forEach { characteristic ->
                        Log.d(TAG, "  Characteristic: ${characteristic.uuid}")
                    }
                }

                val batteryService =
                    currentGatt.getService(UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb"))

                if (batteryService == null) {
                    Log.e(TAG, "Battery service NOT FOUND")
                    return
                }
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt?,
            characteristic: BluetoothGattCharacteristic?,
            status: Int
        ) {
            if (gatt !== actualGatt) return
            pendingWriteCharacteristicStatus?.complete(status)
            pendingWriteCharacteristicStatus = null
        }

        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            // TODO: Handle failed event delivery if the channel is closed or trySend() fails.
            when (newState) {
                BluetoothProfile.STATE_CONNECTED ->
                    events.trySend(BleEvents.Connected(gatt))

                BluetoothProfile.STATE_DISCONNECTED ->
                    events.trySend(BleEvents.Disconnected(gatt, status))
            }
        }

        override fun onCharacteristicChangedCompat(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (gatt !== actualGatt) return
            val emitStatus = _notifications.tryEmit(GattNotification(characteristic.uuid, value))
            if (!emitStatus) Log.w(
                TAG,
                "_notifications : SharedFlow's buffer is overflow so _notifications.tryEmit returned false"
            )
        }

        override fun onDescriptorWrite(
            currentGatt: BluetoothGatt?,
            descriptor: BluetoothGattDescriptor?,
            status: Int
        ) {
            when {
                currentGatt !== actualGatt -> {
                    val msg = "onDescriptorWrite currentGatt !== actualGatt"
                    Log.w(TAG, msg)
                    pendingDescriptorWriteStatus?.completeExceptionally(IllegalStateException(msg))
                    return
                }

                descriptor == null -> {
                    val msg = "onDescriptorWrite descriptor == null"
                    Log.w(TAG, msg)
                    pendingDescriptorWriteStatus?.completeExceptionally(IllegalStateException(msg))
                    return
                }

                else -> pendingDescriptorWriteStatus?.complete(DescriptorStatus(descriptor, status))
            }
        }


        override fun onCharacteristicReadCompat(
            characteristic: BluetoothGattCharacteristic?,
            value: ByteArray?,
            status: Int,
            isDeprecatedCallback: Boolean
        ) {
            Log.i(
                TAG,
                "uuid ${characteristic?.uuid}\tvalue ${value?.toString(Charsets.UTF_8)}\tisDeprecated $isDeprecatedCallback"
            )
            if (status == BluetoothGatt.GATT_SUCCESS && value != null) {
                pendingReadCharacteristic?.complete(value)
            } else {
                pendingReadCharacteristic?.completeExceptionally(IOException("GATT read failed: $status"))
            }
            pendingReadCharacteristic = null
        }
    }


    private suspend fun handleEvent(event: BleEvents) {
        when (event) {
            BleEvents.BluetoothEnabled -> onBluetoothEnabled()
            BleEvents.BluetoothDisabled -> onBluetoothDisabled()
            is BleEvents.Connected -> onConnected(event.gatt)
            is BleEvents.Disconnected -> onDisconnected(event.gatt, event.status)
        }
    }


    private var isBluetoothStateReceiverRegistered: Boolean = false
    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != BluetoothAdapter.ACTION_STATE_CHANGED) return

            // TODO: Handle failed event delivery if the channel is closed or trySend() fails.
            when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)) {
                BluetoothAdapter.STATE_TURNING_OFF,
                BluetoothAdapter.STATE_OFF,
                BluetoothAdapter.STATE_TURNING_ON -> events.trySend(BleEvents.BluetoothDisabled)

                BluetoothAdapter.STATE_ON -> events.trySend(BleEvents.BluetoothEnabled)
            }
        }
    }

    override suspend fun connect(
        device: BluetoothDevice,
        reconnectEnabled: Boolean
    ) {
        connectionMutex.withLock {
            closeCurrentGattLocked()
            activeDevice = device
            this@SingleDeviceBleConnectionController.reconnectEnabled = reconnectEnabled
            registerBluetoothStateReceiverLocked()
        }
        connectToActiveDevice()
    }

    private suspend fun connectToActiveDevice() {
        val device: BluetoothDevice = connectionMutex.withLock {
            if (activeDevice == null) {
                _connectionState.value =
                    BleConnectionState.UndefinedBehavior("somehow active device is null")
            }
            activeDevice ?: return
        }

        if (!bluetoothAdapter.isEnabled) {
            _connectionState.value = BleConnectionState.WaitingForBluetooth
            return
        }

        _connectionState.value = BleConnectionState.Connecting

        val remoteDevice: android.bluetooth.BluetoothDevice = runCatching {
            bluetoothAdapter.getRemoteDevice(device.macAddress)
        }.getOrElse {
            Log.e(TAG, "Unable to resolve the Bluetooth device", it)
            _connectionState.value = BleConnectionState.CantResolveTheDevice
            return
        }

        val currentActiveDevice = connectionMutex.withLock { activeDevice }

        if (device.macAddress != currentActiveDevice?.macAddress) {
            val msg =
                "Connection attempt is no longer current, race condition $device != $currentActiveDevice"
            Log.e(TAG, msg)
            return
        }

        val gatt = runCatching {
            remoteDevice.utilConnectGatt(
                context = context,
                autoConnect = false,
                bluetoothGattCallback = bluetoothGattCallback
            )
        }.getOrElse {
            val msg = "Unable to start the GATT connection"
            Log.e(TAG, msg, it)
            _connectionState.value = BleConnectionState.UnableToStartGattConnection
            return
        }
// TODO: Handle the race where a GATT callback arrives before currentGatt is assigned.
        connectionMutex.withLock {
            if (activeDevice?.macAddress != remoteDevice.address) {
                gatt?.close()
                val msg =
                    "addresses of remote device and active device are not the same, race condition?"
                Log.e(TAG, msg)
                return
            }
            actualGatt = gatt
        }
    }


    override suspend fun disconnect() {
        connectionMutex.withLock {
            activeDevice = null
            reconnectEnabled = false
            closeCurrentGattLocked()
            unregisterBluetoothStateReceiverLocked()
        }
        _connectionState.value = BleConnectionState.Disconnected

    }

    private fun closeCurrentGattLocked() { //make sure this func is called into locked blocks by mutex
        actualGatt?.run {
            disconnect()//todo move it out of mutex lock properly
            close()//todo move it out of mutex lock properly
        }
        actualGatt = null
    }

    private suspend fun onConnected(gatt: BluetoothGatt) {
        val isCurrent = connectionMutex.withLock {
            gatt === actualGatt
        }

        if (!isCurrent) {
            gatt.close()
            return
        }
        pendingDiscoverStatus = CompletableDeferred()
        val isDiscoverInitSuccessful = gatt.discoverServices()
        if (isDiscoverInitSuccessful) Log.i(
            TAG,
            "discoverServices Gatt service discovering has started"
        )
        else Log.i(TAG, "discoverServices Failed initialization ")
        _connectionState.value = BleConnectionState.Connected
    }

    private suspend fun onDisconnected(gatt: BluetoothGatt, status: Int) {
        val wasCurrent = connectionMutex.withLock {
            if (gatt !== actualGatt) false
            else {
                actualGatt = null
                true
            }
        }

        gatt.close()
        if (wasCurrent)
            _connectionState.value = BleConnectionState.Disconnected
        //in the future i could parse status and show it in the state
    }


    private fun registerBluetoothStateReceiverLocked() {
        if (isBluetoothStateReceiverRegistered) return

        ContextCompat.registerReceiver(
            context,
            bluetoothStateReceiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isBluetoothStateReceiverRegistered = true
    }

    private fun unregisterBluetoothStateReceiverLocked() {
        if (!isBluetoothStateReceiverRegistered) return

        context.unregisterReceiver(bluetoothStateReceiver)
        isBluetoothStateReceiverRegistered = false
    }

    private suspend fun onBluetoothDisabled() {
        connectionMutex.withLock {
            if (activeDevice == null) return
            actualGatt?.close()
            actualGatt = null
            _connectionState.value = BleConnectionState.WaitingForBluetooth
        }
    }

    private suspend fun onBluetoothEnabled() {
        val shouldReconnect = connectionMutex.withLock {
            activeDevice != null && reconnectEnabled
        }
        if (shouldReconnect) {
            _connectionState.value = BleConnectionState.Reconnecting
            connectToActiveDevice()
        }
    }

    //it's would be better if i moved the code below to another class!!!
    //But it can be complicated to keep same instance of BluetoothGatt object
    //so for now i prefer to do it in the one class

    private val operationMutex = connectionMutex

    private var pendingReadCharacteristic: CompletableDeferred<ByteArray>? = null
    private var pendingWriteCharacteristicStatus: CompletableDeferred<Int>? = null
    private var pendingDescriptorWriteStatus: CompletableDeferred<DescriptorStatus>? = null

    private val enabledNotification = mutableSetOf<EnabledGattNotificationKey>()
    private val _notifications = MutableSharedFlow<GattNotification>(
        replay = 0,
        extraBufferCapacity = 64
    )

    private val notifications: SharedFlow<GattNotification> =
        _notifications.asSharedFlow()

    override suspend fun readCharacteristic(
        serviceUUID: UUID,
        characteristicUUID: UUID
    ): ByteArray =
        operationMutex.withLock { //todo check whether shall i use separated mutex such as operationMutex or connectionMutex bcs despite names, both has async access to the actualGatt...
            pendingReadCharacteristic = CompletableDeferred<ByteArray>()
            val service = actualGatt!!.getService(serviceUUID)//todo remove !! operator
            val characteristic =
                service.getCharacteristic(characteristicUUID) //todo remove !! operator
            val isInitiatedSuccessful =
                actualGatt!!.readCharacteristic(characteristic) //todo remove !! operator
            if (!isInitiatedSuccessful) throw IllegalStateException("readCharacteristic init failed")
            return pendingReadCharacteristic!!.await() //todo remove !! operator
        }

    @SuppressLint("MissingPermission")
    override suspend fun enableNotifications(
        serviceUUID: UUID,
        characteristicUUID: UUID,
        descriptorUUID: UUID
    ): EnableGattNotificationStates {
        val discoveryStatus = withTimeoutOrNull(DISCOVERY_TIMEOUT_MS) { pendingDiscoverStatus!!.await() }
        Log.i(TAG, "enableNotifications await discoveryStatus = $discoveryStatus")
        if (discoveryStatus == null) return EnableGattNotificationStates.TimeoutException
        if(discoveryStatus != BluetoothStatusCodes.SUCCESS.code) return EnableGattNotificationStates.UndefinedBehaviour //discovery failure
        operationMutex.withLock {
            Log.i(TAG, "enableNotification getting gatt")
            val gatt = actualGatt!! //todo solve null exception

            Log.i(TAG, "enableNotification getting service by UUID $serviceUUID")
            val service = gatt.getService(serviceUUID)!!  //todo remove !! operator

            Log.i(TAG, "enableNotification getting characteristic by UUID $characteristicUUID")
            val characteristic =
                service.getCharacteristic(characteristicUUID)

            val currentGattNotificationKey = EnabledGattNotificationKey(
                serviceUUID,
                service.instanceId,
                characteristicUUID,
                characteristic.instanceId
            )

            val isCurrentNotificationEnabled =
                enabledNotification.contains(currentGattNotificationKey)
            if (isCurrentNotificationEnabled) {
                Log.i(TAG, "enableNotification EnableGattNotificationStates.AlreadyEnabled")
                return EnableGattNotificationStates.AlreadyEnabled(
                    notifications
                )
            }

            Log.i(TAG, "enableNotification getting descriptor by UUID $descriptorUUID")
            val descriptor: BluetoothGattDescriptor? = characteristic.getDescriptor(descriptorUUID)
            if (descriptor == null) {
                Log.w(
                    TAG,
                    "enableNotification descriptor == null no descriptor with UUID $descriptorUUID was found"
                )
                return EnableGattNotificationStates.NoDescriptorWithTheGivenUUIDWasFound(
                    descriptorUUID
                )
            }

            pendingDescriptorWriteStatus = CompletableDeferred()
            if (!gatt.setCharacteristicNotification(
                    characteristic,
                    true
                )
            ) {
                Log.w(TAG, "enableNotification RequestedNotificationStatusSetFailure")
                return EnableGattNotificationStates.RequestedNotificationStatusSetFailure
            }


            Log.w(TAG, "enableNotification writing descriptor")
            gatt.compatWriteDescriptor(
                descriptor,
                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            )
            val descriptorWriteStatus =
                withTimeoutOrNull(DESCRIPTOR_WRITE_TIMEOUT_MS) { //can return null cause of timeout, it solves problem with deadlock
                    pendingDescriptorWriteStatus?.await() //not null guarantee by mutex and set the value into it higher
                }
            val isDescriptorWriteTimeOut = descriptorWriteStatus == null
            if (isDescriptorWriteTimeOut) {
                Log.w(TAG, "enableNotification TimeOut")
                return EnableGattNotificationStates.TimeoutException
            } else {
                Log.w(
                    TAG, "enableNotification pendingDescriptorWriteStatus: $descriptorWriteStatus"
                )
                if (descriptorWriteStatus.status == BluetoothStatusCodes.SUCCESS.code) {
                    enabledNotification.add(currentGattNotificationKey)
                    return EnableGattNotificationStates.Success(notifications)
                } else return EnableGattNotificationStates.UndefinedBehaviour
            }
        }
    }

    override suspend fun writeCharacteristic(
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray,
        writeType: Int
    ) {//todo not finished yet
        operationMutex.withLock {
            pendingWriteCharacteristicStatus = CompletableDeferred()
            actualGatt!!.compatWriteCharacteristic(
                characteristic,
                value,
                writeType
            )//todo solve null exception
            pendingWriteCharacteristicStatus?.await()
        }
    }


    companion object {
        const val TAG = "MyBleRepoImpl"

        private const val DESCRIPTOR_WRITE_TIMEOUT_MS = 5_000L
        private const val DISCOVERY_TIMEOUT_MS = 5_000L
    }
}