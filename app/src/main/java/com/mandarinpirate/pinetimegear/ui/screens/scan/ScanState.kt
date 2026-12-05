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
    val pairedDevices: Set<BluetoothDeviceUi> = emptySet(),
    val bonding: BondingUiState = BondingUiState.Idle,
    val companion: CompanionUiState = CompanionUiState.Idle
)

enum class ScanButtonState {
    ISSUE, READY_FOR_SCANNING, IS_SCANNING
}

sealed interface BondingUiState {
    data object Idle : BondingUiState
    data class InProgress(val macAddress: String) : BondingUiState
    data class Failed(val device: BluetoothDeviceUi) : BondingUiState
}

/** Association through CompanionDeviceManager, preceding bonding */
sealed interface CompanionUiState {
    data object Idle : CompanionUiState
    data class Explaining(val device: BluetoothDeviceUi) : CompanionUiState
    data class Requesting(val device: BluetoothDeviceUi) : CompanionUiState
    data class Denied(val device: BluetoothDeviceUi) : CompanionUiState
    data class NotFound(val device: BluetoothDeviceUi) : CompanionUiState
}
