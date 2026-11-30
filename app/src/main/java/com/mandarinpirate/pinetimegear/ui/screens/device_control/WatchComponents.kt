package com.mandarinpirate.pinetimegear.ui.screens.device_control

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.theme.highlight
import com.mandarinpirate.pinetimegear.ui.theme.success
import com.mandarinpirate.pinetimegear.ui.theme.warning

private const val CONTENT_SIZE_ANIMATION_MS = 250
private const val RING_ANIMATION_MS = 600
private const val RING_START_ANGLE = 135f
private const val RING_SWEEP_ANGLE = 270f
private const val PULSE_PERIOD_MS = 800
private const val DISABLED_ALPHA = 0.38f
private const val MUTED_ALPHA = 0.5f
private const val BATTERY_LOW_PERCENT = 20
private const val BATTERY_CRITICAL_PERCENT = 10

// ---------- Watch card ----------

@Composable
fun WatchCard(
    name: String,
    connection: ConnectionState,
    lastSeenAtMillis: Long?,
    onConnect: () -> Unit,
    onCancel: () -> Unit,
    onEnableBluetooth: () -> Unit,
) {
    val isConnected = connection == ConnectionState.CONNECTED
    Card(
        shape = RoundedCornerShape(dimensionResource(R.dimen.watch_card_corner_radius)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .animateContentSize(tween(CONTENT_SIZE_ANIMATION_MS))
                .padding(dimensionResource(R.dimen.watch_card_padding))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(dimensionResource(R.dimen.watch_avatar_size))
                        .background(
                            color = if (isConnected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(dimensionResource(R.dimen.watch_avatar_corner_radius)),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        modifier = Modifier.size(dimensionResource(R.dimen.watch_avatar_icon_size)),
                        painter = painterResource(R.drawable.ic_watch),
                        contentDescription = null,
                        tint = if (isConnected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(dimensionResource(R.dimen.watch_space_medium)))
                Column {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(dimensionResource(R.dimen.watch_space_tiny)))
                    StatusChip(connection = connection, lastSeenAtMillis = lastSeenAtMillis)
                }
            }

            val buttonModifier = Modifier
                .padding(top = dimensionResource(R.dimen.watch_space_medium))
                .fillMaxWidth()
                .height(dimensionResource(R.dimen.watch_button_height))
            when {
                isConnected -> Unit
                connection.isConnecting -> FilledTonalButton(modifier = buttonModifier, onClick = onCancel) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(dimensionResource(R.dimen.watch_button_progress_size)),
                        strokeWidth = dimensionResource(R.dimen.watch_button_progress_stroke),
                    )
                    Spacer(Modifier.width(dimensionResource(R.dimen.watch_space_small)))
                    Text(stringResource(R.string.watch_btn_cancel))
                }

                connection == ConnectionState.WAITING_FOR_BLUETOOTH ->
                    ButtonWithBluetoothIcon(buttonModifier, stringResource(R.string.watch_btn_turn_on_bluetooth), onEnableBluetooth)

                else -> ButtonWithBluetoothIcon(buttonModifier, stringResource(R.string.watch_btn_connect), onConnect)
            }
        }
    }
}

@Composable
private fun ButtonWithBluetoothIcon(modifier: Modifier, text: String, onClick: () -> Unit) {
    Button(modifier = modifier, onClick = onClick) {
        Icon(
            modifier = Modifier.size(dimensionResource(R.dimen.watch_button_icon_size)),
            painter = painterResource(R.drawable.ic_bluetooth),
            contentDescription = null,
        )
        Spacer(Modifier.width(dimensionResource(R.dimen.watch_space_small)))
        Text(text)
    }
}

