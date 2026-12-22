package org.hnau.commons.gen.common

import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSTypeReference
import org.hnau.commons.kotlin.ifNull

fun KSTypeReference.resolveOrNull(): KSType? = resolve()
    .takeUnless(KSType::isError)

fun KSType.containsErrorType(): Boolean =
    isError || arguments.any { argument ->
        argument
            .type
            ?.resolve()
            ?.containsErrorType() == true
    }

fun KSTypeReference.resolve(
    logger: KSPLogger,
): KSType? = resolveOrNull()
    .ifNull {
        logger.error("Unable resolve type reference", this)
        null
    }