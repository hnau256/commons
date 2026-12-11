package org.hnau.commons.gen.loggable.processor.loggableinfo

import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSClassDeclaration
import org.hnau.commons.gen.common.fold
import org.hnau.commons.gen.common.generatedVisibility
import org.hnau.commons.gen.loggable.processor.annotationInfo
import org.hnau.commons.kotlin.castOrNull
import org.hnau.commons.kotlin.ifNull

internal fun LoggableInfo.Companion.create(
    logger: KSPLogger,
    classDeclaration: KSClassDeclaration,
): LoggableInfo? {

    classDeclaration
        .generatedVisibility()
        .fold(
            ifLeft = { unsupportedVisibility ->
                logger.error(
                    "@${annotationInfo.simpleName} does not support " +
                        "${unsupportedVisibility.name.lowercase()} declarations: " +
                        "generated file cannot access them",
                    classDeclaration,
                )
                return null
            },
            ifRight = { },
        )

    val classPackage = classDeclaration
        .packageName
        .asString()

    val classSimpleNames = classDeclaration.qualifiedName!!
        .asString()
        .removePrefix("$classPackage.")
        .split(".")

    return LoggableInfo(

        loggableClassDeclaration = classDeclaration,

        classPackage = classPackage,

        classSimpleNames = classSimpleNames,

        tag = classDeclaration
            .annotations
            .first { it.shortName.asString() == annotationInfo.simpleName }
            .arguments
            .find { it.name?.asString() == "tag" }
            ?.value.castOrNull<String>()
            ?.takeIf(String::isNotEmpty)
            .ifNull { classSimpleNames.joinToString("") },

        hasCompanion = classDeclaration
            .declarations
            .filterIsInstance<KSClassDeclaration>()
            .any(KSClassDeclaration::isCompanionObject),
    )
}