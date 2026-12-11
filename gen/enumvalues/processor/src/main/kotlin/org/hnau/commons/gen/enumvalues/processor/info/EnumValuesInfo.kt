package org.hnau.commons.gen.enumvalues.processor.info

import arrow.core.NonEmptyList
import com.google.devtools.ksp.symbol.KSClassDeclaration
import org.hnau.commons.gen.common.Visibility

data class EnumValuesInfo(
    val enumClass: KSClassDeclaration,
    val serializable: Boolean,
    val valuesClass: String,
    val enumIdentifier: String,
    val entries: NonEmptyList<Entry>,
    val visibility: Visibility,
) {

    @JvmInline
    value class Entry(
        val name: String,
    )

    companion object
}