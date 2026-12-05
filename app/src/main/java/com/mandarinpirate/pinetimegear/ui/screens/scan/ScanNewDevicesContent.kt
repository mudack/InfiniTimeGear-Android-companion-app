package com.mandarinpirate.pinetimegear.ui.screens.scan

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.entities.BluetoothDeviceUi
import com.mandarinpirate.pinetimegear.ui.screens.scan.components.BleDeviceCard
import com.mandarinpirate.pinetimegear.ui.screens.scan.components.DeviceGroupHeader
import com.mandarinpirate.pinetimegear.ui.theme.PineTimeGearCompanionAppTheme

private const val HEADER_ANIMATION_MS = 600
private const val RADAR_WAVE_PERIOD_MS = 2400
private const val RADAR_WAVE_COUNT = 3
private const val RADAR_TO_ICON_RATIO = 2.4f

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
    selectDevice: (BluetoothDeviceUi) -> Unit,
    bonding: BondingUiState = BondingUiState.Idle,
    cardsEnabled: Boolean = true,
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
                ScannedDeviceList(
                    devices = scannedDevices,
                    bonding = bonding,
                    cardsEnabled = cardsEnabled,
                    selectDevice = selectDevice,
                )
            }
        }
        ScanButton(
            state = scanButtonState,
            isBlocked = bonding is BondingUiState.InProgress,
            onClick = onScanButtonClick,
        )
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
    bonding: BondingUiState,
    cardsEnabled: Boolean,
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
                    isBonding = bonding == BondingUiState.InProgress(device.macAddress),
                    enabled = cardsEnabled,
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
                        isBonding = bonding == BondingUiState.InProgress(device.macAddress),
                        enabled = cardsEnabled,
                        onClick = { selectDevice(device) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanButton(state: ScanButtonState, isBlocked: Boolean, onClick: () -> Unit) {
    val buttonModifier = Modifier
        .fillMaxWidth()
        .padding(vertical = dimensionResource(R.dimen.scan_button_vertical_padding))
        .height(dimensionResource(R.dimen.scan_button_height))

    when (state) {
        ScanButtonState.ISSUE -> Button(modifier = buttonModifier, onClick = onClick, enabled = false) {
            Text(stringResource(R.string.scan_button_fix_issues_first))
        }

        ScanButtonState.READY_FOR_SCANNING -> Button(modifier = buttonModifier, onClick = onClick, enabled = !isBlocked) {
            Text(stringResource(R.string.scan_button_start))
        }

        ScanButtonState.IS_SCANNING -> OutlinedButton(modifier = buttonModifier, onClick = onClick, enabled = !isBlocked) {
            Text(stringResource(R.string.scan_button_stop))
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
