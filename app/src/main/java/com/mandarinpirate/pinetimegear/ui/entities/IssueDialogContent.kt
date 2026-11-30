package com.mandarinpirate.pinetimegear.ui.entities

import androidx.annotation.DrawableRes

/**
 * Texts and icon of an issue dialog.
 * [benefits] — 0..2 short lines for the "What you get" block (block is hidden when empty).
 * [settingsPath] — where to enable the access by hand; shown when Android no longer shows the request.
 * [laterButton] — null for issues the user can only acknowledge (e.g. unsupported hardware).
 */
data class IssueDialogContent(
    @param:DrawableRes
    @get:DrawableRes
    val icon: Int,
    val title: String,
    val message: String,
    val benefits: List<String>,
    val primaryButton: String,
    val laterButton: String?,
    val settingsPath: String? = null,
)
