package org.hnau.commons.gen.common

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.squareup.kotlinpoet.FileSpec

fun FileSpec.writeTo(
    codeGenerator: CodeGenerator,
    dependencies: Dependencies,
) {
    codeGenerator
        .createNewFile(
            dependencies = dependencies,
            packageName = packageName,
            fileName = name,
        )
        .use { out ->
            out
                .writer()
                .use { writer -> writeTo(writer) }
        }
}
