package org.hnau.commons.app.projector.fractal.context

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.hnau.commons.app.model.color.dynamic.hct.Hct
import org.hnau.commons.app.model.color.dynamic.hct.HctSolver
import org.hnau.commons.app.model.color.dynamic.palettes.TonalPalette
import org.hnau.commons.app.model.theme.color.Contrast
import org.hnau.commons.app.model.theme.color.Tone
import org.hnau.commons.app.model.theme.fold
import org.hnau.commons.app.model.theme.palette.PaletteType
import org.hnau.commons.app.projector.fractal.distance.LocalDistance
import org.hnau.commons.app.projector.fractal.utils.OverlayType
import org.hnau.commons.app.projector.fractal.utils.ToneDirection
import org.hnau.commons.app.projector.fractal.utils.contrast
import org.hnau.commons.app.projector.fractal.utils.fold
import org.hnau.commons.app.projector.fractal.utils.opposite
import org.hnau.commons.kotlin.foldBoolean
import kotlin.math.absoluteValue
import org.hnau.commons.app.model.color.dynamic.contrast.Contrast as ContrastUtils

val FContext.color: Color
    get() = palettes
        .palettes[palette]
        .getHct(tone.raw)
        .toInt()
        .let(::Color)

@Composable
fun FContext.overlay(
    overlayType: OverlayType,
): FContext = findContrastedTone(
    contrast = mood.contrast(
        overlayType = overlayType,
        distance = LocalDistance.current,
    ),
)

@Composable
fun FContext.contentOverlay(): FContext = overlay(
    overlayType = OverlayType.Content,
)

@Composable
fun FContext.containerOverlay(): FContext = overlay(
    overlayType = OverlayType.Container,
)

private val FContext.palette: PaletteType
    get() = mood.fold(
        ifActive = { importance ->
            importance.fold(
                ifPrimary = { PaletteType.Primary },
                ifSecondary = { PaletteType.Secondary },
                ifTertiary = { PaletteType.Tertiary },
            )
        },
        ifNeutral = { PaletteType.Neutral },
        ifError = { PaletteType.Error }
    )

private fun FContext.findContrastedTone(
    contrast: Contrast,
): FContext {

    val palette = palettes.palettes[palette]

    val baseResult = tone.contrastWithError(
        direction = toneDirection,
        palette = palette,
        ratio = contrast,
    )

    if (baseResult != null && baseResult.error < 1.0) {
        return copy(
            tone = baseResult.tone,
        )
    }

    val oppositeDirection = toneDirection.opposite
    val oppositeResult = tone.contrastWithError(
        direction = oppositeDirection,
        palette = palette,
        ratio = contrast,
    )

    return when {
        baseResult != null && oppositeResult != null -> {
            if (baseResult.error <= oppositeResult.error) {
                copy(
                    tone = baseResult.tone,
                )
            } else {
                copy(
                    tone = oppositeResult.tone,
                    toneDirection = oppositeDirection,
                )
            }
        }

        baseResult != null -> copy(
            tone = baseResult.tone,
        )

        oppositeResult != null -> copy(
            tone = oppositeResult.tone,
            toneDirection = oppositeDirection,
        )

        else -> (tone > averageTone).foldBoolean(
            ifTrue = {
                copy(
                    tone = Tone.min,
                    toneDirection = ToneDirection.Lighter,
                )
            },
            ifFalse = {
                copy(
                    tone = Tone.max,
                    toneDirection = ToneDirection.Darker,
                )
            },
        )
    }
}

private val averageTone: Tone = (Tone.min + Tone.max) / 2

private fun Tone.contrastWithError(
    direction: ToneDirection,
    palette: TonalPalette,
    ratio: Contrast,
): ToneWithError? = direction
    .fold(
        ifLighter = { ContrastUtils.lighter(raw, ratio.contrast) },
        ifDarker = { ContrastUtils.darker(raw, ratio.contrast) },
    )
    ?.let(Tone.Companion::create)
    ?.let { tone ->
        val rawTone = tone.raw
        ToneWithError(
            tone = tone,
            error = run {
                val argb = HctSolver.solveToInt(
                    hueDegrees = palette.hue,
                    chroma = palette.chroma,
                    lstar = rawTone,
                )
                val actualHct = Hct.fromInt(argb)
                val toneError = (rawTone - actualHct.tone).absoluteValue
                val chromaError = (palette.chroma - actualHct.chroma).absoluteValue
                toneError * 0.9 + chromaError * 0.1
            }
        )
    }

private data class ToneWithError(
    val tone: Tone,
    val error: Double,
)