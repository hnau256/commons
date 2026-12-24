package org.hnau.commons.app.projector.fractal.utils

import org.hnau.commons.gen.fold.annotations.Fold

@Fold
sealed interface Mood {

    data class Neutral(
        val activatableImportance: Importance? = Importance.default,
    ) : Mood

    data object Error : Mood

    data class Active(
        val importance: Importance = Importance.default,
    ) : Mood {

        companion object {

            val default: Active = Active(
                importance = Importance.default,
            )
        }
    }

    companion object {

        val default: Mood
            get() = Neutral(
                activatableImportance = Importance.default,
            )
    }
}