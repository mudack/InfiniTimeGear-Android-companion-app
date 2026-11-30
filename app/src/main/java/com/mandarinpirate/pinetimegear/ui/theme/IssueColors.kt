package com.mandarinpirate.pinetimegear.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Soft warm "attention" palette shared by the issue panel and issue dialogs */
class IssueColors(
    val container: Color,
    val content: Color,
    val accent: Color,
    val success: Color,
)

@Composable
fun issueColors(): IssueColors =
    if (isSystemInDarkTheme()) {
        IssueColors(WarmContainerDark, OnWarmContainerDark, WarmAccentDark, SuccessDark)
    } else {
        IssueColors(WarmContainerLight, OnWarmContainerLight, WarmAccentLight, SuccessLight)
    }
