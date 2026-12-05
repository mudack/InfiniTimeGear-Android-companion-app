package com.mandarinpirate.pinetimegear.ui.screens.scan.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.entities.BluetoothDeviceUi
import com.mandarinpirate.pinetimegear.ui.entities.SIGNAL_LEVEL_MAX

private const val DISABLED_ALPHA = 0.38f
private val BONDING_INDICATOR_SIZE = 20.dp

@Composable
fun BleDeviceCard(
    modifier: Modifier = Modifier,
    device: BluetoothDeviceUi,
    showSignal: Boolean = true,
    isBonding: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        shape = RoundedCornerShape(dimensionResource(R.dimen.device_card_corner_radius)),
        onClick = onClick,
        enabled = enabled,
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
            if (isBonding) {
                Spacer(Modifier.width(dimensionResource(R.dimen.device_card_space_between)))
                CircularProgressIndicator(
                    modifier = Modifier.size(BONDING_INDICATOR_SIZE),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp,
                )
            } else if (showSignal) {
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

/** [onToggle] == null means the group can't be collapsed */
@Composable
internal fun DeviceGroupHeader(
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
