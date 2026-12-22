package org.hnau.commons.app.projector.fractal

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import org.hnau.commons.app.projector.fractal.context.FContext
import org.hnau.commons.app.projector.fractal.utils.activate
import org.hnau.commons.app.projector.fractal.utils.rememberFShape
import org.hnau.commons.app.projector.fractal.utils.withActionOrElse
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.foldNullable

@Composable
fun SButton(
    actionOrElseOrDisabled: ActionOrElse<Unit, *>?,
    titleOrIcon: TitleOrIcon,
    modifier: Modifier = Modifier,
    shape: Shape = rememberFShape(),
) {
    FContext(
        update = {
            copy(
                mood = actionOrElseOrDisabled.foldNullable(
                    ifNull = { mood },
                    ifNotNull = { mood.activate() },
                ),
            )
        }
    ) {
        SPanel(
            actionOrElseOrDisabled = actionOrElseOrDisabled,
            modifier = modifier,
            shape = shape,
            contentOrientation = Orientation.Horizontal,
        ) {
            STitleOrIcon(
                titleOrIcon = titleOrIcon.withActionOrElse(
                    actionOrElseOrDisabled = actionOrElseOrDisabled,
                ),
            )
        }
    }
}
