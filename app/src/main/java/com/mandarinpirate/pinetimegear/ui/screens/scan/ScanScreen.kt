package com.mandarinpirate.pinetimegear.ui.screens.scan

import android.Manifest
import android.app.Activity.RESULT_OK
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mandarinpirate.pinetimegear.Const.URI_SCHEME_PACKAGE
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.base.IssueAlertDialog
import com.mandarinpirate.pinetimegear.ui.base.IssueDialog
import com.mandarinpirate.pinetimegear.ui.base.IssuePanel
import com.mandarinpirate.pinetimegear.ui.base.util.LifecycleTracker
import com.mandarinpirate.pinetimegear.ui.base.util.WindowFocusTracker
import com.mandarinpirate.pinetimegear.ui.entities.AppIssueType
import com.mandarinpirate.pinetimegear.ui.entities.BluetoothDeviceUi
import com.mandarinpirate.pinetimegear.ui.entities.IssueMessageUI
import com.mandarinpirate.pinetimegear.ui.entities.IssuePermissionStatus
import com.mandarinpirate.pinetimegear.ui.entities.SIGNAL_LEVEL_MAX
import com.mandarinpirate.pinetimegear.ui.getAllPermissionWhatNeedForProperAppWork
import com.mandarinpirate.pinetimegear.ui.getBluetoothPermission
import com.mandarinpirate.pinetimegear.ui.getNotGrantedPermissions
import com.mandarinpirate.pinetimegear.ui.permissionGrantedHandler
import com.mandarinpirate.pinetimegear.ui.theme.PineTimeGearCompanionAppTheme
import kotlinx.coroutines.delay

private const val HEADER_ANIMATION_MS = 600
private const val RADAR_WAVE_PERIOD_MS = 2400
private const val RADAR_WAVE_COUNT = 3
private const val RADAR_TO_ICON_RATIO = 2.4f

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
    WindowFocusTracker(
        onFocusGained = {
            viewModel.sendEvent(
                ScanEvent.RequireToCheckIsBluetoothEnabled
            )
        }
    )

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
                            selectDevice = { deviceSelected(it, viewModel::sendEvent) }
                        )
                    }
                    composable<BottomNavRoute.ScanNewDevicesRoute> {
                        ScanNewDeviceContent(
                            scannedDevices = uiState.scannedDevices,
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
            }
        }
    }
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

@Composable
fun PairedDevicesContent(
    pairedDevices: Set<BluetoothDeviceUi>,
    selectDevice: (BluetoothDeviceUi) -> Unit
) {
    if (pairedDevices.isNotEmpty()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(dimensionResource(R.dimen.scan_screen_horizontal_padding)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.ble_devices_list_space_between_items)),
        ) {
            items(
                items = pairedDevices.toList(),
                key = { it.macAddress }
            ) { pairedDevice ->
                BleDeviceCard(
                    modifier = Modifier.animateItem(),
                    device = pairedDevice,
                    showSignal = false,
                    onClick = { selectDevice(pairedDevice) }
                )
            }
        }
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = stringResource(R.string.text_no_paired_devices))
        }
    }
}

/**
 * Before the first search: a big watch icon with calm rings in the middle of the screen.
 * While searching (or once something is found): the icon shrinks and moves up,
 * the rings turn into radar waves and the grouped device list takes the free space.
 */
