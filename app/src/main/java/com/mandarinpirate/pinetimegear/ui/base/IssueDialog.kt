package com.mandarinpirate.pinetimegear.ui.base

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.entities.IssueDialogContent
import com.mandarinpirate.pinetimegear.ui.theme.PineTimeGearCompanionAppTheme
import com.mandarinpirate.pinetimegear.ui.theme.issueColors

private const val SCRIM_DIM_AMOUNT = 0.6f

/**
 * Centered issue dialog: icon, "what to do" title, one-line explanation, "What you get" block,
 * full-width stacked buttons.
 *
 * @param isRequestInProgress a system request (permission / enable Bluetooth) is on screen: spinner on the main button
 * @param isResolved the issue is gone: the icon turns into a green check and buttons are hidden.
 *        Closing the dialog after a short delay is up to the caller.
 */
@Composable
fun IssueDialog(
    content: IssueDialogContent,
    isRequestInProgress: Boolean,
    isResolved: Boolean,
    onPrimaryClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        DimAndBlurBehind()
        IssueDialogCard(
            content = content,
            isRequestInProgress = isRequestInProgress,
            isResolved = isResolved,
            onPrimaryClick = onPrimaryClick,
            onDismiss = onDismiss,
        )
    }
}

/** 60 % scrim; on Android 12+ also blurs what is behind the dialog (if the device allows cross-window blur) */
@Composable
internal fun DimAndBlurBehind() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val blurRadiusPx = with(LocalDensity.current) {
        dimensionResource(R.dimen.issue_dialog_blur_radius).roundToPx()
    }
    SideEffect {
        window.setDimAmount(SCRIM_DIM_AMOUNT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = blurRadiusPx }
        }
    }
}

@Composable
private fun IssueDialogCard(
    content: IssueDialogContent,
    isRequestInProgress: Boolean,
    isResolved: Boolean,
    onPrimaryClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = issueColors()
    val padding = dimensionResource(R.dimen.issue_dialog_padding)

    Surface(
        modifier = Modifier
            .padding(horizontal = padding)
            .widthIn(max = dimensionResource(R.dimen.issue_dialog_max_width))
            .fillMaxWidth(),
        shape = RoundedCornerShape(dimensionResource(R.dimen.issue_dialog_corner_radius)),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val circleColor = if (isResolved) colors.success else colors.accent
            Box(
                modifier = Modifier
                    .size(dimensionResource(R.dimen.issue_dialog_icon_circle_size))
                    .background(circleColor.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(targetState = isResolved, label = "issueDialogIcon") { resolved ->
                    Icon(
                        modifier = Modifier.size(dimensionResource(R.dimen.issue_dialog_icon_size)),
                        painter = painterResource(if (resolved) R.drawable.ic_check_circle else content.icon),
                        contentDescription = null,
                        tint = if (resolved) colors.success else colors.accent,
                    )
                }
            }

            Spacer(Modifier.height(dimensionResource(R.dimen.issue_dialog_space_large)))
            Text(
                text = content.title,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(dimensionResource(R.dimen.issue_dialog_space_small)))
            Text(
                text = content.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (content.benefits.isNotEmpty()) {
                Spacer(Modifier.height(dimensionResource(R.dimen.issue_dialog_space_large)))
                BenefitsBlock(benefits = content.benefits, checkColor = colors.success)
            }

            AnimatedVisibility(visible = !isResolved) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    content.settingsPath?.let { path ->
                        Spacer(Modifier.height(dimensionResource(R.dimen.issue_dialog_space_large)))
                        Text(
                            text = path,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(dimensionResource(R.dimen.issue_dialog_space_large)))
                    Button(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(dimensionResource(R.dimen.issue_dialog_button_height)),
                        // disabled while the system request is open, so a second tap can't launch it twice
                        enabled = !isRequestInProgress,
                        onClick = onPrimaryClick,
                    ) {
                        if (isRequestInProgress) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(dimensionResource(R.dimen.issue_dialog_progress_size)),
                                strokeWidth = dimensionResource(R.dimen.issue_dialog_progress_stroke),
                            )
                        } else {
                            Text(content.primaryButton)
                        }
                    }
                    content.laterButton?.let { later ->
                        TextButton(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(dimensionResource(R.dimen.issue_dialog_button_height)),
                            onClick = onDismiss,
                        ) {
                            Text(later)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BenefitsBlock(benefits: List<String>, checkColor: androidx.compose.ui.graphics.Color) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(dimensionResource(R.dimen.issue_dialog_benefits_corner_radius)),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier.padding(dimensionResource(R.dimen.issue_dialog_benefits_padding)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.issue_dialog_space_small)),
        ) {
            Text(
                text = stringResource(R.string.issue_dialog_benefits_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            benefits.forEach { benefit ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        modifier = Modifier.size(dimensionResource(R.dimen.issue_dialog_benefit_icon_size)),
                        painter = painterResource(R.drawable.ic_check_circle),
                        contentDescription = null,
                        tint = checkColor,
                    )
                    Spacer(Modifier.width(dimensionResource(R.dimen.issue_dialog_space_small)))
                    Text(text = benefit, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private val previewContent = IssueDialogContent(
    icon = R.drawable.ic_bluetooth,
    title = "Bluetooth access needed",
    message = "Android asks for it before the app can see nearby devices.",
    benefits = listOf("Find and connect your PineTime", "Stay connected to the watch"),
    primaryButton = "Allow",
    laterButton = "Later",
)

@Preview(showBackground = true)
@Composable
fun IssueDialogCardPreview() {
    PineTimeGearCompanionAppTheme {
        IssueDialogCard(previewContent, isRequestInProgress = false, isResolved = false, onPrimaryClick = {}, onDismiss = {})
    }
}

@Preview(showBackground = true)
@Composable
fun IssueDialogCardSettingsPreview() {
    PineTimeGearCompanionAppTheme {
        IssueDialogCard(
            previewContent.copy(
                primaryButton = "Open settings",
                settingsPath = "Settings → Apps → PineTime Gear → Permissions → Nearby devices",
            ),
            isRequestInProgress = false, isResolved = false, onPrimaryClick = {}, onDismiss = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
fun IssueDialogCardResolvedPreview() {
    PineTimeGearCompanionAppTheme {
        IssueDialogCard(previewContent, isRequestInProgress = false, isResolved = true, onPrimaryClick = {}, onDismiss = {})
    }
}
