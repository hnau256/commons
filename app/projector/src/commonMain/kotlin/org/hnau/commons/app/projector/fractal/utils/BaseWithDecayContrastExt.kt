package org.hnau.commons.app.projector.fractal.utils

import org.hnau.commons.app.model.theme.color.Contrast
import org.hnau.commons.app.projector.fractal.distance.Distance

fun BaseWithDecay.Companion.contrast(
    initial: Contrast,
    decay: Double,
): BaseWithDecay<Contrast> = BaseWithDecay.double(
    initial = initial.contrast,
    decay = decay,
    baseline = Contrast.min.contrast
).map(::Contrast)

private val contrasts: OverlayTypeValues<SaturationValues<BaseWithDecay<Contrast>>> = OverlayTypeValues(
    container = SaturationValues(
        active = BaseWithDecay.contrast(
            initial = Contrast(2.0),
            decay = 0.8,
        ),
        neutral = BaseWithDecay.contrast(
            initial = Contrast(1.1),
            decay = 0.8,
        ),
    ),
    content = SaturationValues(
        active = BaseWithDecay.contrast(
            initial = Contrast(9.0),
            decay = 0.9,
        ),
        neutral = BaseWithDecay.contrast(
            initial = Contrast(7.0),
            decay = 0.9,
        ),
    ),
)

fun Mood.contrast(
    overlayType: OverlayType,
    distance: Distance,
): Contrast = contrasts[overlayType][saturation][distance]

private val Mood.saturation: Saturation
    get() = foldRaw(
        ifActive = { Saturation.Active },
        ifError = { Saturation.Active },
        ifNeutral = { Saturation.Neutral },
    )