@Composable
fun ScanNewDeviceContent(
    scannedDevices: Set<BluetoothDeviceUi>,
    scanButtonState: ScanButtonState,
    onScanButtonClick: () -> Unit,
    selectDevice: (BluetoothDeviceUi) -> Unit
) {
    val isScanning = scanButtonState == ScanButtonState.IS_SCANNING
    val isCompact = isScanning || scannedDevices.isNotEmpty()

    // Weight can't be 0, so "almost 0" pins the header to the top in compact mode.
    // In idle mode the spacer and the list box both have weight 1, so the header sits in the middle.
    val topSpacerWeight by animateFloatAsState(
        targetValue = if (isCompact) 0.001f else 1f,
        animationSpec = tween(HEADER_ANIMATION_MS),
        label = "headerPosition"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = dimensionResource(R.dimen.scan_screen_horizontal_padding))
    ) {
        Spacer(Modifier.weight(topSpacerWeight))
        RadarHeader(isCompact = isCompact, isScanning = isScanning)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            // fully qualified: inside Box the ColumnScope overload is picked otherwise and doesn't compile
            androidx.compose.animation.AnimatedVisibility(visible = isCompact, enter = fadeIn(), exit = fadeOut()) {
                ScannedDeviceList(devices = scannedDevices, selectDevice = selectDevice)
            }
        }
        ScanButton(state = scanButtonState, onClick = onScanButtonClick)
    }
}

private enum class RadarHeaderText { IDLE, SEARCHING, FINISHED }

