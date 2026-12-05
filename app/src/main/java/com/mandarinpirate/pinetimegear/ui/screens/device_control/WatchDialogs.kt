package com.mandarinpirate.pinetimegear.ui.screens.device_control

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.base.DimAndBlurBehind
import com.mandarinpirate.pinetimegear.ui.entities.IssueDialogContent
import com.mandarinpirate.pinetimegear.ui.entities.IssuePermissionStatus

private const val FIND_PULSE_PERIOD_MS = 1600
private const val FIND_PULSE_WAVES = 3

@Composable
fun RenameWatchDialog(
    currentName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_dialog_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.rename_dialog_hint)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.rename_dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        },
    )
}

/** Why BLUETOOTH_CONNECT is needed; same format as the permission dialogs of the scan screen */
@Composable
fun connectPermissionDialogContent(
    status: IssuePermissionStatus,
    purpose: PermissionPurpose,
): IssueDialogContent {
    val isDenied = status == IssuePermissionStatus.DENIED
    val isDelete = purpose == PermissionPurpose.DELETE
    return IssueDialogContent(
        icon = R.drawable.ic_bluetooth,
        title = stringResource(
            if (isDelete) R.string.delete_permission_title else R.string.connect_permission_title
        ),
        message = stringResource(
            if (isDelete) R.string.delete_permission_message else R.string.connect_permission_message
        ),
        benefits = if (isDelete) emptyList() else listOf(
            stringResource(R.string.issue_dialog_benefit_stay_connected),
            stringResource(R.string.connect_permission_benefit_auto_update),
        ),
        primaryButton = stringResource(
            if (isDenied) R.string.issue_dialog_btn_open_settings else R.string.issue_dialog_btn_allow
        ),
        laterButton = stringResource(R.string.issue_dialog_btn_later),
        settingsPath = if (isDenied) {
            stringResource(R.string.issue_dialog_settings_path_nearby_devices, stringResource(R.string.app_name))
        } else {
            null
        },
    )
}

/** Same card style as the issue dialogs: centered, 28 dp corners, 24 dp padding, stacked full-width buttons */
@Composable
fun RemoveWatchDialog(
    watchName: String,
    onRemove: (deleteHistory: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var deleteHistory by rememberSaveable { mutableStateOf(false) }
    val padding = dimensionResource(R.dimen.issue_dialog_padding)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DimAndBlurBehind()
        Surface(
            modifier = Modifier
                .padding(horizontal = padding)
                .widthIn(max = dimensionResource(R.dimen.issue_dialog_max_width))
                .fillMaxWidth(),
            shape = RoundedCornerShape(dimensionResource(R.dimen.issue_dialog_corner_radius)),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(padding), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(dimensionResource(R.dimen.issue_dialog_icon_circle_size))
                        .background(MaterialTheme.colorScheme.errorContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        modifier = Modifier.size(dimensionResource(R.dimen.issue_dialog_icon_size)),
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                Spacer(Modifier.height(dimensionResource(R.dimen.issue_dialog_space_large)))
                Text(
                    text = stringResource(R.string.remove_dialog_title, watchName),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(dimensionResource(R.dimen.issue_dialog_space_large)))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = deleteHistory, role = Role.Checkbox, onValueChange = { deleteHistory = it }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = deleteHistory, onCheckedChange = null)
                    Spacer(Modifier.width(dimensionResource(R.dimen.watch_space_small)))
                    Text(text = stringResource(R.string.remove_dialog_delete_history), style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(dimensionResource(R.dimen.issue_dialog_space_large)))
                Button(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(dimensionResource(R.dimen.watch_button_height)),
                    onClick = { onRemove(deleteHistory) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(R.string.remove_dialog_confirm))
                }
                TextButton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(dimensionResource(R.dimen.watch_button_height)),
                    onClick = onDismiss,
                ) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindWatchSheet(onFound: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onFound,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = dimensionResource(R.dimen.watch_screen_horizontal_padding))
                .navigationBarsPadding()
                .padding(bottom = dimensionResource(R.dimen.watch_space_large)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                PulseRings(Modifier.size(dimensionResource(R.dimen.find_watch_pulse_size)))
                Box(
                    modifier = Modifier
                        .size(dimensionResource(R.dimen.watch_avatar_size))
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        modifier = Modifier.size(dimensionResource(R.dimen.watch_avatar_icon_size)),
                        painter = painterResource(R.drawable.ic_watch),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.height(dimensionResource(R.dimen.watch_space_medium)))
            Text(text = stringResource(R.string.find_watch_vibrating), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(dimensionResource(R.dimen.watch_space_large)))
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dimensionResource(R.dimen.watch_button_height)),
                onClick = onFound,
            ) {
                Text(stringResource(R.string.find_watch_found))
            }
        }
    }
}

/** Circles expanding from the watch icon, forever, one cycle = 1.6 s */
@Composable
private fun PulseRings(modifier: Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val iconRadius = dimensionResource(R.dimen.watch_avatar_size) / 2
    val progress by rememberInfiniteTransition(label = "findPulse").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(FIND_PULSE_PERIOD_MS, easing = LinearEasing)),
        label = "findPulseProgress",
    )
    Canvas(modifier) {
        val minRadius = iconRadius.toPx()
        val maxRadius = size.minDimension / 2
        repeat(FIND_PULSE_WAVES) { index ->
            val p = (progress + index.toFloat() / FIND_PULSE_WAVES) % 1f
            drawCircle(
                color = color.copy(alpha = (1f - p) * 0.6f),
                radius = minRadius + (maxRadius - minRadius) * p,
                style = Stroke(2.dp.toPx()),
            )
        }
    }
}
