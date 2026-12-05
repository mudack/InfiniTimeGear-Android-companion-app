package com.mandarinpirate.pinetimegear.ui.screens.device_control

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.base.IssueDialog
import com.mandarinpirate.pinetimegear.ui.base.util.LifecycleTracker
import com.mandarinpirate.pinetimegear.ui.base.util.rememberPermissionRequester
import com.mandarinpirate.pinetimegear.ui.entities.IssuePermissionStatus
import com.mandarinpirate.pinetimegear.ui.theme.PineTimeGearCompanionAppTheme
import kotlinx.coroutines.launch

/**
 * "Watch" tab: status, battery, today's activity, quick actions and device info.
 *
 * Screens that don't exist yet are plain callbacks:
 * TODO(nav): battery history, charts (Steps tab), app settings, firmware install.
 */
@Composable
fun DeviceControlScreen(
    onWorkingHours: () -> Unit,
    onNavigateToScan: () -> Unit,
    onWatchRemoved: () -> Unit = onNavigateToScan,
    onNoSavedWatch: () -> Unit = onNavigateToScan,
    onOpenBatteryHistory: () -> Unit = {},
    onOpenCharts: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onInstallFirmware: () -> Unit = {},
) {
    val viewModel: DeviceControlViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {}
    val context = LocalContext.current
    val permissionRequester = rememberPermissionRequester(
        onGranted = { viewModel.sendEvent(DeviceControlEvent.ConnectPermissionGranted) },
        onPermanentlyDenied = { viewModel.sendEvent(DeviceControlEvent.ConnectPermissionPermanentlyDenied) },
    )
    // the permission may have been granted in the app settings
    LifecycleTracker(
        onResume = {
            if (uiState.connectPermission != null) {
                val permission =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
                viewModel.sendEvent(
                    DeviceControlEvent.CheckConnectPermission(permission == PackageManager.PERMISSION_GRANTED)
                )
            }
        }
    )

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                DeviceControlEffect.NoSavedWatch -> onNoSavedWatch()
                DeviceControlEffect.WatchRemoved -> onWatchRemoved()
            }
        }
    }

    PineTimeGearCompanionAppTheme {
        DeviceControlContent(
            uiState = uiState,
            sendEvent = viewModel::sendEvent,
            enableBluetooth = {
                enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            },
            onOpenBatteryHistory = onOpenBatteryHistory,
            onOpenCharts = onOpenCharts,
            onOpenSettings = onOpenSettings,
            onInstallFirmware = onInstallFirmware,
        )

        uiState.connectPermission?.let { status ->
            IssueDialog(
                content = connectPermissionDialogContent(status, uiState.permissionPurpose),
                isRequestInProgress = permissionRequester.isRequestInProgress,
                isResolved = uiState.isConnectPermissionResolved,
                onPrimaryClick = {
                    when (status) {
                        IssuePermissionStatus.NOT_GRANTED ->
                            permissionRequester.request(arrayOf(Manifest.permission.BLUETOOTH_CONNECT))

                        IssuePermissionStatus.DENIED -> permissionRequester.openAppSettings()
                    }
                },
                onDismiss = {
                    permissionRequester.isRequestInProgress = false
                    viewModel.sendEvent(DeviceControlEvent.DismissConnectPermissionDialog)
                },
            )
        }
    }
}

@Composable
fun DeviceControlContent(
    uiState: DeviceControlState,
    sendEvent: (DeviceControlEvent) -> Unit,
    enableBluetooth: () -> Unit = {},
    onOpenBatteryHistory: () -> Unit = {},
    onOpenCharts: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onInstallFirmware: () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.mac_copied)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            WatchTopBar(
                hasWatch = uiState.watch != null,
                connection = uiState.connection,
                onRename = { sendEvent(DeviceControlEvent.ShowRenameDialog) },
                onConnect = {
                    if (uiState.connection == ConnectionState.WAITING_FOR_BLUETOOTH) enableBluetooth()
                    else sendEvent(DeviceControlEvent.TryToConnect)
                },
                onDisconnect = { sendEvent(DeviceControlEvent.TryToDisconnect) },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        val watch = uiState.watch
        when {
            // no watch: a progress is shown until the screen navigates to scanning
            uiState.isLoading || watch == null -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            else -> {
                val isConnected = uiState.connection == ConnectionState.CONNECTED
                val horizontal = dimensionResource(R.dimen.watch_screen_horizontal_padding)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = horizontal,
                        end = horizontal,
                        bottom = dimensionResource(R.dimen.watch_space_large),
                    ),
                    verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.watch_space_between_cards)),
                ) {
                    item(key = "watch") {
                        WatchCard(
                            name = watch.name,
                            connection = uiState.connection,
                            lastSeenAtMillis = uiState.lastSeenAtMillis,
                            onConnect = { sendEvent(DeviceControlEvent.TryToConnect) },
                            onCancel = { sendEvent(DeviceControlEvent.TryToDisconnect) },
                            onEnableBluetooth = enableBluetooth,
                        )
                    }
                    item(key = "battery") {
                        BatteryCard(battery = uiState.battery, isConnected = isConnected, onClick = onOpenBatteryHistory)
                    }
                    item(key = "today") {
                        Column {
                            SectionTitle(stringResource(R.string.today_title))
                            TodayTiles(today = uiState.today, onClick = onOpenCharts)
                        }
                    }
                    item(key = "actions") {
                        QuickActions(
                            isFindEnabled = isConnected,
                            onFindWatch = { sendEvent(DeviceControlEvent.StartFindWatch) },
                            onCharts = onOpenCharts,
                            onSettings = onOpenSettings,
                        )
                    }
                    item(key = "about") {
                        Column {
                            SectionTitle(stringResource(R.string.about_title))
                            AboutDeviceCard(
                                macAddress = watch.macAddress,
                                deviceInfo = uiState.deviceInfo,
                                onCopyMac = { mac ->
                                    scope.launch {
                                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(mac, mac)))
                                        snackbarHostState.showSnackbar(copiedMessage)
                                    }
                                },
                                onInstallFirmware = onInstallFirmware,
                            )
                        }
                    }
                    item(key = "remove") {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            TextButton(
                                onClick = { sendEvent(DeviceControlEvent.ShowDeleteDialog) },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) {
                                Text(stringResource(R.string.watch_remove))
                            }
                        }
                    }
                }

                when (uiState.dialog) {
                    DeviceControlDialog.Rename -> RenameWatchDialog(
                        currentName = watch.name,
                        onSave = { sendEvent(DeviceControlEvent.Rename(it)) },
                        onDismiss = { sendEvent(DeviceControlEvent.DismissDialog) },
                    )

                    DeviceControlDialog.Delete -> RemoveWatchDialog(
                        watchName = watch.name,
                        onRemove = { sendEvent(DeviceControlEvent.DeleteWatch(it)) },
                        onDismiss = { sendEvent(DeviceControlEvent.DismissDialog) },
                    )

                    null -> Unit
                }

                if (uiState.isFindWatchSheetVisible) {
                    FindWatchSheet(onFound = { sendEvent(DeviceControlEvent.StopFindWatch) })
                }
            }
        }
    }
}

