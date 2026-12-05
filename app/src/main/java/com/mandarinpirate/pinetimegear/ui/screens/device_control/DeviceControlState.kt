package com.mandarinpirate.pinetimegear.ui.screens.device_control

import com.mandarinpirate.domain.models.BleConnectionState
import com.mandarinpirate.pinetimegear.ui.entities.IssuePermissionStatus

/**
 * Whole "Watch" screen state. `null` in a data field always means "unknown", never 0.
 */
data class DeviceControlState(
    val isLoading: Boolean = true,
    /** null after loading = no saved watch */
    val watch: WatchUi? = null,
    val connection: ConnectionState = ConnectionState.DISCONNECTED,
    // TODO(ble): no source yet — needs a "last connected at" timestamp from the connection layer
    val lastSeenAtMillis: Long? = null,
    // TODO(ble): no source yet — GattBatteryClient was removed; battery level/charging must come from the watch
    val battery: BatteryUi? = null,
    // TODO(ble): no source yet — steps/distance from the Motion service, goals from settings
    val today: TodayActivityUi = TodayActivityUi(),
    // TODO(ble): no source yet — Device Information Service (firmware 0x2A26, hardware 0x2A27)
    val deviceInfo: DeviceInfoUi = DeviceInfoUi(),
    val dialog: DeviceControlDialog? = null,
    val isFindWatchSheetVisible: Boolean = false,
    /** null = the BLUETOOTH_CONNECT dialog is not shown */
    val connectPermission: IssuePermissionStatus? = null,
    /** The permission was granted: the dialog shows a check before closing */
    val isConnectPermissionResolved: Boolean = false,
    /** What the permission is asked for */
    val permissionPurpose: PermissionPurpose = PermissionPurpose.CONNECT,
    /** The delete option to apply once the permission is granted */
    val pendingDeleteHistory: Boolean = false,
)

data class WatchUi(
    val name: String,
    val macAddress: String,
)

data class BatteryUi(
    val percent: Int,
    val updatedAtMillis: Long?,
    val isCharging: Boolean,
)

data class TodayActivityUi(
    val steps: Int? = null,
    val stepsGoal: Int? = null,
    val distanceMeters: Int? = null,
    val distanceGoalMeters: Int? = null,
)

data class DeviceInfoUi(
    val firmwareVersion: String? = null,
    val hardwareVersion: String? = null,
)

enum class PermissionPurpose { CONNECT, DELETE }

sealed interface DeviceControlDialog {
    data object Rename : DeviceControlDialog
    data object Delete : DeviceControlDialog
}

enum class ConnectionState {
    CONNECTED, DISCONNECTED, CONNECTING, WAITING_FOR_BLUETOOTH, RECONNECTING, ERROR
}

val ConnectionState.isConnecting: Boolean
    get() = this == ConnectionState.CONNECTING || this == ConnectionState.RECONNECTING

fun BleConnectionState.toUiConnectionState(): ConnectionState =
    when (this) {
        BleConnectionState.ConnectedAndReady -> ConnectionState.CONNECTED
        BleConnectionState.Connecting -> ConnectionState.CONNECTING
        BleConnectionState.Disconnected -> ConnectionState.DISCONNECTED
        BleConnectionState.WaitingForBluetooth -> ConnectionState.WAITING_FOR_BLUETOOTH
        is BleConnectionState.Reconnecting -> ConnectionState.RECONNECTING
        is BleConnectionState.Failed -> ConnectionState.ERROR
    }
