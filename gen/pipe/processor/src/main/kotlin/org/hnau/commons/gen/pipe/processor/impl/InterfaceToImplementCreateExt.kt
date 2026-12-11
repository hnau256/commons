package org.hnau.commons.gen.pipe.processor.impl

import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.google.devtools.ksp.symbol.KSValueParameter
import org.hnau.commons.gen.common.arguments
import org.hnau.commons.gen.common.fold
import org.hnau.commons.gen.common.generatedVisibility
import org.hnau.commons.gen.common.hasCompanionObject
import org.hnau.commons.gen.pipe.processor.data.Argument
import org.hnau.commons.gen.pipe.processor.ext.commonType
import org.hnau.commons.gen.pipe.processor.utils.annotationInfo

internal fun InterfaceToImplement.Companion.create(
    logger: KSPLogger,
    annotated: KSAnnotated,
): InterfaceToImplement? {

    val interfaceToImplement = (annotated as? KSClassDeclaration)
        ?.takeIf { it.classKind == ClassKind.INTERFACE }
        ?: run {
            logger.error(
                "@${annotationInfo.simpleName} annotation suitable only for interfaces, got $annotated",
                annotated,
            )
            return null
        }

    if (interfaceToImplement.typeParameters.isNotEmpty()) {
        logger.error(
            "@${annotationInfo.simpleName} does not support interfaces with type parameters",
            interfaceToImplement,
        )
        return null
    }

    val visibility = interfaceToImplement
        .generatedVisibility()
        .fold(
            ifLeft = { unsupportedVisibility ->
                logger.error(
                    "@${annotationInfo.simpleName} does not support " +
                        "${unsupportedVisibility.name.lowercase()} declarations: " +
                        "generated file cannot access them",
                    interfaceToImplement,
                )
                return null
            },
            ifRight = { it },
        )

    val pipeAnnotation = interfaceToImplement
        .annotations
        .firstOrNull { it.shortName.asString() == annotationInfo.simpleName }
        ?: run {
            logger.error(
                "Unable find @${annotationInfo.simpleName} annotation",
                interfaceToImplement,
            )
            return null
        }

    val arguments = pipeAnnotation.arguments(logger)

    val fromArguments = arguments
        .get<Boolean>(
            name = "fromArguments",
            onNoArgument = { false },
        )
        ?: return null

    val fromInputs = arguments
        .get<Boolean>(
            name = "fromInputs",
            onNoArgument = { false },
        )
        ?: return null

    if (fromArguments && !interfaceToImplement.hasCompanionObject) {
        logger.error(
            "@${annotationInfo.simpleName}(fromArguments = true) requires companion object " +
                "to generate impl extension",
            interfaceToImplement,
        )
        return null
    }

    return InterfaceToImplement(
        file = annotated.containingFile!!,
        declaration = interfaceToImplement,
        properties = interfaceToImplement
            .getAllProperties()
            .fold(
                initial = emptyList(),
            ) { acc, property ->
                acc + property.toProperty(
                    interfaceClassInfo = interfaceToImplement,
                    alreadyCollectedProperties = acc
                )
            },
        factoryMethods = interfaceToImplement
            .getAllFunctions()
            .filter(KSFunctionDeclaration::isFactoryMethod)
            .map { function ->
                function.toFactoryMethod(
                    interfaceClassInfo = interfaceToImplement,
                )
            }
            .toList(),
        hasCompanionObject = interfaceToImplement.hasCompanionObject,
        visibility = visibility,
        fromArguments = fromArguments,
        fromInputs = fromInputs,
    )
}

private val builtInFunctionsNames: Set<String> = setOf("equals", "toString", "hashCode")

private val KSFunctionDeclaration.isFactoryMethod: Boolean
    get() = simpleName.asString() !in builtInFunctionsNames

private fun KSPropertyDeclaration.toProperty(
    interfaceClassInfo: KSDeclaration,
    alreadyCollectedProperties: List<Argument>,
): Argument {
    val name = simpleName.asString()
    val type = type.resolve()
    val previousPropertyWithSameType = alreadyCollectedProperties.firstOrNull { commonType(it.type, type) != null }
    if (previousPropertyWithSameType != null) {
        error("Properties '${previousPropertyWithSameType.name}' and '$name' of interface ${interfaceClassInfo.qualifiedName?.asString()} has same type ${type.declaration.qualifiedName?.asString()}")
    }
    return Argument(
        name = name,
        type = type,
    )
}

private fun KSFunctionDeclaration.toFactoryMethod(
    interfaceClassInfo: KSDeclaration,
): InterfaceToImplement.FactoryMethod {

    val functionLogString = "function '${qualifiedName?.asString()}'"

    val returnType = returnType!!.resolve()

    val returnDeclaration = returnType.declaration

    if (returnDeclaration !is KSClassDeclaration) {
        error("Return type of $functionLogString must be class, got ${returnDeclaration.qualifiedName?.asString()} with annotations: $annotations")
    }

    val name = simpleName.asString()
    return InterfaceToImplement.FactoryMethod(
        name = name,
        result = returnType,
        parameters = parameters.fold(
            initial = emptyList(),
        ) { acc, parameter ->
            acc + parameter.toFactoryMethodArgument(
                declaration = interfaceClassInfo,
                factoryMethodName = name,
                previousArguments = acc
            )
        },
    )
}

private fun KSValueParameter.toFactoryMethodArgument(
    declaration: KSDeclaration,
    factoryMethodName: String,
    previousArguments: List<Argument>,
): Argument {
    val name = name!!.asString()
    val type = type.resolve()
    val previousArgumentWithSameType = previousArguments.firstOrNull { commonType(it.type, type) != null }
    if (previousArgumentWithSameType != null) {
        error("Arguments '${previousArgumentWithSameType.name}' and '$name' of factory method `$factoryMethodName` of interface ${declaration.qualifiedName?.asString()} has same type ${type.declaration.qualifiedName?.asString()}")
    }
    return Argument(
        name = name,
        type = type,
    )
}