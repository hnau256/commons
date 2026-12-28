package org.hnau.commons.app.test.app.projector

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import arrow.core.nonEmptyListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import org.hnau.commons.app.projector.fractal.SActions
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SContentWithActions
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SLine
import org.hnau.commons.app.projector.fractal.SMainWithAdditional
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.STabs
import org.hnau.commons.app.projector.fractal.STagged
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.context.FContext
import org.hnau.commons.app.projector.fractal.distance.DistanceOffset
import org.hnau.commons.app.projector.fractal.table.STable
import org.hnau.commons.app.projector.fractal.table.STableHeader
import org.hnau.commons.app.projector.fractal.table.Subtable
import org.hnau.commons.app.projector.fractal.utils.Mood
import org.hnau.commons.app.projector.fractal.utils.activate
import org.hnau.commons.app.projector.uikit.bubble.Bubble
import org.hnau.commons.app.projector.uikit.bubble.BubblesShower
import org.hnau.commons.app.projector.uikit.line.weight
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.app.test.app.model.ActionModel
import org.hnau.commons.gen.pipe.annotations.Pipe
import org.hnau.commons.kotlin.KeyValue
import org.hnau.commons.kotlin.coroutines.ActionOrElse
import org.hnau.commons.kotlin.coroutines.actionOrCancelIfExecuting
import org.hnau.commons.kotlin.coroutines.flow.state.mapState
import org.hnau.commons.kotlin.coroutines.instant
import kotlin.time.Duration.Companion.seconds

internal class ActionProjector(
    scope: CoroutineScope,
    private val model: ActionModel,
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {

        val bubblesShower: BubblesShower
    }

    private val fakeAction = actionOrCancelIfExecuting(scope) {
        delay(1.seconds)
        dependencies.bubblesShower.showBubble(
            Bubble(
                text = "Fake action finished"
            )
        )
    }

    private val configItems: StateFlow<List<KeyValue<String, String>>> = model
        .config
        .mapState(scope) { config ->
            listOf(
                "Flag" to config.flag.toString(),
                "Decimal" to config.decimal.toString(),
                "Integer" to config.integer.toString(),
                "Text" to config.text,
                "Scheme" to config.scheme.name,
                "Fraction" to config.fraction.toString(),
            ).map { (title, value) ->
                KeyValue(title, value)
            }
        }

    @Composable
    fun Content(
        contentPadding: PaddingValues
    ) {
        SScreen(
            contentPadding = contentPadding,
            title = {
                val items = remember { nonEmptyListOf("One", "Two", "Three") }
                val selected = remember { mutableStateOf(items.first()) }
                STabs(
                    items = items,
                    getSelection = selected::value::get,
                    onSelectionChanged = selected::value::set,
                ) { item ->
                    SText(item)
                }
            },
            actions = {
                Action(
                    actionOrElseOrDisabled = fakeAction.collectAsState().value,
                    titleOrIcon = TitleOrIcon.Icon(Drawable.Vector(Icons.Default.OpenInFull))
                )
                Action(
                    actionOrElseOrDisabled = fakeAction.collectAsState().value,
                    titleOrIcon = TitleOrIcon.Both(
                        icon = Drawable.Text("Bank of Cyprus"),
                        title = "BoC",
                    )
                )
            }
        ) {
            SContentWithActions(
                content = {
                    SMainWithAdditional(
                        main = {
                            Box {
                                FContext(
                                    update = {
                                        copy(
                                            mood = mood.activate(),
                                        )
                                    }
                                ) {
                                    STagged(
                                        tag = {
                                            SIcon(
                                                Drawable.Painter(
                                                    rememberVectorPainter(
                                                        Icons.Default.Construction,
                                                    )
                                                )
                                            )
                                        },
                                        value = { SText("VALUE") },
                                    )
                                }
                            }
                        },
                        additional = {
                            SLine(
                                orientation = Orientation.Vertical,
                            ) {
                                STableHeader { SText("Config") }
                                STable(
                                    orientation = Orientation.Vertical,
                                ) {
                                    Subtable {
                                        val rows = configItems
                                            .collectAsState()
                                            .value
                                        Subtable {
                                            rows.forEach { (title) ->
                                                SCell {
                                                    SPanel {
                                                        SText(title)
                                                    }
                                                }
                                            }
                                        }
                                        Subtable(
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            rows.forEach { (_, value) ->
                                                SCell {
                                                    SPanel {
                                                        FContext(
                                                            update = {
                                                                copy(
                                                                    mood = Mood.Active.default,
                                                                )
                                                            },
                                                        ) {
                                                            SText(value)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    SActions {
                                        SButton(
                                            actionOrElseOrDisabled = ActionOrElse.instant(model.editConfig),
                                            titleOrIcon = TitleOrIcon.Both(
                                                title = "Edit",
                                                icon = Drawable.Vector(Icons.Default.Edit),
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    )
                },
                actions = {
                    SButton(
                        actionOrElseOrDisabled = model.doAction.collectAsState().value,
                        titleOrIcon = TitleOrIcon.Both(
                            title = "Do action",
                            icon = Drawable.Vector(Icons.Default.RocketLaunch),
                        ),
                    )
                }
            )
        }
    }
}