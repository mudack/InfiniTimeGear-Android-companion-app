package com.mandarinpirate.pinetimegear.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.mandarinpirate.domain.BleServiceManager
import com.mandarinpirate.domain.models.AutoConnectResult
import com.mandarinpirate.domain.models.BleConnectionState
import com.mandarinpirate.domain.models.BluetoothDevice
import com.mandarinpirate.domain.models.FailureReason
import com.mandarinpirate.domain.repos.BleConnector
import com.mandarinpirate.domain.repos.WatchBatteryRepo
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.screens._main_activity.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@AndroidEntryPoint
class BleForegroundService : Service() {

    @Inject
    lateinit var bleRepository: BleConnector

    @Inject
    lateinit var bleServiceManager: BleServiceManager

    @Inject
    lateinit var permissionNotifier: BlePermissionNotifier

    @Inject
    lateinit var watchBatteryRepo: WatchBatteryRepo

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val bleScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var isForegroundStarted = false

    override fun onCreate() {
        super.onCreate()
        createBleNotificationChannel()
        bleScope.launch {
            combine(bleRepository.connectionState, watchBatteryRepo.batteryLevel) { state, level ->
                state to level
            }.collectLatest { (connectionState, batteryLevel) ->
                updateNotification(connectionState, batteryLevel)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A null intent: the system restarted the sticky service. After an explicit stopService
        // ("Disconnect", "Delete") it does not, so a manual disconnect is not broken by this.
        if (intent == null) {
            reconnectAfterRestart(startId)
            return START_STICKY
        }

        val device = intent.toBluetoothDevice()
        if (intent.action != ACTION_CONNECT || device == null) {
            stopSelf(startId)
            return START_STICKY
        }

        val notification = createNotification(BleConnectionState.Connecting)
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            foregroundServiceTypeFlags
        )
        isForegroundStarted = true
        bleScope.launch { bleRepository.connect(device, reconnectEnabled = true) }

        return START_STICKY
    }

    /** On success a new intent with ACTION_CONNECT comes through startService. */
    private fun reconnectAfterRestart(startId: Int) {
        bleScope.launch {
            when (bleServiceManager.autoConnectSavedWatch()) {
                AutoConnectResult.Started -> Unit

                // Two background entries can race: the CDM wake-up (WatchPresenceService) has already
                // started the connection, then the system restarts the sticky service. The service is
                // already in the foreground, so stopSelf(startId) here would break that connection.
                AutoConnectResult.AlreadyActive -> Unit

                AutoConnectResult.MissingPermission -> {
                    permissionNotifier.showMissingPermission()
                    stopSelf(startId)
                }

                AutoConnectResult.NoSavedWatch,
                AutoConnectResult.ManuallyDisconnected -> stopSelf(startId)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        bleScope.launch {
            bleRepository.disconnect()
            bleScope.cancel()
        }
        isForegroundStarted = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private val notificationManager: NotificationManager
        get() = getSystemService(NotificationManager::class.java)

    private val foregroundServiceTypeFlags: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        } else {
            0
        }

    private fun updateNotification(
        connectionState: BleConnectionState,
        batteryPercentage: Int? = null
    ) {
        if (!isForegroundStarted) return
        notificationManager.notify(
            NOTIFICATION_ID,
            createNotification(connectionState, batteryPercentage)
        )
    }

    private fun createNotification(
        connectionState: BleConnectionState,
        batteryPercentage: Int? = null
    ): Notification {
        val notificationIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            notificationIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )


        val contentText: String = when {
            connectionState is BleConnectionState.ConnectedAndReady && batteryPercentage != null -> getString(
                R.string.ble_notification_connected_notification_text,
                batteryPercentage
            )
            else -> connectionState.notificationMessage()
        }
        return NotificationCompat.Builder(applicationContext, BLE_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setLargeIcon(Icon.createWithResource(this, R.mipmap.ic_launcher))
            .setContentTitle(getString(R.string.app_name))
            .setContentText(contentText)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun BleConnectionState.notificationMessage(): String = when (this) {
        BleConnectionState.ConnectedAndReady -> getString(R.string.ble_notification_connected)
        BleConnectionState.Connecting -> getString(R.string.ble_notification_connecting)
        BleConnectionState.Disconnected -> getString(R.string.ble_notification_disconnected)
        BleConnectionState.WaitingForBluetooth -> {
            getString(R.string.ble_notification_waiting_for_bluetooth)
        }

        is BleConnectionState.Reconnecting -> {
            getString(R.string.ble_notification_reconnecting)
        }

        is BleConnectionState.Failed -> getString(
            when (reason) {
                FailureReason.NOT_SUPPORTED -> R.string.ble_notification_failed_not_supported
                FailureReason.UNREACHABLE -> R.string.ble_notification_failed_unreachable
                FailureReason.SUBSCRIPTION_FAILED -> R.string.ble_notification_failed_subscription
                FailureReason.UNKNOWN -> R.string.ble_notification_failed_unknown
            }
        )
    }

    private fun Intent.toBluetoothDevice(): BluetoothDevice? {
        val name = getStringExtra(EXTRA_DEVICE_NAME) ?: return null
        val macAddress = getStringExtra(EXTRA_DEVICE_MAC_ADDRESS) ?: return null
        return BluetoothDevice(name = name, macAddress = macAddress)
    }

    companion object {
        private const val ACTION_CONNECT = "com.mandarinpirate.pinetimegear.action.CONNECT"
        private const val EXTRA_DEVICE_NAME = "extra_device_name"
        private const val EXTRA_DEVICE_MAC_ADDRESS = "extra_device_mac_address"
        private const val NOTIFICATION_ID = 5910

        fun createStartIntent(context: Context, device: BluetoothDevice): Intent =
            Intent(context, BleForegroundService::class.java).apply {
                action = ACTION_CONNECT
                putExtra(EXTRA_DEVICE_NAME, device.name)
                putExtra(EXTRA_DEVICE_MAC_ADDRESS, device.macAddress)
            }
    }
}
