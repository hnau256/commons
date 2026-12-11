package org.hnau.commons.app.test.app.projector

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.CropDin
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Earbuds
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schema
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import arrow.optics.Iso
import kotlinx.coroutines.CoroutineScope
import org.hnau.commons.app.projector.fractal.SButton
import org.hnau.commons.app.projector.fractal.SContentWithActions
import org.hnau.commons.app.projector.fractal.SIcon
import org.hnau.commons.app.projector.fractal.SPanel
import org.hnau.commons.app.projector.fractal.SScreen
import org.hnau.commons.app.projector.fractal.SText
import org.hnau.commons.app.projector.fractal.input.InputProjector
import org.hnau.commons.app.projector.fractal.input.createInputProjector
import org.hnau.commons.app.projector.fractal.input.type.toInputProjectorPrototype
import org.hnau.commons.app.projector.fractal.size.SizeType
import org.hnau.commons.app.projector.fractal.table.STableHeader
import org.hnau.commons.app.projector.fractal.table.lazy.SLazyTable
import org.hnau.commons.app.projector.fractal.table.lazy.Subtable
import org.hnau.commons.app.projector.fractal.table.lazy.cell
import org.hnau.commons.app.projector.fractal.table.lazy.item
import org.hnau.commons.app.projector.uikit.line.weight
import org.hnau.commons.app.projector.utils.Drawable
import org.hnau.commons.app.projector.utils.Orientation
import org.hnau.commons.app.projector.utils.ProjectorSavableDelegate
import org.hnau.commons.app.projector.utils.TitleOrIcon
import org.hnau.commons.app.test.app.model.Config
import org.hnau.commons.app.test.app.model.FormModel

internal class FormProjector(
    scope: CoroutineScope,
    private val model: FormModel,
) {

    private val flag: InputProjector = model
        .flag
        .toInputProjectorPrototype()
        .createInputProjector(
            scope = scope,
            title = "Flag",
            startAccessory = { SIcon(Drawable.Vector(Icons.Default.Mood)) },
        )


    private val decimal: InputProjector = model
        .decimal
        .toInputProjectorPrototype(
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next,
            ),
            requestFocusOnStart = true,
        )
        .createInputProjector(
            scope = scope,
            title = "Decimal",
            startAccessory = { SIcon(Drawable.Vector(Icons.Default.CropDin)) },
        ) { state, _ ->
            "Unable parse '$state' to BigDecimal"
        }


    private val integer: InputProjector = model
        .integer
        .toInputProjectorPrototype(
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next,
            ),
        )
        .createInputProjector(
            scope = scope,
            title = "Integer",
            startAccessory = { SIcon(Drawable.Vector(Icons.Default.Earbuds)) },
        ) { state, _ ->
            "Unable parse '$state' to BigInteger"
        }

    private val text = model
        .text
        .toInputProjectorPrototype(
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                capitalization = KeyboardCapitalization.Sentences,
            ),
        )
        .createInputProjector(
            scope = scope,
            title = "Text",
            startAccessory = { SIcon(Drawable.Vector(Icons.Default.Chair)) },
        ) { state, _ -> "String '$state' is too short" }

    private val variant: InputProjector = model
        .variant
        .toInputProjectorPrototype {
            SText(it.name)
        }
        .createInputProjector(
            scope = scope,
            title = "Variant",
            startAccessory = { SIcon(Drawable.Vector(Icons.Default.Schema)) },
        )

    private val fraction: InputProjector = model
        .fraction
        .toInputProjectorPrototype(
            floatIso = Iso.id(),
        )
        .createInputProjector(
            scope = scope,
            title = "Fraction",
            startAccessory = { SIcon(Drawable.Vector(Icons.Default.DonutLarge)) },
        )

    private val savableDelegate: ProjectorSavableDelegate<Config> = ProjectorSavableDelegate(
        scope = scope,
        model = model.savableDelegate,
        notSaved = {
            SCell {
                SPanel {
                    SText(
                        text = "Config is not saved",
                        type = SizeType.Large,
                    )
                }
            }
        },
        save = "Save",
        edit = "Edit",
        reset = "Reset",
    )

    @Composable
    fun Content(
        contentPadding: PaddingValues,
    ) {
        SScreen(
            contentPadding = contentPadding,
            title = { SText("Form") },
        ) {
            SContentWithActions(
                content = {
                    SLazyTable(
                        orientation = Orientation.Vertical,
                    ) {
                        cell(key = "flag") { flag.Content() }
                        cell(key = "decimal") { decimal.Content() }
                        cell(key = "integer") { integer.Content() }
                        item { STableHeader { SText("Subtitle") } }
                        cell(key = "text") { text.Content() }
                        cell(key = "variant") { variant.Content() }
                        cell(key = "fraction") { fraction.Content() }
                        item { STableHeader { SText("Subtitle") } }
                        cell(key = "custom_top") {
                            Subtable {
                                SCell(modifier = Modifier.weight(1f)) { SPanel { SText("A") } }
                                SCell(modifier = Modifier.weight(1f)) { SPanel { SText("B") } }
                                SCell(modifier = Modifier.weight(1f)) { SPanel { SText("C") } }
                            }
                        }
                        cell(key = "custom_bottom") {
                            Subtable {
                                SCell(modifier = Modifier.weight(1f)) { SPanel { SText("D") } }
                                SCell(modifier = Modifier.weight(1f)) { SPanel { SText("E") } }
                            }
                        }
                    }
                },
                actions = {
                    SButton(
                        actionOrElseOrDisabled = model
                            .savableDelegate
                            .saveOrInactive
                            .collectAsState()
                            .value
                            ?.collectAsState()
                            ?.value,
                        titleOrIcon = TitleOrIcon.Both(
                            title = "Save",
                            icon = Drawable.Vector(Icons.Default.Save),
                        )
                    )
                }
            )
            savableDelegate.Dialog()
        }
    }

}