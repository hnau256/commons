package org.hnau.commons.app.projector.fractal.utils

import org.hnau.commons.gen.fold.annotations.Fold

@Fold
enum class ToneDirection {
    Lighter, Darker;

    companion object
}

val ToneDirection.opposite: ToneDirection
    get() = fold(
        ifLighter = { ToneDirection.Darker },
        ifDarker = { ToneDirection.Lighter },
    )
