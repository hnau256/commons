package org.hnau.commons.gen.sealup.processor.sealedinfo.builder

import arrow.core.Either
import com.google.devtools.ksp.getVisibility
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import org.hnau.commons.gen.common.CreateResult
import org.hnau.commons.gen.common.resolveOrNull
import org.hnau.commons.gen.sealup.processor.sealedinfo.SealedInfo
import org.hnau.commons.kotlin.ifNull

fun SealedInfo.Override.Companion.create(
    logger: KSPLogger,
    declaration: Either<KSPropertyDeclaration, KSFunctionDeclaration>,
): CreateResult<SealedInfo.Override> = declaration.fold(
    ifLeft = SealedInfo.Override.Companion::createPropertyOverride,
    ifRight = { function ->
        createFunctionOverride(
            logger = logger,
            function = function,
        )
    },
)

private fun SealedInfo.Override.Companion.createPropertyOverride(
    property: KSPropertyDeclaration,
): CreateResult<SealedInfo.Override> {
    val result = property
        .type
        .resolveOrNull()
        ?: return CreateResult.Deferred
    val receiver = property
        .extensionReceiver
        ?.let { reference ->
            reference
                .resolveOrNull()
                ?: return CreateResult.Deferred
        }
    return CreateResult.Success(
        SealedInfo.Override(
            name = property.simpleName.asString(),
            result = result,
            typeParameters = property.typeParameters,
            type = SealedInfo.Override.Type.Property(
                mutable = property.isMutable,
            ),
            visibility = property.getVisibility(),
            receiver = receiver,
            annotations = property
                .annotations
                .toList(),
        )
    )
}

private fun SealedInfo.Override.Companion.createFunctionOverride(
    logger: KSPLogger,
    function: KSFunctionDeclaration,
): CreateResult<SealedInfo.Override> {
    val result = function
        .returnType
        .ifNull {
            logger.error("Unable resolve function return type", function)
            return CreateResult.Error
        }
        .resolveOrNull()
        ?: return CreateResult.Deferred
    val receiver = function
        .extensionReceiver
        ?.let { reference ->
            reference
                .resolveOrNull()
                ?: return CreateResult.Deferred
        }
    val arguments = function
        .parameters
        .map { parameter ->
            val name = parameter
                .name
                .ifNull {
                    logger.error(
                        "Unable resolve function parameter name",
                        parameter
                    )
                    return CreateResult.Error
                }
                .asString()
            val type = parameter
                .type
                .resolveOrNull()
                ?: return CreateResult.Deferred
            SealedInfo.Override.Type.Function.Argument(
                name = name,
                type = type,
            )
        }
    return CreateResult.Success(
        SealedInfo.Override(
            name = function.simpleName.asString(),
            result = result,
            typeParameters = function.typeParameters,
            type = SealedInfo.Override.Type.Function(
                arguments = arguments,
            ),
            visibility = function.getVisibility(),
            receiver = receiver,
            annotations = function
                .annotations
                .toList(),
        )
    )
}
