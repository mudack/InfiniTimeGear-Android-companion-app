package com.mandarinpirate.pinetimegear.ui.entities

import androidx.annotation.DrawableRes

data class IssueMessageUI(
    val message: String,
    val reason: String,
    @param:DrawableRes
    @get:DrawableRes
    val icon: Int,
    val type: AppIssueType
)
