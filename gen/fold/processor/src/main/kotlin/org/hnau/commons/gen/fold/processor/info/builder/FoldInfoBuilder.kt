package org.hnau.commons.gen.fold.processor.info.builder

import arrow.core.toNonEmptyListOrNull
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.validate
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSTypeReference
import com.google.devtools.ksp.symbol.Modifier
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.ksp.TypeParameterResolver
import com.squareup.kotlinpoet.ksp.toAnnotationSpec
import com.squareup.kotlinpoet.ksp.toClassName
import com.squareup.kotlinpoet.ksp.toTypeParameterResolver
import com.squareup.kotlinpoet.ksp.toTypeVariableName
import org.hnau.commons.gen.common.CreateResult
import org.hnau.commons.gen.common.containsErrorType
import org.hnau.commons.gen.common.effectiveVisibilityModifiers
import org.hnau.commons.gen.common.fold
import org.hnau.commons.gen.common.hasCompanionObject
import org.hnau.commons.gen.common.resolveOrNull
import org.hnau.commons.gen.common.generatedVisibility
import org.hnau.commons.gen.fold.processor.annotationInfo
import org.hnau.commons.gen.fold.processor.info.FoldInfo
import org.hnau.commons.gen.common.arguments
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.ifNull
import com.squareup.kotlinpoet.ksp.toTypeName as kspToTypeName

private val nonPublicModifiers: Set<Modifier> = setOf(
    Modifier.PRIVATE,
    Modifier.PROTECTED,
    Modifier.INTERNAL,
)

private val nonPublicModifiersForInternal: Set<Modifier> = nonPublicModifiers - Modifier.INTERNAL

