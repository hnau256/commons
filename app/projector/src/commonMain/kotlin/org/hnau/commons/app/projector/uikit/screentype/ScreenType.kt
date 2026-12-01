package org.hnau.commons.app.projector.uikit.screentype

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.hnau.commons.app.projector.utils.compositionLocalOfStrict

enum class ScreenType {

    Full,
    Compact;

    companion object {

        val CompactMaxWidth: Dp = 512.dp

        fun fromWidth(width: Dp): ScreenType = if (width <= CompactMaxWidth) {
            Compact
        } else {
            Full
        }
    }
}

val LocalScreenType: ProvidableCompositionLocal<ScreenType> = compositionLocalOfStrict()
