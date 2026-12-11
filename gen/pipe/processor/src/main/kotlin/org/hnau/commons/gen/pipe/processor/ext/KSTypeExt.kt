package org.hnau.commons.gen.pipe.processor.ext

import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.Nullability
import org.hnau.commons.gen.common.Visibility
import org.hnau.commons.gen.common.generatedVisibility

internal fun commonType(
    a: KSType,
    b: KSType,
): KSType? = when {
    a.makeNullable() != b.makeNullable() -> null
    a.nullability != Nullability.NULLABLE -> a
    b.nullability != Nullability.NULLABLE -> b
    else -> a
}

internal fun KSType.isPubliclyVisible(): Boolean =
    declaration
        .generatedVisibility()
        .fold(
            ifLeft = { false },
            ifRight = { visibility -> visibility == Visibility.Public },
        ) &&
        arguments.all { argument ->
            argument
                .type
                ?.resolve()
                ?.isPubliclyVisible()
                ?: true
        }