@Composable
private fun WatchTopBar(
    hasWatch: Boolean,
    connection: ConnectionState,
    onRename: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(dimensionResource(R.dimen.watch_top_bar_height))
            .padding(
                start = dimensionResource(R.dimen.watch_screen_horizontal_padding),
                end = dimensionResource(R.dimen.watch_space_tiny),
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            text = stringResource(R.string.watch_title),
            style = MaterialTheme.typography.titleLarge,
        )
        if (hasWatch) {
            Box {
                IconButton(onClick = { isMenuOpen = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_more_vert),
                        contentDescription = stringResource(R.string.watch_more_options),
                    )
                }
                DropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.watch_menu_rename)) },
                        onClick = {
                            isMenuOpen = false
                            onRename()
                        },
                    )
                    val isLinked = connection == ConnectionState.CONNECTED || connection.isConnecting
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(if (isLinked) R.string.watch_menu_disconnect else R.string.watch_menu_connect))
                        },
                        onClick = {
                            isMenuOpen = false
                            if (isLinked) onDisconnect() else onConnect()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        modifier = Modifier.padding(
            top = dimensionResource(R.dimen.watch_space_small),
            bottom = dimensionResource(R.dimen.watch_space_small),
        ),
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// ---------- Previews ----------

private val previewWatch = WatchUi(name = "InfiniTime", macAddress = "A1:A2:A3:A4:A5:A6")
private const val PREVIEW_MINUTES_AGO = 5 * 60_000L

@Preview(name = "Connected", uiMode = Configuration.UI_MODE_NIGHT_YES, heightDp = 1100)
@Composable
fun DeviceControlConnectedPreview() {
    PineTimeGearCompanionAppTheme {
        DeviceControlContent(
            uiState = DeviceControlState(
                isLoading = false,
                watch = previewWatch,
                connection = ConnectionState.CONNECTED,
                battery = BatteryUi(percent = 76, updatedAtMillis = System.currentTimeMillis() - PREVIEW_MINUTES_AGO, isCharging = true),
                today = TodayActivityUi(steps = 2016, stepsGoal = 8000, distanceMeters = 1500, distanceGoalMeters = 5000),
                deviceInfo = DeviceInfoUi(firmwareVersion = "1.14.0", hardwareVersion = null),
            ),
            sendEvent = {},
        )
    }
}

@Preview(name = "Connecting", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun DeviceControlConnectingPreview() {
    PineTimeGearCompanionAppTheme {
        DeviceControlContent(
            uiState = DeviceControlState(isLoading = false, watch = previewWatch, connection = ConnectionState.CONNECTING),
            sendEvent = {},
        )
    }
}

@Preview(name = "Disconnected, last battery", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun DeviceControlDisconnectedPreview() {
    PineTimeGearCompanionAppTheme {
        DeviceControlContent(
            uiState = DeviceControlState(
                isLoading = false,
                watch = previewWatch,
                connection = ConnectionState.DISCONNECTED,
                lastSeenAtMillis = System.currentTimeMillis() - PREVIEW_MINUTES_AGO,
                battery = BatteryUi(percent = 18, updatedAtMillis = System.currentTimeMillis() - PREVIEW_MINUTES_AGO, isCharging = false),
            ),
            sendEvent = {},
        )
    }
}

@Preview(name = "Battery unknown", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun DeviceControlBatteryUnknownPreview() {
    PineTimeGearCompanionAppTheme {
        DeviceControlContent(
            uiState = DeviceControlState(isLoading = false, watch = previewWatch, connection = ConnectionState.CONNECTED),
            sendEvent = {},
        )
    }
}
