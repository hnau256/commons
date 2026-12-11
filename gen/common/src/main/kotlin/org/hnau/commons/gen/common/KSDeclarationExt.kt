package org.hnau.commons.gen.common

import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSName
import org.hnau.commons.kotlin.ifNull

val KSDeclaration.log: String
    get() = qualifiedName?.asString() ?: "<unknown>"

val KSDeclaration.qualifiedNameOrThrow: KSName
    get() = qualifiedName ?: error("Unable resolve qualified name of $log")

val KSDeclaration.shortName: String
    get() = qualifiedNameOrThrow
        .asString()
        .removePrefix(packageName.asString())
        .drop(1)

fun KSDeclaration.getQualifiedName(
    logger: KSPLogger,
): KSName? = qualifiedName.ifNull {
    logger.error("Unable get qualified name", this)
    null
}

fun KSDeclaration.nameWithoutPackage(
    logger: KSPLogger,
): String? {
    val fullName = getQualifiedName(logger)?.asString() ?: return null
    val packageName = packageName.asString()
    return fullName.removePrefix("$packageName.")
}

fun KSDeclaration.stickedName(
    logger: KSPLogger,
): String? = nameWithoutPackage(logger)
    .ifNull { return null }
    .replace(".", "")
