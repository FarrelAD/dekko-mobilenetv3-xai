package com.farrelad.dekko.ui.state

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

sealed interface UiText {
    data class Dynamic(val value: String) : UiText

    data class Resource(
        @StringRes val resId: Int,
        val args: List<Any> = emptyList(),
    ) : UiText

    @Composable
    fun asString(): String =
        when (this) {
            is Dynamic -> value
            is Resource -> {
                if (args.isEmpty()) {
                    stringResource(resId)
                } else {
                    val resolvedArgs =
                        args.map { arg ->
                            if (arg is UiText) arg.asString() else arg
                        }.toTypedArray()
                    @Suppress("SpreadOperator")
                    stringResource(resId, *resolvedArgs)
                }
            }
        }
}