fun FoldInfo.Companion.create(
    logger: KSPLogger,
    annotated: KSAnnotated,
): CreateResult<FoldInfo> {

    if (!annotated.validate()) {
        return CreateResult.Deferred
    }

    val classDeclaration = (annotated as? KSClassDeclaration).ifNull {
        logger.error("Is not class", annotated)
        return CreateResult.Error
    }

    val isEnum = classDeclaration.classKind == ClassKind.ENUM_CLASS
    val isSealed = classDeclaration.classKind in setOf(ClassKind.CLASS, ClassKind.INTERFACE)
            && classDeclaration.modifiers.contains(Modifier.SEALED)

    if (!isEnum && !isSealed) {
        logger.error("Must be enum class, sealed class, or sealed interface", classDeclaration)
        return CreateResult.Error
    }

    val visibility = classDeclaration
        .generatedVisibility()
        .fold(
            ifLeft = { unsupportedVisibility ->
                logger.error(
                    "@${annotationInfo.simpleName} does not support " +
                        "${unsupportedVisibility.name.lowercase()} declarations: " +
                        "generated file cannot access them",
                    classDeclaration,
                )
                return CreateResult.Error
            },
            ifRight = { it },
        )

    val nonPublicPropertyModifiers = visibility.fold(
        ifPublic = { nonPublicModifiers },
        ifInternal = { nonPublicModifiersForInternal },
    )

    val foldAnnotation = classDeclaration
        .annotations
        .firstOrNull { it.shortName.asString() == annotationInfo.simpleName }
        .ifNull {
            logger.error("Unable find @${annotationInfo.simpleName} annotation", classDeclaration)
            return CreateResult.Error
        }

    val hasCompanionObject = classDeclaration.hasCompanionObject

    val foldArguments = foldAnnotation.arguments(logger)

    val nonEmptyEntries = foldArguments
        .get<Boolean>(
            name = "nonEmptyEntries",
            onNoArgument = { false },
        )
        ?: return CreateResult.Error

    if (nonEmptyEntries && !isEnum) {
        logger.error(
            "@${annotationInfo.simpleName}(nonEmptyEntries = true) can be used only with enum classes",
            classDeclaration,
        )
        return CreateResult.Error
    }

    if (nonEmptyEntries && !hasCompanionObject) {
        logger.error(
            "@${annotationInfo.simpleName}(nonEmptyEntries = true) requires enum class to have a companion object",
            classDeclaration,
        )
        return CreateResult.Error
    }

    val ordinal = foldArguments
        .get<Boolean>(
            name = "ordinal",
            onNoArgument = { false },
        )
        ?: return CreateResult.Error

    val name = foldArguments
        .get<Boolean>(
            name = "name",
            onNoArgument = { false },
        )
        ?: return CreateResult.Error

    if (isEnum && (ordinal || name)) {
        val parameters = listOfNotNull(
            "ordinal".takeIf { ordinal },
            "name".takeIf { name },
        )
        logger.error(
            "@${annotationInfo.simpleName}(${parameters.joinToString { "$it = true" }}) " +
                "can be used only with sealed classes or interfaces: " +
                "enum entries already provide ordinal and name",
            classDeclaration,
        )
        return CreateResult.Error
    }

    val typeParamResolver: TypeParameterResolver =
        classDeclaration.typeParameters.toTypeParameterResolver()

    val typeVariables = classDeclaration.typeParameters
        .map { typeParameter ->
            val variable = typeParameter.toTypeVariableName(typeParamResolver)
            TypeVariableName(variable.name, variable.bounds)
        }

    fun KSTypeReference.toTypeName(): TypeName {
        val typeName = kspToTypeName(typeParamResolver)
        val annotationSpecs = annotations
            .mapNotNull { runCatching { it.toAnnotationSpec() }.getOrNull() }
            .toList()
        if (annotationSpecs.isEmpty()) return typeName
        return typeName.copy(false, annotationSpecs, emptyMap())
    }

    val variantList = isEnum.foldBoolean(
        ifTrue = {
            val enumClassName = classDeclaration.toClassName()
            classDeclaration.declarations
                .filterIsInstance<KSClassDeclaration>()
                .filter { it.classKind == ClassKind.ENUM_ENTRY }
                .map { entry ->
                    FoldInfo.Variant(
                        identifier = entry.simpleName.asString(),
                        resolution = FoldInfo.Resolution.Object,
                        className = enumClassName,
                    )
                }
                .toList()
        },
        ifFalse = {
            val subclasses = classDeclaration.getSealedSubclasses().toList()

            if (subclasses.any(KSClassDeclaration::hasUnresolvedTypes)) {
                return CreateResult.Deferred
            }

            val invalidSubclass = subclasses.firstOrNull { subclass ->
                val subclassVisibility = subclass.effectiveVisibilityModifiers
                (Modifier.PRIVATE in subclassVisibility) ||
                    (Modifier.PROTECTED in subclassVisibility) ||
                    visibility.fold(
                        ifPublic = { Modifier.INTERNAL in subclassVisibility },
                        ifInternal = { false },
                    )
            }

            if (invalidSubclass != null) {
                logger.error(
                    "Sealed subclass ${invalidSubclass.simpleName.asString()} is less visible " +
                        "than generated declarations: " +
                        visibility.fold(
                            ifPublic = { "public" },
                            ifInternal = { "internal" },
                        ),
                    invalidSubclass,
                )
                return CreateResult.Error
            }

            subclasses
                .map { subclass ->
                    val identifier = subclass.simpleName.asString()
                    val subclassClassName = subclass.toClassName()
                    val subclassTypeVariableNames = subclass
                        .typeParameters
                        .map { it.simpleName.asString() }
                        .toSet()
                    val resolution = when {
                        subclass.classKind == ClassKind.OBJECT ->
                            FoldInfo.Resolution.Object

                        subclass.modifiers.contains(Modifier.DATA) -> {

                            val publicProperties = subclass
                                .getAllProperties()
                                .filter { property ->
                                    property
                                        .modifiers
                                        .none { it in nonPublicPropertyModifiers }
                                }
                                .associateBy { it.simpleName.asString() }

                            FoldInfo.Resolution.Destructured(
                                parameters = subclass
                                    .primaryConstructor
                                    ?.parameters
                                    .orEmpty()
                                    .mapNotNull { param ->

                                        val name = param
                                            .name
                                            ?.asString()
                                            ?.takeIf { it in publicProperties }
                                            ?: return@mapNotNull null

                                        FoldInfo.Parameter(
                                            name = name,
                                            type = param.type.toTypeName(),
                                        )
                                    },
                            )
                        }

                        else -> FoldInfo.Resolution.Whole(
                            type = subclass.toClassName(),
                        )
                    }
                    FoldInfo.Variant(
                        identifier = identifier,
                        resolution = resolution,
                        className = subclassClassName,
                        typeVariables = typeVariables.filter { typeVariable ->
                            typeVariable.name in subclassTypeVariableNames
                        },
                    )
                }
                .toList()
        }
    )

    return variantList
        .toNonEmptyListOrNull()
        .ifNull {
            logger.error("No variants found", classDeclaration)
            return CreateResult.Error
        }
        .let { variants ->
            CreateResult.Success(
                FoldInfo(
                    classDeclaration = classDeclaration,
                    typeVariables = typeVariables,
                    variants = variants,
                    nonEmptyEntries = nonEmptyEntries,
                    ordinal = ordinal,
                    name = name,
                    visibility = visibility,
                )
            )
        }
}

private fun KSClassDeclaration.hasUnresolvedTypes(): Boolean =
    !validate() || primaryConstructor
        ?.parameters
        ?.any { parameter ->
            parameter
                .type
                .resolveOrNull()
                ?.containsErrorType() != false
        } == true

