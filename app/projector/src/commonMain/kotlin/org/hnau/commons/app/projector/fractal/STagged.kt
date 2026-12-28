package org.hnau.commons.app.projector.fractal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import org.hnau.commons.app.projector.fractal.context.LocalFContext
import org.hnau.commons.app.projector.fractal.context.color
import org.hnau.commons.app.projector.fractal.context.overlay
import org.hnau.commons.app.projector.fractal.distance.DistanceOffset
import org.hnau.commons.app.projector.fractal.distance.LocalDistance
import org.hnau.commons.app.projector.fractal.padding.LocalContentPadding
import org.hnau.commons.app.projector.fractal.padding.LocalContentPaddingBox
import org.hnau.commons.app.projector.fractal.size.units
import org.hnau.commons.app.projector.fractal.table.utils.closeAt
import org.hnau.commons.app.projector.fractal.utils.CornersShapeMinRadiusFactor
import org.hnau.commons.app.projector.fractal.utils.FShape
import org.hnau.commons.app.projector.fractal.utils.LocalShapeCorners
import org.hnau.commons.app.projector.fractal.utils.OverlayType
import org.hnau.commons.app.projector.uikit.line.LinePosition
import org.hnau.commons.app.projector.uikit.line.weight
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.kotlin.map

@Composable
fun STagged(
    modifier: Modifier = Modifier,
    tag: @Composable () -> Unit,
    value: @Composable () -> Unit,
) {
    LocalContentPaddingBox(
        modifier = modifier,
    ) {
        val borderWidth = LocalDistance.current.units.borderWidth
        DistanceOffset {
            val units = LocalDistance.current.units
            val padding = units.paddingValues.horizontal.small
            var tagPosition: LayoutCoordinates? = null
            val tagBackgroundFContext = LocalFContext.current.overlay(
                OverlayType.Container
            )
            val outCornerRadii =
                units.cornerRadius.let { max -> (max * CornersShapeMinRadiusFactor)..max }
            val outCorners = LocalShapeCorners.current
            val outShape = FShape(
                tableCorners = outCorners,
                cornerRadii = outCornerRadii,
            )
            val inShape: FShape = outCorners
                .closeAt(
                    orientation = Orientation.Horizontal,
                    position = LinePosition(
                        isFirst = false,
                        isLast = true,
                    ),
                )
                .let { inCorners ->
                    FShape(
                        tableCorners = inCorners,
                        cornerRadii = outCornerRadii.map { (it - borderWidth).coerceAtLeast(0.dp) }
                    )
                }
            val tagBackgroundColor = tagBackgroundFContext.color
            val layoutDirection = LocalLayoutDirection.current
            val density = LocalDensity.current
            val borderWidthPx = with(density) { borderWidth.roundToPx() }
            SLine(
                orientation = Orientation.Horizontal,
                modifier = modifier.drawBehind {
                    val tagPosition = requireNotNull(tagPosition)
                    val outOutline = outShape.createOutline(
                        size = size,
                        layoutDirection = layoutDirection,
                        density = density,
                    )
                    val inOutline = inShape.createOutline(
                        size = Size(
                            size.width - tagPosition.size.width - borderWidthPx,
                            size.height - borderWidthPx * 2,
                        ),
                        layoutDirection = layoutDirection,
                        density = density,
                    )
                    val outPath = Path().apply {
                        addOutline(outOutline)
                    }
                    val inPath = Path().apply {
                        addOutline(inOutline)
                        translate(
                            Offset(
                                x = tagPosition.size.width.toFloat(),
                                y = borderWidthPx.toFloat(),
                            )
                        )
                    }
                    val outline = Path().apply {
                        op(
                            path1 = outPath,
                            path2 = inPath,
                            operation = PathOperation.Difference,
                        )
                    }
                    drawPath(
                        path = outline,
                        color = tagBackgroundColor,
                    )
                },
            ) {
                CompositionLocalProvider(
                    value = LocalContentPadding provides padding,
                ) {
                    Box(
                        modifier = Modifier.onGloballyPositioned { coordinates ->
                            tagPosition = coordinates
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        CompositionLocalProvider(
                            value = LocalFContext provides tagBackgroundFContext,
                        ) {
                            tag()
                        }
                    }
                    Box(
                        modifier = Modifier.padding(
                            end = borderWidth,
                            top = borderWidth,
                            bottom = borderWidth,
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        value()
                    }
                }
            }
        }
    }
}