@Composable
private fun StatusChip(connection: ConnectionState, lastSeenAtMillis: Long?) {
    val context = LocalContext.current
    val dotColor = when {
        connection == ConnectionState.CONNECTED -> MaterialTheme.colorScheme.success
        connection.isConnecting -> MaterialTheme.colorScheme.warning
        else -> MaterialTheme.colorScheme.outline
    }
    val label = when (connection) {
        ConnectionState.CONNECTED -> stringResource(R.string.watch_status_connected)
        ConnectionState.CONNECTING -> stringResource(R.string.watch_status_connecting)
        ConnectionState.RECONNECTING -> stringResource(R.string.watch_status_reconnecting)
        ConnectionState.WAITING_FOR_BLUETOOTH -> stringResource(R.string.watch_status_waiting_bluetooth)
        ConnectionState.ERROR -> stringResource(R.string.watch_status_error)
        ConnectionState.DISCONNECTED -> if (lastSeenAtMillis != null) {
            stringResource(R.string.watch_status_disconnected_last_seen, formatTime(context, lastSeenAtMillis))
        } else {
            stringResource(R.string.watch_status_disconnected)
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        val dotAlpha = if (connection.isConnecting) {
            rememberInfiniteTransition(label = "statusDot").animateFloat(
                initialValue = 1f,
                targetValue = 0.3f,
                animationSpec = infiniteRepeatable(tween(PULSE_PERIOD_MS), RepeatMode.Reverse),
                label = "statusDotAlpha",
            ).value
        } else {
            1f
        }
        Box(
            Modifier
                .size(dimensionResource(R.dimen.watch_status_dot_size))
                .alpha(dotAlpha)
                .background(dotColor, CircleShape)
        )
        Spacer(Modifier.width(dimensionResource(R.dimen.watch_space_small)))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------- Battery ----------

@Composable
fun BatteryCard(
    battery: BatteryUi?,
    isConnected: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val levelColor = when {
        battery == null -> MaterialTheme.colorScheme.onSurfaceVariant
        battery.percent <= BATTERY_CRITICAL_PERCENT -> MaterialTheme.colorScheme.error
        battery.percent <= BATTERY_LOW_PERCENT -> MaterialTheme.colorScheme.warning
        else -> MaterialTheme.colorScheme.primary
    }.let { if (battery != null && !isConnected) it.copy(alpha = MUTED_ALPHA) else it }

    val caption = when {
        battery == null -> stringResource(R.string.battery_no_data)
        battery.updatedAtMillis == null -> stringResource(R.string.battery_caption)
        !isConnected -> stringResource(R.string.battery_caption_at, formatTime(context, battery.updatedAtMillis))
        else -> {
            val minutes = minutesSince(battery.updatedAtMillis)
            when {
                minutes == 0L -> stringResource(R.string.battery_caption_updated_just_now)
                minutes < MINUTES_IN_HOUR -> stringResource(R.string.battery_caption_updated_minutes_ago, minutes)
                else -> stringResource(R.string.battery_caption_at, formatTime(context, battery.updatedAtMillis))
            }
        }
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(dimensionResource(R.dimen.watch_tile_corner_radius)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = dimensionResource(R.dimen.battery_card_min_height))
                .padding(horizontal = dimensionResource(R.dimen.watch_card_padding)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BatteryIcon(
                level = battery?.percent,
                isCharging = battery?.isCharging == true,
                color = levelColor,
                modifier = Modifier.size(
                    width = dimensionResource(R.dimen.battery_icon_width),
                    height = dimensionResource(R.dimen.battery_icon_height),
                ),
            )
            Spacer(Modifier.width(dimensionResource(R.dimen.watch_space_medium)))
            Column(Modifier.weight(1f)) {
                Text(
                    text = battery?.let { stringResource(R.string.battery_value, it.percent) }
                        ?: stringResource(R.string.value_unknown),
                    style = MaterialTheme.typography.displaySmall,
                    color = levelColor,
                )
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Vertical battery filled from the bottom by [level]; a bolt inside while charging; empty outline when unknown */
@Composable
private fun BatteryIcon(level: Int?, isCharging: Boolean, color: Color, modifier: Modifier) {
    val boltColor = MaterialTheme.colorScheme.surfaceContainer
    Canvas(modifier) {
        val stroke = 1.5.dp.toPx()
        val capHeight = size.height * 0.08f
        val capWidth = size.width * 0.45f
        val corner = CornerRadius(2.dp.toPx())

        drawRoundRect(
            color = color,
            topLeft = Offset((size.width - capWidth) / 2, 0f),
            size = Size(capWidth, capHeight),
            cornerRadius = corner,
        )
        val bodyTop = capHeight
        val bodyHeight = size.height - capHeight
        drawRoundRect(
            color = color,
            topLeft = Offset(stroke / 2, bodyTop + stroke / 2),
            size = Size(size.width - stroke, bodyHeight - stroke),
            cornerRadius = corner,
            style = Stroke(stroke),
        )
        if (level != null) {
            val inset = stroke * 2
            val innerHeight = bodyHeight - inset * 2
            val fillHeight = innerHeight * (level.coerceIn(0, 100) / 100f)
            drawRoundRect(
                color = color,
                topLeft = Offset(inset, bodyTop + inset + innerHeight - fillHeight),
                size = Size(size.width - inset * 2, fillHeight),
                cornerRadius = CornerRadius(1.dp.toPx()),
            )
        }
        if (isCharging) {
            val w = size.width
            val top = bodyTop + bodyHeight * 0.2f
            val h = bodyHeight * 0.6f
            val bolt = Path().apply {
                moveTo(w * 0.58f, top)
                lineTo(w * 0.22f, top + h * 0.56f)
                lineTo(w * 0.48f, top + h * 0.56f)
                lineTo(w * 0.40f, top + h)
                lineTo(w * 0.78f, top + h * 0.42f)
                lineTo(w * 0.52f, top + h * 0.42f)
                close()
            }
            drawPath(bolt, boltColor)
        }
    }
}

// ---------- Today ----------

@Composable
fun TodayTiles(today: TodayActivityUi, onClick: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Row(horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.watch_space_between_tiles))) {
        ActivityTile(
            modifier = Modifier.weight(1f),
            value = today.steps?.let { formatSteps(it, locale) } ?: stringResource(R.string.value_unknown),
            label = stringResource(R.string.today_steps_label),
            fraction = goalFraction(today.steps, today.stepsGoal),
            color = MaterialTheme.colorScheme.success,
            onClick = onClick,
        )
        ActivityTile(
            modifier = Modifier.weight(1f),
            value = today.distanceMeters?.let {
                stringResource(R.string.today_distance_value, formatKilometers(it, locale))
            } ?: stringResource(R.string.value_unknown),
            label = stringResource(R.string.today_distance_label),
            fraction = goalFraction(today.distanceMeters, today.distanceGoalMeters),
            color = MaterialTheme.colorScheme.highlight,
            onClick = onClick,
        )
    }
}

@Composable
private fun ActivityTile(
    modifier: Modifier,
    value: String,
    label: String,
    fraction: Float,
    color: Color,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier,
        onClick = onClick,
        shape = RoundedCornerShape(dimensionResource(R.dimen.watch_tile_corner_radius)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimensionResource(R.dimen.watch_space_medium)),
            contentAlignment = Alignment.Center,
        ) {
            ProgressRing(
                fraction = fraction,
                color = color,
                size = dimensionResource(R.dimen.activity_ring_size),
                thickness = dimensionResource(R.dimen.activity_ring_thickness),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 270° arc with the gap at the bottom, starting bottom-left; animates from 0 on first show */
@Composable
private fun ProgressRing(fraction: Float, color: Color, size: Dp, thickness: Dp) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val progress = remember { Animatable(0f) }
    LaunchedEffect(fraction) { progress.animateTo(fraction, tween(RING_ANIMATION_MS)) }

    Canvas(Modifier.size(size)) {
        val strokePx = thickness.toPx()
        val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
        val topLeft = Offset(strokePx / 2, strokePx / 2)
        drawArc(
            color = trackColor,
            startAngle = RING_START_ANGLE,
            sweepAngle = RING_SWEEP_ANGLE,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(strokePx, cap = StrokeCap.Round),
        )
        if (progress.value > 0f) {
            drawArc(
                color = color,
                startAngle = RING_START_ANGLE,
                sweepAngle = RING_SWEEP_ANGLE * progress.value,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(strokePx, cap = StrokeCap.Round),
            )
        }
    }
}

// ---------- Quick actions ----------

@Composable
fun QuickActions(
    isFindEnabled: Boolean,
    onFindWatch: () -> Unit,
    onCharts: () -> Unit,
    onSettings: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.watch_space_between_tiles))) {
        QuickActionButton(Modifier.weight(1f), R.drawable.ic_vibration, stringResource(R.string.action_find_watch), isFindEnabled, onFindWatch)
        QuickActionButton(Modifier.weight(1f), R.drawable.ic_bar_chart, stringResource(R.string.action_charts), true, onCharts)
        QuickActionButton(Modifier.weight(1f), R.drawable.ic_settings, stringResource(R.string.action_settings), true, onSettings)
    }
}

@Composable
private fun QuickActionButton(
    modifier: Modifier,
    icon: Int,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .height(dimensionResource(R.dimen.quick_action_height))
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(dimensionResource(R.dimen.watch_tile_corner_radius)),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                modifier = Modifier.size(dimensionResource(R.dimen.quick_action_icon_size)),
                painter = painterResource(icon),
                contentDescription = null,
            )
            Spacer(Modifier.height(dimensionResource(R.dimen.watch_space_tiny)))
            Text(text = label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

// ---------- About device ----------

@Composable
fun AboutDeviceCard(
    macAddress: String,
    deviceInfo: DeviceInfoUi,
    onCopyMac: (String) -> Unit,
    onInstallFirmware: () -> Unit,
) {
    val unknown = stringResource(R.string.value_unknown)
    Card(
        shape = RoundedCornerShape(dimensionResource(R.dimen.watch_tile_corner_radius)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        InfoRow(stringResource(R.string.about_model), stringResource(R.string.about_model_value))
        HorizontalDivider()
        InfoRow(stringResource(R.string.about_firmware), deviceInfo.firmwareVersion ?: unknown)
        HorizontalDivider()
        InfoRow(stringResource(R.string.about_hardware), deviceInfo.hardwareVersion ?: unknown)
        HorizontalDivider()
        MacRow(macAddress = macAddress, onCopy = onCopyMac)
        HorizontalDivider()
        Surface(onClick = onInstallFirmware, color = Color.Transparent) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dimensionResource(R.dimen.about_row_height))
                    .padding(start = dimensionResource(R.dimen.watch_card_padding), end = dimensionResource(R.dimen.watch_space_medium)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.about_install_firmware),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(R.dimen.about_row_height))
            .padding(horizontal = dimensionResource(R.dimen.watch_card_padding)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MacRow(macAddress: String, onCopy: (String) -> Unit) {
    var isRevealed by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(R.dimen.about_row_height))
            // long press copies the full MAC even while it's masked
            .combinedClickable(onClick = {}, onLongClick = { onCopy(macAddress) })
            .padding(start = dimensionResource(R.dimen.watch_card_padding), end = dimensionResource(R.dimen.watch_space_tiny)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(R.string.about_mac),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = if (isRevealed) macAddress else maskMacAddress(macAddress),
            style = MaterialTheme.typography.bodyLarge,
            fontFamily = FontFamily.Monospace,
        )
        IconButton(onClick = { isRevealed = !isRevealed }) {
            Icon(
                painter = painterResource(if (isRevealed) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                contentDescription = stringResource(if (isRevealed) R.string.about_mac_hide else R.string.about_mac_show),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
