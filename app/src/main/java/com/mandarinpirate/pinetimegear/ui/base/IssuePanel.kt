package com.mandarinpirate.pinetimegear.ui.base

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.mandarinpirate.pinetimegear.R
import com.mandarinpirate.pinetimegear.ui.entities.AppIssueType
import com.mandarinpirate.pinetimegear.ui.entities.IssueLevel
import com.mandarinpirate.pinetimegear.ui.entities.IssueMessageUI
import com.mandarinpirate.pinetimegear.ui.entities.IssuePermissionStatus
import com.mandarinpirate.pinetimegear.ui.theme.OnWarmContainerDark
import com.mandarinpirate.pinetimegear.ui.theme.OnWarmContainerLight
import com.mandarinpirate.pinetimegear.ui.theme.PineTimeGearCompanionAppTheme
import com.mandarinpirate.pinetimegear.ui.theme.SuccessDark
import com.mandarinpirate.pinetimegear.ui.theme.SuccessLight
import com.mandarinpirate.pinetimegear.ui.theme.WarmAccentDark
import com.mandarinpirate.pinetimegear.ui.theme.WarmAccentLight
import com.mandarinpirate.pinetimegear.ui.theme.WarmContainerDark
import com.mandarinpirate.pinetimegear.ui.theme.WarmContainerLight
import kotlinx.coroutines.delay
import kotlin.reflect.KClass

/** How long a fixed row shows its green check before collapsing */
private const val FIXED_ROW_VISIBLE_MS = 700L

/** Rough duration of the default exit animations, used to clean up after the panel is gone */
private const val PANEL_EXIT_ANIMATION_MS = 400L

private class IssuePanelColors(
    val container: Color,
    val content: Color,
    val accent: Color,
    val success: Color,
)

@Composable
private fun issuePanelColors(): IssuePanelColors =
    if (isSystemInDarkTheme()) {
        IssuePanelColors(WarmContainerDark, OnWarmContainerDark, WarmAccentDark, SuccessDark)
    } else {
        IssuePanelColors(WarmContainerLight, OnWarmContainerLight, WarmAccentLight, SuccessLight)
    }

private data class IssueRowState(val issue: IssueMessageUI, val isFixed: Boolean)

/**
 * One row per issue kind: a permission switching from NOT_GRANTED to DENIED
 * is the same row with new text, not "fixed + new issue".
 */
private val AppIssueType.rowKey: KClass<out AppIssueType> get() = this::class

/**
 * Issues that disappear from [issues] are not removed at once: the row shows a green check,
 * then collapses. When every issue is fixed, the whole panel slides up.
 */
