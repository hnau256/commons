package org.hnau.commons.gen.fold.processor.info.generator

import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LambdaTypeName
import com.squareup.kotlinpoet.MemberName
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeVariableName
import org.hnau.commons.gen.common.modifiers
import org.hnau.commons.gen.fold.processor.info.FoldInfo
import org.hnau.commons.gen.fold.processor.info.generator.utils.className
import org.hnau.commons.gen.fold.processor.info.generator.utils.isEnum
import org.hnau.commons.gen.fold.processor.info.generator.utils.nonEmptyEntriesPropertyName
import org.hnau.commons.gen.fold.processor.info.generator.utils.uppercasedIdentifier
import org.hnau.commons.gen.common.codeBlock

private val nonEmptyListClassName = ClassName("arrow.core", "NonEmptyList")

private val toNonEmptyListOrThrowMember = MemberName("arrow.core", "toNonEmptyListOrThrow")

private fun List<TypeVariableName>.resultTypeVariable(): TypeVariableName {
    val usedNames = mapTo(mutableSetOf()) { it.name }
    val name = generateSequence("R") { "${it}_fold" }
        .first { it !in usedNames }
    return TypeVariableName(name)
}

fun FoldInfo.toFoldRawFunSpec(): FunSpec {
    val classTypeVars = this.typeVariables
    val returnType = classTypeVars.resultTypeVariable()
    return FunSpec
        .builder("foldRaw")
        .apply {
            modifiers += visibility.modifiers
            modifiers += KModifier.INLINE

            typeVariables += returnType
            classTypeVars.forEach { typeVariables += it }

            receiver(
                if (classTypeVars.isEmpty()) className
                else className.parameterizedBy(*classTypeVars.toTypedArray())
            )
            returns(returnType)

            variants.forEach { variant ->
                val variantType: TypeName = if (variant.typeVariables.isNotEmpty() &&
                    variant.resolution !is FoldInfo.Resolution.Object
                ) {
                    variant.className.parameterizedBy(*variant.typeVariables.toTypedArray())
                } else {
                    variant.className
                }
                addParameter(
                    "if${variant.uppercasedIdentifier}",
                    LambdaTypeName.get(
                        parameters = arrayOf(
                            ParameterSpec.builder("variant", variantType).build(),
                        ),
                        returnType = returnType,
                    ),
                )
            }
        }
        .addCode(
            codeBlock {
                variants.joinToString(
                    prefix = "return when (this) {\n",
                    postfix = "\n}",
                    separator = "\n",
                ) { variant ->
                    val left = if (isEnum) {
                        use(variant.className) + ".${variant.identifier}"
                    } else {
                        "is " + use(variant.className)
                    }
                    val right = "if${variant.uppercasedIdentifier}(this)"
                    "\t$left -> $right"
                }
            }
        )
        .build()
}

private fun FoldInfo.toVariantPropertySpec(
    propertyName: String,
    type: TypeName,
    value: (index: Int, variant: FoldInfo.Variant) -> String,
): PropertySpec {
    val classTypeVars = typeVariables
    return PropertySpec
        .builder(propertyName, type)
        .apply {
            modifiers += visibility.modifiers
            classTypeVars.forEach { addTypeVariable(it) }

            receiver(
                if (classTypeVars.isEmpty()) className
                else className.parameterizedBy(*classTypeVars.toTypedArray())
            )

            getter(
                FunSpec
                    .getterBuilder()
                    .addCode(
                        codeBlock {
                            variants
                                .mapIndexed { index, variant ->
                                    "\tif${variant.uppercasedIdentifier} = { ${value(index, variant)} }"
                                }
                                .joinToString(
                                    prefix = "return foldRaw(\n",
                                    postfix = "\n)",
                                    separator = ",\n",
                                )
                        }
                    )
                    .build()
            )
        }
        .build()
}

fun FoldInfo.toOrdinalPropertySpec(): PropertySpec? {
    if (!ordinal) return null
    return toVariantPropertySpec(
        propertyName = "ordinal",
        type = ClassName("kotlin", "Int"),
        value = { index, _ -> index.toString() },
    )
}

fun FoldInfo.toNamePropertySpec(): PropertySpec? {
    if (!name) return null
    return toVariantPropertySpec(
        propertyName = "name",
        type = ClassName("kotlin", "String"),
        value = { _, variant -> "\"${variant.identifier}\"" },
    )
}

fun FoldInfo.toNonEmptyEntriesPropertySpecs(): List<PropertySpec> {
    if (!nonEmptyEntries) return emptyList()

    val nonEmptyListType = nonEmptyListClassName.parameterizedBy(className)

    val entriesProperty = PropertySpec
        .builder(
            name = nonEmptyEntriesPropertyName,
            type = nonEmptyListType,
        )
        .addModifiers(KModifier.PRIVATE)
        .initializer(
            "%T.entries.%M()",
            className,
            toNonEmptyListOrThrowMember,
        )
        .build()

    val companionProperty = PropertySpec
        .builder(
            name = "nonEmptyEntries",
            type = nonEmptyListType,
        )
        .addModifiers(*visibility.modifiers.toTypedArray())
        .receiver(className.nestedClass("Companion"))
        .getter(
            FunSpec
                .getterBuilder()
                .addCode("return %N", nonEmptyEntriesPropertyName)
                .build()
        )
        .build()

    return listOf(entriesProperty, companionProperty)
}

fun FoldInfo.toFoldFunSpec(): FunSpec {
    val classTypeVars = this.typeVariables
    val returnType = classTypeVars.resultTypeVariable()
    return FunSpec
        .builder("fold")
        .apply {
            modifiers += visibility.modifiers
            modifiers += KModifier.INLINE

            typeVariables += returnType
            classTypeVars.forEach { typeVariables += it }

            receiver(
                if (classTypeVars.isEmpty()) className
                else className.parameterizedBy(*classTypeVars.toTypedArray())
            )
            returns(returnType)

            variants.forEach { variant ->
                val lambdaParams = when (val resolution = variant.resolution) {
                    is FoldInfo.Resolution.Object -> emptyList()
                    is FoldInfo.Resolution.Whole -> listOf(
                        ParameterSpec.builder("value", resolution.type).build()
                    )
                    is FoldInfo.Resolution.Destructured -> resolution.parameters.map { param ->
                        ParameterSpec.builder(param.name, param.type).build()
                    }
                }

                addParameter(
                    "if${variant.uppercasedIdentifier}",
                    LambdaTypeName.get(
                        parameters = lambdaParams.toTypedArray(),
                        returnType = returnType,
                    ),
                )
            }
        }
        .addCode(
            codeBlock {
                variants.joinToString(
                    prefix = "return foldRaw(\n",
                    postfix = "\n)",
                    separator = ",\n",
                ) { variant ->
                    val content = when (val resolution = variant.resolution) {
                        is FoldInfo.Resolution.Object ->
                            "if${variant.uppercasedIdentifier}()"
                        is FoldInfo.Resolution.Whole ->
                            "if${variant.uppercasedIdentifier}(variant)"
                        is FoldInfo.Resolution.Destructured -> {
                            val args = resolution.parameters.joinToString(", ") { "variant.${it.name}" }
                            "if${variant.uppercasedIdentifier}($args)"
                        }
                    }
                    "\tif${variant.uppercasedIdentifier} = { variant -> $content }"
                }
            }
        )
        .build()
}
