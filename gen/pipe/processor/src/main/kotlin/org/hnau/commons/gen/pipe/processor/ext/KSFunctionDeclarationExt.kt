package org.hnau.commons.gen.pipe.processor.ext

import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import org.hnau.commons.gen.common.containsErrorType
import org.hnau.commons.gen.common.log
import org.hnau.commons.gen.common.resolveOrNull
import org.hnau.commons.gen.pipe.processor.data.Argument

internal val KSFunctionDeclaration.argumants: List<Argument>?
    get() = parameters.mapIndexed { i, parameter ->
        val name = parameter
            .name
            ?: error("In function $log parameter #${i + 1} has no name")
        val type = parameter
            .type
            .resolveOrNull()
            ?: return null
        if (type.containsErrorType()) {
            return null
        }
        Argument(
            name = name.asString(),
            type = type,
        )
    }