@Composable
fun IssuePanel(
    modifier: Modifier = Modifier,
    issues: List<IssueMessageUI>,
    onIssueButtonClick: (IssueMessageUI) -> Unit,
) {
    // Seeded from the first issues so the panel is drawn at once (also makes @Preview work)
    val initialKeys = remember { issues.map { it.type.rowKey }.toSet() }
    val rows = remember {
        mutableStateListOf(*issues.map { IssueRowState(it, isFixed = false) }.toTypedArray())
    }
    var isPanelVisible by remember { mutableStateOf(issues.isNotEmpty()) }
    val hasOpenIssues = issues.isNotEmpty()

    LaunchedEffect(issues) {
        val openKeys = issues.map { it.type.rowKey }.toSet()
        issues.forEach { issue ->
            val index = rows.indexOfFirst { it.issue.type.rowKey == issue.type.rowKey }
            val row = IssueRowState(issue, isFixed = false)
            if (index >= 0) rows[index] = row else rows.add(row)
        }
        for (index in rows.indices) {
            val row = rows[index]
            if (!row.isFixed && row.issue.type.rowKey !in openKeys) {
                rows[index] = row.copy(isFixed = true)
            }
        }
    }

    LaunchedEffect(hasOpenIssues) {
        if (hasOpenIssues) {
            isPanelVisible = true
        } else {
            delay(FIXED_ROW_VISIBLE_MS)
            isPanelVisible = false
            delay(PANEL_EXIT_ANIMATION_MS)
            rows.removeAll { it.isFixed }
        }
    }

    val colors = issuePanelColors()
    AnimatedVisibility(
        modifier = modifier,
        visible = isPanelVisible,
        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = slideOutVertically { -it } + shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimensionResource(R.dimen.issue_panel_outer_padding)),
            shape = RoundedCornerShape(dimensionResource(R.dimen.issue_panel_corner_radius)),
            color = colors.container,
            contentColor = colors.content,
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = dimensionResource(R.dimen.issue_panel_max_height))
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = dimensionResource(R.dimen.issue_panel_inner_horizontal_padding),
                        vertical = dimensionResource(R.dimen.issue_panel_inner_vertical_padding),
                    ),
            ) {
                rows.forEach { row ->
                    key(row.issue.type.rowKey) {
                        AnimatedIssueRow(
                            row = row,
                            animateIn = row.issue.type.rowKey !in initialKeys,
                            colors = colors,
                            onButtonClick = { onIssueButtonClick(row.issue) },
                            onCollapsed = { rows.remove(row) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedIssueRow(
    row: IssueRowState,
    animateIn: Boolean,
    colors: IssuePanelColors,
    onButtonClick: () -> Unit,
    onCollapsed: () -> Unit,
) {
    val visibleState = remember { MutableTransitionState(!animateIn).apply { targetState = true } }

    LaunchedEffect(row.isFixed) {
        if (row.isFixed) {
            delay(FIXED_ROW_VISIBLE_MS)
            visibleState.targetState = false
        } else {
            visibleState.targetState = true
        }
    }

    if (row.isFixed && visibleState.isIdle && !visibleState.currentState) {
        LaunchedEffect(Unit) { onCollapsed() }
    }

    AnimatedVisibility(
        visibleState = visibleState,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        IssueRow(issue = row.issue, isFixed = row.isFixed, colors = colors, onButtonClick = onButtonClick)
    }
}

@Composable
private fun IssueRow(
    issue: IssueMessageUI,
    isFixed: Boolean,
    colors: IssuePanelColors,
    onButtonClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = dimensionResource(R.dimen.issue_row_vertical_padding)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val iconCircleColor = if (isFixed) colors.success else colors.accent
        Box(
            modifier = Modifier
                .size(dimensionResource(R.dimen.issue_row_icon_circle_size))
                .background(iconCircleColor.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(targetState = isFixed, label = "issueIcon") { fixed ->
                Icon(
                    modifier = Modifier.size(dimensionResource(R.dimen.issue_row_icon_size)),
                    painter = painterResource(if (fixed) R.drawable.ic_check_circle else issue.icon),
                    contentDescription = null,
                    tint = if (fixed) colors.success else colors.accent,
                )
            }
        }
        Spacer(Modifier.width(dimensionResource(R.dimen.issue_row_space_between)))
        Column(Modifier.weight(1f)) {
            Text(text = issue.message, style = MaterialTheme.typography.titleSmall)
            Text(
                text = issue.reason,
                style = MaterialTheme.typography.bodySmall,
                color = colors.content.copy(alpha = 0.75f),
            )
        }
        if (!isFixed) {
            TextButton(onClick = onButtonClick) {
                Text(
                    text = stringResource(
                        when (issue.type.level) {
                            IssueLevel.FIXABLE -> R.string.issue_message_btn_fix
                            IssueLevel.NOT_FIXABLE, IssueLevel.WARNING -> R.string.issue_message_btn_show
                        }
                    ),
                    color = colors.accent,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun IssuePanelPreview() {
    PineTimeGearCompanionAppTheme {
        IssuePanel(
            issues = listOf(
                IssueMessageUI(
                    message = stringResource(R.string.issue_enable_bluetooth),
                    reason = stringResource(R.string.issue_reason_bluetooth_off),
                    icon = R.drawable.ic_bluetooth_disabled,
                    type = AppIssueType.BluetoothIsNotEnabled,
                ),
                IssueMessageUI(
                    message = stringResource(R.string.issue_title_location_permission_is_not_granted),
                    reason = stringResource(R.string.issue_reason_location_permission),
                    icon = R.drawable.ic_location,
                    type = AppIssueType.Permissions.FineLocation(IssuePermissionStatus.NOT_GRANTED),
                ),
                IssueMessageUI(
                    message = stringResource(R.string.issue_title_notification_permission_is_not_granted),
                    reason = stringResource(R.string.issue_reason_notification_permission),
                    icon = R.drawable.ic_notifications,
                    type = AppIssueType.Permissions.PostNotification(IssuePermissionStatus.NOT_GRANTED),
                ),
            ),
            onIssueButtonClick = {},
        )
    }
}
