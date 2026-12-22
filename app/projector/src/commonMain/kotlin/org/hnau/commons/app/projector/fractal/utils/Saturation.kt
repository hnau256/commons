package org.hnau.commons.app.projector.fractal.utils

import org.hnau.commons.gen.enumvalues.annotations.EnumValues
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@EnumValues
internal enum class Saturation {
    Active, Neutral;

    companion object
}
