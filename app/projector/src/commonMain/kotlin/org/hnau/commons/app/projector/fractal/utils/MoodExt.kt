package org.hnau.commons.app.projector.fractal.utils

import org.hnau.commons.kotlin.foldNullable

fun Mood.activate(): Mood = foldRaw(
    ifActive = { mood -> mood },
    ifError = { mood -> mood },
    ifNeutral = { neutral ->
        neutral.activatableImportance.foldNullable(
            ifNull = { neutral },
            ifNotNull = { importance ->
                Mood.Active(
                    importance = importance,
                )
            },
        )
    },
)