@Composable
private fun RadarHeader(isCompact: Boolean, isScanning: Boolean) {
    val iconSize by animateDpAsState(
        targetValue = dimensionResource(
            if (isCompact) R.dimen.scan_radar_icon_size_compact else R.dimen.scan_radar_icon_size
        ),
        animationSpec = tween(HEADER_ANIMATION_MS),
        label = "radarIconSize"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            RadarRings(
                modifier = Modifier.size(iconSize * RADAR_TO_ICON_RATIO),
                iconSize = iconSize,
                isScanning = isScanning,
            )
            Box(
                modifier = Modifier
                    .size(iconSize)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    modifier = Modifier.size(iconSize / 2),
                    painter = painterResource(R.drawable.ic_watch),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }

        val headerText = when {
            !isCompact -> RadarHeaderText.IDLE
            isScanning -> RadarHeaderText.SEARCHING
            else -> RadarHeaderText.FINISHED
        }
        AnimatedContent(
            targetState = headerText,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "radarHeaderText"
        ) { text ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                when (text) {
                    RadarHeaderText.IDLE -> {
                        Text(
                            text = stringResource(R.string.scan_title_find_your_watch),
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(dimensionResource(R.dimen.scan_small_space)))
                        Text(
                            text = stringResource(R.string.scan_hint_turn_on_screen),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    RadarHeaderText.SEARCHING -> Text(
                        text = stringResource(R.string.scan_status_searching),
                        style = MaterialTheme.typography.titleMedium,
                    )

                    RadarHeaderText.FINISHED -> Text(
                        text = stringResource(R.string.scan_status_finished),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

/** Calm static rings when idle, expanding radar waves while scanning */
@Composable
private fun RadarRings(modifier: Modifier, iconSize: Dp, isScanning: Boolean) {
    val color = MaterialTheme.colorScheme.primary
    val waveProgress = if (isScanning) {
        val transition = rememberInfiniteTransition(label = "radar")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(RADAR_WAVE_PERIOD_MS, easing = LinearEasing)),
            label = "radarWave"
        ).value
    } else {
        null
    }

    Canvas(modifier) {
        val minRadius = iconSize.toPx() / 2
        val maxRadius = size.minDimension / 2
        val strokeWidth = 1.5.dp.toPx()

        if (waveProgress == null) {
            listOf(0.4f to 0.35f, 0.85f to 0.18f).forEach { (fraction, alpha) ->
                drawCircle(
                    color = color.copy(alpha = alpha),
                    radius = minRadius + (maxRadius - minRadius) * fraction,
                    style = Stroke(strokeWidth),
                )
            }
        } else {
            repeat(RADAR_WAVE_COUNT) { index ->
                val progress = (waveProgress + index.toFloat() / RADAR_WAVE_COUNT) % 1f
                drawCircle(
                    color = color.copy(alpha = (1f - progress) * 0.6f),
                    radius = minRadius + (maxRadius - minRadius) * progress,
                    style = Stroke(strokeWidth),
                )
            }
        }
    }
}

@Composable
private fun ScannedDeviceList(
    devices: Set<BluetoothDeviceUi>,
    selectDevice: (BluetoothDeviceUi) -> Unit,
) {
    // Strongest signal (= nearest) first; unknown RSSI goes to the end, keeping discovery order
    val (pineTimes, others) = remember(devices) {
        devices
            .sortedByDescending { it.rssi ?: Int.MIN_VALUE }
            .partition { it.isPineTime }
    }
    var isOthersExpanded by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = dimensionResource(R.dimen.scan_small_space)),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.ble_devices_list_space_between_items)),
    ) {
        if (pineTimes.isEmpty() && others.isEmpty()) {
            item(key = "empty_hint") {
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                    text = stringResource(R.string.scan_list_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (pineTimes.isNotEmpty()) {
            item(key = "header_pinetime") {
                DeviceGroupHeader(
                    modifier = Modifier.animateItem(),
                    title = stringResource(R.string.scan_group_pinetime),
                    count = pineTimes.size,
                )
            }
            items(items = pineTimes, key = { it.macAddress }) { device ->
                BleDeviceCard(
                    modifier = Modifier.animateItem(),
                    device = device,
                    onClick = { selectDevice(device) }
                )
            }
        }

        if (others.isNotEmpty()) {
            item(key = "header_others") {
                DeviceGroupHeader(
                    modifier = Modifier.animateItem(),
                    title = stringResource(R.string.scan_group_other_devices),
                    count = others.size,
                    isExpanded = isOthersExpanded,
                    onToggle = { isOthersExpanded = !isOthersExpanded },
                )
            }
            if (isOthersExpanded) {
                items(items = others, key = { it.macAddress }) { device ->
                    BleDeviceCard(
                        modifier = Modifier.animateItem(),
                        device = device,
                        onClick = { selectDevice(device) }
                    )
                }
            }
        }
    }
}

/** [onToggle] == null means the group can't be collapsed */
@Composable
private fun DeviceGroupHeader(
    modifier: Modifier = Modifier,
    title: String,
    count: Int,
    isExpanded: Boolean = true,
    onToggle: (() -> Unit)? = null,
) {
    val arrowRotation by animateFloatAsState(if (isExpanded) 180f else 0f, label = "groupArrow")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(dimensionResource(R.dimen.device_card_corner_radius)))
            .then(if (onToggle != null) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(vertical = dimensionResource(R.dimen.scan_small_space)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = "$title · $count",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        if (onToggle != null) {
            Icon(
                modifier = Modifier.rotate(arrowRotation),
                painter = painterResource(R.drawable.ic_expand_more),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun BleDeviceCard(
    modifier: Modifier = Modifier,
    device: BluetoothDeviceUi,
    showSignal: Boolean = true,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(dimensionResource(R.dimen.device_card_corner_radius)),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(dimensionResource(R.dimen.device_card_padding)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val circleColor =
                if (device.isPineTime) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            val iconTint =
                if (device.isPineTime) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            Box(
                modifier = Modifier
                    .size(dimensionResource(R.dimen.device_card_icon_circle_size))
                    .background(circleColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (device.isPineTime) R.drawable.ic_watch else R.drawable.ic_bluetooth),
                    contentDescription = null,
                    tint = iconTint,
                )
            }
            Spacer(Modifier.width(dimensionResource(R.dimen.device_card_space_between)))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        modifier = Modifier.weight(1f, fill = false),
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (device.isPineTime) {
                        Spacer(Modifier.width(dimensionResource(R.dimen.scan_small_space)))
                        FirmwareLabel()
                    }
                }
                Text(
                    text = device.macAddress,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (showSignal) {
                Spacer(Modifier.width(dimensionResource(R.dimen.device_card_space_between)))
                SignalBars(level = device.signalLevel)
            }
        }
    }
}

@Composable
private fun FirmwareLabel() {
    Surface(
        shape = RoundedCornerShape(dimensionResource(R.dimen.device_label_corner_radius)),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            text = stringResource(R.string.device_label_infinitime),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun SignalBars(level: Int) {
    val description = stringResource(R.string.device_signal_description, level, SIGNAL_LEVEL_MAX)
    Row(
        modifier = Modifier.semantics { contentDescription = description },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.signal_bar_space_between)),
    ) {
        repeat(SIGNAL_LEVEL_MAX) { index ->
            Box(
                Modifier
                    .width(dimensionResource(R.dimen.signal_bar_width))
                    .height(dimensionResource(R.dimen.signal_bar_min_height) * (index + 1))
                    .background(
                        color = if (index < level) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(1.dp),
                    )
            )
        }
    }
}

@Composable
private fun ScanButton(state: ScanButtonState, onClick: () -> Unit) {
    val buttonModifier = Modifier
        .fillMaxWidth()
        .padding(vertical = dimensionResource(R.dimen.scan_button_vertical_padding))
        .height(dimensionResource(R.dimen.scan_button_height))

    when (state) {
        ScanButtonState.ISSUE -> Button(modifier = buttonModifier, onClick = onClick, enabled = false) {
            Text(stringResource(R.string.scan_button_fix_issues_first))
        }

        ScanButtonState.READY_FOR_SCANNING -> Button(modifier = buttonModifier, onClick = onClick) {
            Text(stringResource(R.string.scan_button_start))
        }

        ScanButtonState.IS_SCANNING -> OutlinedButton(modifier = buttonModifier, onClick = onClick) {
            Text(stringResource(R.string.scan_button_stop))
        }
    }
}

/** How long a resolved dialog shows its green check before closing itself */
private const val RESOLVED_DIALOG_VISIBLE_MS = 700L

@Composable
fun ScanIssuePanel(
    modifier: Modifier = Modifier,
    issues: List<IssueMessageUI>,
    currentIssues: Set<AppIssueType>,
    openedIssue: AppIssueType?,
    sendEvent: (ScanEvent) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    // true while a system dialog (permission request / enable Bluetooth) is on screen
    var isRequestInProgress by remember { mutableStateOf(false) }

    val enableBluetoothContract = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isRequestInProgress = false
        sendEvent(ScanEvent.TryToEnableBluetooth(result.resultCode == RESULT_OK))
    }

    val permissionContract = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        isRequestInProgress = false
        permissionGrantedHandler(
            permissionMap = result,
            gratedPermissions = { sendEvent(ScanEvent.OnGrantedPermissions(it)) },
            notGrantedPermissions = { denied ->
                // After a refusal Android may still show the request once more (rationale = true).
                // Only when it won't show it anymore the permission is really DENIED -> "Open settings".
                val permanentlyDenied = denied.filterNot { permission ->
                    activity != null &&
                        ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
                }
                if (permanentlyDenied.isNotEmpty()) sendEvent(ScanEvent.OnDeniedPermissions(permanentlyDenied))
            },
        )
    }

    val onPrimaryClick = { issueType: AppIssueType ->
        when (issueType) {
            AppIssueType.BluetoothIsNotEnabled -> {
                val requiredPermissionsToEnableBluetooth =
                    context.getNotGrantedPermissions(getBluetoothPermission().toList())
                if (requiredPermissionsToEnableBluetooth.isEmpty()) {
                    isRequestInProgress = true
                    enableBluetoothContract.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                } else {
                    sendEvent(ScanEvent.EnablingBluetoothNoPermissionException)
                }
            }

            is AppIssueType.Permissions -> when (issueType.status) {
                // ask only for what this dialog is about, not for every permission at once
                IssuePermissionStatus.NOT_GRANTED -> {
                    isRequestInProgress = true
                    permissionContract.launch(issueType.requestedPermissions())
                }

                // Android won't show the request again: the dialog stays open and closes itself
                // once the permission is granted in settings (checked on resume)
                IssuePermissionStatus.DENIED -> {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts(URI_SCHEME_PACKAGE, context.packageName, null)
                    }
                    context.startActivity(intent)
                }
            }

            is AppIssueType.HardwareIssue,
            is AppIssueType.BluetoothScanIssue -> sendEvent(ScanEvent.DismissIssueDialog)
        }
    }

    IssuePanel(
        modifier = modifier,
        issues = issues,
        onIssueButtonClick = { issue -> sendEvent(ScanEvent.OpenIssueDialog(issue.type)) }
    )

    if (openedIssue != null) {
        // the same issue kind may have changed its status (NOT_GRANTED -> DENIED) while the dialog is open
        val currentIssue = currentIssues.firstOrNull { it::class == openedIssue::class }
        val isResolved = currentIssue == null

        LaunchedEffect(openedIssue::class, isResolved) {
            if (isResolved) {
                isRequestInProgress = false
                delay(RESOLVED_DIALOG_VISIBLE_MS)
                sendEvent(ScanEvent.DismissIssueDialog)
            }
        }

        IssueDialog(
            content = mapIssueToDialogContent(currentIssue ?: openedIssue),
            isRequestInProgress = isRequestInProgress,
            isResolved = isResolved,
            onPrimaryClick = { onPrimaryClick(currentIssue ?: openedIssue) },
            onDismiss = {
                isRequestInProgress = false
                sendEvent(ScanEvent.DismissIssueDialog)
            },
        )
    }
}

private fun AppIssueType.Permissions.requestedPermissions(): Array<String> = when (this) {
    is AppIssueType.Permissions.Bluetooth -> getBluetoothPermission()
    is AppIssueType.Permissions.FineLocation -> arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    is AppIssueType.Permissions.PostNotification ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) arrayOf(Manifest.permission.POST_NOTIFICATIONS)
        else emptyArray()
}

@Composable
fun BottomNavBar(
    currentDestination: NavDestination?,
    selectNewDestination: (BottomNavRoutes) -> Unit
) {
    NavigationBar(windowInsets = NavigationBarDefaults.windowInsets) {
        BottomNavRoutes.entries.forEach { destination ->
            NavigationBarItem(
                selected = currentDestination?.hasRoute(destination.routeClass) == true,
                onClick = { selectNewDestination(destination) },
                icon = {
                    Icon(
                        imageVector = ImageVector.vectorResource(destination.icon),
                        contentDescription = ""
                    )
                },
                label = { Text(stringResource(destination.label)) }
            )
        }
    }

}

private val previewDevices = setOf(
    BluetoothDeviceUi(name = "InfiniTime", macAddress = "A1:A2:A3:A4:A5:A6", rssi = -52),
    BluetoothDeviceUi(name = "InfiniTime", macAddress = "B1:B2:B3:B4:B5:B6", rssi = -81),
    BluetoothDeviceUi(name = "Mi Band 7", macAddress = "C1:C2:C3:C4:C5:C6", rssi = -66),
    BluetoothDeviceUi(name = "JBL Flip 5", macAddress = "D1:D2:D3:D4:D5:D6", rssi = -90),
)

@Preview(showBackground = true, heightDp = 640)
@Composable
fun ScanNewDeviceContentIdlePreview() {
    PineTimeGearCompanionAppTheme {
        ScanNewDeviceContent(
            scannedDevices = emptySet(),
            scanButtonState = ScanButtonState.READY_FOR_SCANNING,
            onScanButtonClick = {},
            selectDevice = {}
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
fun ScanNewDeviceContentIssuePreview() {
    PineTimeGearCompanionAppTheme {
        ScanNewDeviceContent(
            scannedDevices = emptySet(),
            scanButtonState = ScanButtonState.ISSUE,
            onScanButtonClick = {},
            selectDevice = {}
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
fun ScanNewDeviceContentScanningPreview() {
    PineTimeGearCompanionAppTheme {
        ScanNewDeviceContent(
            scannedDevices = previewDevices,
            scanButtonState = ScanButtonState.IS_SCANNING,
            onScanButtonClick = {},
            selectDevice = {}
        )
    }
}
