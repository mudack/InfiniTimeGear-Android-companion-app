package com.mandarinpirate.pinetimegear.ui.screens.scan

import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.base.IssueAlertDialog
import com.mandarinpirate.pinetimegear.ui.base.util.BluetoothStateTracker
import com.mandarinpirate.pinetimegear.ui.base.util.LifecycleTracker
import com.mandarinpirate.pinetimegear.ui.base.util.WindowFocusTracker
import com.mandarinpirate.pinetimegear.ui.base.util.rememberCompanionAssociator
import com.mandarinpirate.pinetimegear.ui.entities.BluetoothDeviceUi
import com.mandarinpirate.pinetimegear.ui.getAllPermissionWhatNeedForProperAppWork
import com.mandarinpirate.pinetimegear.ui.getNotGrantedPermissions
import com.mandarinpirate.pinetimegear.ui.screens.scan.components.BottomNavBar
import com.mandarinpirate.pinetimegear.ui.screens.scan.components.ScanIssuePanel
import com.mandarinpirate.pinetimegear.ui.theme.PineTimeGearCompanionAppTheme

@Composable
fun ScanScreen(openNextScreen: () -> Unit) {
    val viewModel: ScanViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val packageManager = context.packageManager

    LaunchedEffect(Unit) {//hardware checking, needs to be checked one time  //todo move it into viewModel
        val isBluetoothAvailable =
            packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
        val isBluetoothLEAvailable =
            packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
        viewModel.sendEvent(
            ScanEvent.InitBluetoothAvailability(
                isBluetoothAvailable = isBluetoothAvailable,
                isBluetoothLEAvailable = isBluetoothLEAvailable
            )
        )
        viewModel.sharedStateOpenNextScreen.collect { shouldOpenNextScreen ->
            if (shouldOpenNextScreen) openNextScreen()
        }
    }

    val allPerm = getAllPermissionWhatNeedForProperAppWork().toList()
    LifecycleTracker(
        onResume = {
            val notGrantedPermissions =
                context.getNotGrantedPermissions(allPerm)

            if (notGrantedPermissions.isNotEmpty()) {
                if (uiState.isItFirstOnResume) { //I added condition here to do not handle sendEvent every onResume cause if even user denied perm after he provides it will be first onResume again because android will recreate activity
                    viewModel.sendEvent(
                        ScanEvent.OnNotGrantedPermissions(
                            notGrantedPermissions
                        )
                    )
                    viewModel.sendEvent(ScanEvent.FirstOnResume)
                }else{
                    val res = allPerm.minus(notGrantedPermissions.toSet())
                    viewModel.sendEvent(ScanEvent.OnGrantedPermissions(res))
                }
            } else {
                viewModel.sendEvent(ScanEvent.OnGrantedPermissions(allPerm))
            }
        }
    )
    BluetoothStateTracker(
        onEnabled = { viewModel.sendEvent(ScanEvent.BluetoothStateChanged(isEnabled = true)) },
        onDisabled = { viewModel.sendEvent(ScanEvent.BluetoothStateChanged(isEnabled = false)) },
    )
    WindowFocusTracker(
        onFocusGained = {
            viewModel.sendEvent(
                ScanEvent.RequireToCheckIsBluetoothEnabled
            )
        }
    )

    val companionAssociator = rememberCompanionAssociator(
        onAssociated = { viewModel.sendEvent(ScanEvent.CompanionAssociated) },
        onDenied = { viewModel.sendEvent(ScanEvent.CompanionDenied) },
        onFailed = { viewModel.sendEvent(ScanEvent.CompanionFailed) },
    )
    // saveable: a recreated activity must not show the system window a second time
    var isAssociationRequested by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.companion) {
        val companion = uiState.companion
        if (companion !is CompanionUiState.Requesting) {
            isAssociationRequested = false
        } else if (!isAssociationRequested) {
            isAssociationRequested = true
            companionAssociator.associate(companion.device.macAddress)
        }
    }
    val cardsEnabled =
        uiState.bonding == BondingUiState.Idle && uiState.companion == CompanionUiState.Idle

    PineTimeGearCompanionAppTheme {

        val bottomNavController = rememberNavController()
        val navBackStackEntry by bottomNavController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination
        Scaffold( //https://developer.android.com/develop/ui/compose/components/navigation-bar
            modifier = Modifier.fillMaxSize(),
            bottomBar = {
                BottomNavBar(
                    currentDestination = currentDestination,
                    selectNewDestination = { destination ->
                        bottomNavController.navigateTo(destination)
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val issues = uiState.issues.map { mapIssueTypeToIssueMessageUI(it) }
                ScanIssuePanel(
                    issues = issues,
                    currentIssues = uiState.issues,
                    openedIssue = uiState.openedIssueDialog,
                    sendEvent = viewModel::sendEvent
                )

                NavHost(
                    navController = bottomNavController,
                    startDestination = BottomNavRoute.PairedDevicesRoute,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<BottomNavRoute.PairedDevicesRoute> {
                        PairedDevicesContent(
                            pairedDevices = uiState.pairedDevices,
                            bonding = uiState.bonding,
                            cardsEnabled = cardsEnabled,
                            selectDevice = { deviceSelected(it, viewModel::sendEvent) }
                        )
                    }
                    composable<BottomNavRoute.ScanNewDevicesRoute> {
                        ScanNewDeviceContent(
                            scannedDevices = uiState.scannedDevices,
                            bonding = uiState.bonding,
                            cardsEnabled = cardsEnabled,
                            scanButtonState = uiState.scanButtonState,
                            onScanButtonClick = { viewModel.sendEvent(ScanEvent.ScanButtonPressed) },
                            selectDevice = { deviceSelected(it, viewModel::sendEvent) }
                        )
                    }
                }

                uiState.alertDialogData?.let { alertDialogData ->
                    IssueAlertDialog(
                        alertDialogData = alertDialogData,
                        onDismissRequest = {
                            viewModel.sendEvent(ScanEvent.DismissAlertDialog)
                        }
                    )
                }

                if (uiState.bonding is BondingUiState.Failed) {
                    ScanChoiceDialog(
                        title = stringResource(R.string.bonding_failed_title),
                        message = stringResource(R.string.bonding_failed_message),
                        confirmText = stringResource(R.string.bonding_btn_retry),
                        dismissText = stringResource(R.string.bonding_btn_cancel),
                        onConfirm = { viewModel.sendEvent(ScanEvent.RetryBonding) },
                        onDismiss = { viewModel.sendEvent(ScanEvent.CancelBonding) },
                    )
                }

                CompanionDialog(state = uiState.companion, sendEvent = viewModel::sendEvent)
            }
        }
    }
}

@Composable
private fun CompanionDialog(state: CompanionUiState, sendEvent: (ScanEvent) -> Unit) {
    @Composable
    fun dialog(@StringRes title: Int, @StringRes message: Int, @StringRes confirm: Int, onConfirm: ScanEvent) {
        ScanChoiceDialog(
            title = stringResource(title),
            message = stringResource(message),
            confirmText = stringResource(confirm),
            dismissText = stringResource(R.string.dialog_cancel),
            onConfirm = { sendEvent(onConfirm) },
            onDismiss = { sendEvent(ScanEvent.CompanionCancel) },
        )
    }

    when (state) {
        is CompanionUiState.Explaining -> dialog(
            title = R.string.companion_explain_title,
            message = R.string.companion_explain_message,
            confirm = R.string.companion_btn_continue,
            onConfirm = ScanEvent.CompanionContinue,
        )

        is CompanionUiState.Denied -> dialog(
            title = R.string.companion_denied_title,
            message = R.string.companion_denied_message,
            confirm = R.string.companion_btn_retry,
            onConfirm = ScanEvent.CompanionRetry,
        )

        is CompanionUiState.NotFound -> dialog(
            title = R.string.companion_not_found_title,
            message = R.string.companion_not_found_message,
            confirm = R.string.companion_btn_retry,
            onConfirm = ScanEvent.CompanionRetry,
        )

        CompanionUiState.Idle, is CompanionUiState.Requesting -> Unit
    }
}

@Composable
private fun ScanChoiceDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismissText) }
        },
    )
}

fun deviceSelected(
    bluetoothDeviceUi: BluetoothDeviceUi,
    sendEvent: (ScanEvent) -> Unit = {}
){
    sendEvent(ScanEvent.DeviceSelected(bluetoothDeviceUi))
}

private fun NavHostController.navigateTo(destination: BottomNavRoutes) {
    when (destination) {
        BottomNavRoutes.PAIRED_DEVICES -> navigate(BottomNavRoute.PairedDevicesRoute) {
            launchSingleTop = true
            restoreState = true
            popUpTo(graph.startDestinationId) {
                saveState = true
            }
        }

        BottomNavRoutes.SCAN_NEW_DEVICES -> navigate(BottomNavRoute.ScanNewDevicesRoute) {
            launchSingleTop = true
            restoreState = true
            popUpTo(graph.startDestinationId) {
                saveState = true
            }
        }
    }
}
