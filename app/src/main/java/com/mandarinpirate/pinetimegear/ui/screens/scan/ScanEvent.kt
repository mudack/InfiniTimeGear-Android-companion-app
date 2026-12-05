package com.mandarinpirate.pinetimegear.ui.screens.scan

import com.mandarinpirate.domain.models.BluetoothDevice
import com.mandarinpirate.pinetimegear.ui.entities.AlertDialogData
import com.mandarinpirate.pinetimegear.ui.entities.AppIssueType
import com.mandarinpirate.pinetimegear.ui.entities.BluetoothDeviceUi

sealed interface ScanEvent {
    data object FirstOnResume : ScanEvent
    data object ScanButtonPressed : ScanEvent
    data object DismissAlertDialog : ScanEvent
    data object EnablingBluetoothNoPermissionException : ScanEvent
    data object RequireToCheckIsBluetoothEnabled: ScanEvent //actually it trigger UI to check bluetooth to be enabled and if android ver. is <=11 will also trigger to check location

    data class OnGrantedPermissions(val grantedPermission: List<String>): ScanEvent
    data class OnDeniedPermissions(val deniedPermission: List<String>): ScanEvent //send when app tried to get prem access but it was denied by user

    data class OnNotGrantedPermissions(val notGrantedPermission: List<String>): ScanEvent //send when app have spotted that perm is not granted
    data class OpenIssueDialog(val issue: AppIssueType) : ScanEvent
    data object DismissIssueDialog : ScanEvent
    data object RetryBonding : ScanEvent
    data object CancelBonding : ScanEvent
    data object CompanionContinue : ScanEvent
    data object CompanionRetry : ScanEvent
    data object CompanionCancel : ScanEvent
    data object CompanionAssociated : ScanEvent
    data object CompanionDenied : ScanEvent
    data object CompanionFailed : ScanEvent
    data class TryToEnableBluetooth(val isSuccessful: Boolean): ScanEvent
    data class BluetoothStateChanged(val isEnabled: Boolean): ScanEvent
    data class InitBluetoothAvailability(
        val isBluetoothAvailable: Boolean,
        val isBluetoothLEAvailable: Boolean
    ): ScanEvent

    data class OnScanResult(val scannedDevice: BluetoothDevice): ScanEvent
    data class OnScanFailed(val errorCode: Int, val alertDialogData: AlertDialogData): ScanEvent

    data class DeviceSelected(val device: BluetoothDeviceUi): ScanEvent
}