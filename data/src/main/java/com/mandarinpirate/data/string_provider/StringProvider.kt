package com.mandarinpirate.data.string_provider

import androidx.annotation.StringRes

interface StringProvider {
    fun getString(@StringRes id: Int): String
    fun getString(@StringRes id: Int, vararg formatArgs:Any): String
}