package org.hnau.commons.gen.common

import com.squareup.kotlinpoet.KModifier

// @Fold недоступен: процессорные модули не могут обрабатывать сами себя
inline fun <O> Visibility.fold(
    ifPublic: () -> O,
    ifInternal: () -> O,
): O = when (this) {
    Visibility.Public -> ifPublic()
    Visibility.Internal -> ifInternal()
}

val Visibility.modifiers: List<KModifier>
    get() = fold(
        ifPublic = { emptyList() },
        ifInternal = { listOf(KModifier.INTERNAL) },
    )
