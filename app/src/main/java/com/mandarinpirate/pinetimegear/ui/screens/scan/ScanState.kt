package com.mandarinpirate.pinetimegear.ui.screens.scan

import com.mandarinpirate.pinetimegear.ui.entities.AlertDialogData
import com.mandarinpirate.pinetimegear.ui.entities.AppIssueType
import com.mandarinpirate.pinetimegear.ui.entities.BluetoothDeviceUi

data class ScanState(
    val issues : Set<AppIssueType> = emptySet(),
    val alertDialogData: AlertDialogData? = null,
    /** Issue whose dialog is open. Its current status is looked up in [issues]; absent there = resolved */
    val openedIssueDialog: AppIssueType? = null,
    val isBluetoothEnabled: Boolean = false,
    val isItFirstOnResume: Boolean = true,
    val scannedDevices: Set<BluetoothDeviceUi> = emptySet(),
    val scanButtonState: ScanButtonState = ScanButtonState.ISSUE,
    val pairedDevices: Set<BluetoothDeviceUi> = emptySet()
)

enum class ScanButtonState {
    ISSUE, READY_FOR_SCANNING, IS_SCANNING
}