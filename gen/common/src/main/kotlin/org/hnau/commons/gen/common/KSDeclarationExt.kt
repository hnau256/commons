package org.hnau.commons.gen.common

import arrow.core.Either
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSName
import com.google.devtools.ksp.symbol.Modifier
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable
import org.hnau.commons.kotlin.ifNull

private val unsupportedVisibilityModifiers: Set<Modifier> = setOf(
    Modifier.PRIVATE,
    Modifier.PROTECTED,
)

private val visibilityModifiers: Set<Modifier> =
    unsupportedVisibilityModifiers + Modifier.INTERNAL

val KSDeclaration.log: String
    get() = qualifiedName?.asString() ?: "<unknown>"

val KSDeclaration.qualifiedNameOrThrow: KSName
    get() = qualifiedName ?: error("Unable resolve qualified name of $log")

val KSDeclaration.shortName: String
    get() = qualifiedNameOrThrow
        .asString()
        .removePrefix(packageName.asString())
        .drop(1)

val KSDeclaration.effectiveVisibilityModifiers: Set<Modifier>
    get() = generateSequence(this, KSDeclaration::parentDeclaration)
        .flatMap { it.modifiers.asSequence() }
        .filter { it in visibilityModifiers }
        .toSet()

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

fun KSDeclaration.generatedVisibility(): Either<Modifier, Visibility> =
    effectiveVisibilityModifiers.let { modifiers ->
        modifiers
            .firstOrNull { it in unsupportedVisibilityModifiers }
            .foldNullable(
                ifNull = {
                    Either.Right(
                        modifiers
                            .contains(Modifier.INTERNAL)
                            .foldBoolean(
                                ifTrue = { Visibility.Internal },
                                ifFalse = { Visibility.Public },
                            )
                    )
                },
                ifNotNull = { modifier -> Either.Left(modifier) },
            )
    }
