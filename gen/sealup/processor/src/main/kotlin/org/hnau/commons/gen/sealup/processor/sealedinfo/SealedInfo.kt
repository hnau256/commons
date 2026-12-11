package org.hnau.commons.gen.sealup.processor.sealedinfo

import arrow.core.NonEmptyList
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSTypeParameter
import com.google.devtools.ksp.symbol.Visibility
import org.hnau.commons.gen.common.Visibility as CodegenVisibility

data class SealedInfo(
    val parent: KSClassDeclaration,
    val variants: NonEmptyList<Variant>,
    val serializable: Boolean,
    val ordinal: Boolean,
    val name: Boolean,
    val sealedInterfaceName: String,
    val fold: Boolean,
    val factoryMethods: ParentExtension?,
    val overrides: List<Override>,
    val visibility: CodegenVisibility,
) {
    data class ParentExtension(
        val companion: KSClassDeclaration,
    )

    data class Variant(
        val wrapped: Wrapped?,
        val wrapperClass: String,
        val wrapperIdentifier: String,
        val serialName: String,
    ) {
        data class Wrapped(
            val type: KSType,
            val pointer: Pointer,
        ) {
            sealed interface Pointer {
                data class Class(
                    val property: String,
                    val constructors: List<Constructor>,
                ) : Pointer

                data object Object : Pointer
            }
        }

        data class Constructor(
            val parameters: List<Parameter>,
        ) {
            data class Parameter(
                val name: String?,
                val type: KSType,
            )
        }

        companion object
    }

    data class Override(
        val name: String,
        val result: KSType,
        val type: Type,
        val visibility: Visibility,
        val receiver: KSType?,
        val typeParameters: List<KSTypeParameter>,
        val annotations: List<KSAnnotation>,
    ) {
        sealed interface Type {
            data class Function(
                val arguments: List<Argument>,
            ) : Type {
                data class Argument(
                    val name: String,
                    val type: KSType,
                )
            }

            data class Property(
                val mutable: Boolean,
            ) : Type
        }

        companion object
    }

    companion object
}
