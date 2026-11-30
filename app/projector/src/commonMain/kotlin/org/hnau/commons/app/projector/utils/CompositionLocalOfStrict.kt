package org.hnau.commons.app.projector.utils

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf

inline fun <reified T> compositionLocalOfStrict(): ProvidableCompositionLocal<T> =
    compositionLocalOf { error("${T::class.simpleName} is not provided") }