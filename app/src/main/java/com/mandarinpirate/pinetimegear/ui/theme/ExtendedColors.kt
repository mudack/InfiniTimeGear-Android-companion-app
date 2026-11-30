package com.mandarinpirate.pinetimegear.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Named colors Material 3 doesn't have. They follow the scheme's light/dark mode
// (derived from the background), so they work with dynamic color too.

private val ColorScheme.isDark: Boolean get() = background.luminance() < 0.5f

/** "Connected", steps ring, checks */
val ColorScheme.success: Color get() = if (isDark) SuccessDark else SuccessLight

/** Amber: "connecting", low battery (11–20 %) */
val ColorScheme.warning: Color get() = if (isDark) WarmAccentDark else WarmAccentLight

/** Yellow: distance ring */
val ColorScheme.highlight: Color get() = if (isDark) YellowDark else YellowLight
