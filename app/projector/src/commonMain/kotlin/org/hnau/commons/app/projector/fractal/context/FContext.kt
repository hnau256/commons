package org.hnau.commons.app.projector.fractal.context

import org.hnau.commons.app.model.theme.color.Tone
import org.hnau.commons.app.model.theme.fold
import org.hnau.commons.app.model.theme.palette.Palettes
import org.hnau.commons.app.projector.fractal.utils.Mood
import org.hnau.commons.app.projector.fractal.utils.ToneDirection

data class FContext(
    val palettes: Palettes,
    val mood: Mood,
    val tone: Tone,
    val toneDirection: ToneDirection,
) {

    companion object {

        fun createBase(
            palettes: Palettes,
        ): FContext = FContext(
            palettes = palettes,
            mood = Mood.default,
            tone = palettes.brightness.fold(
                ifLight = { Tone.create(92.0) },
                ifDark = { Tone.create(6.0) },
            ),
            toneDirection = palettes.brightness.fold(
                ifLight = { ToneDirection.Darker },
                ifDark = { ToneDirection.Lighter },
            ),
        )
    }
}