package org.hnau.commons.gen.pipe.processor

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import org.hnau.commons.gen.common.processDeferrableSymbols
import org.hnau.commons.gen.pipe.processor.impl.InterfaceToImplement
import org.hnau.commons.gen.pipe.processor.impl.create
import org.hnau.commons.gen.pipe.processor.impl.implement
import org.hnau.commons.gen.pipe.processor.utils.annotationInfo

class PipeSymbolProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
) : SymbolProcessor {

    override fun process(
        resolver: Resolver,
    ): List<KSAnnotated> {
        val result = processDeferrableSymbols(
            resolver = resolver,
            annotationName = annotationInfo.nameWithPackage,
            create = { annotated ->
                InterfaceToImplement.create(
                    logger = logger,
                    annotated = annotated,
                )
            },
        )
        val deferredDeclarations = result.deferred
            .filterIsInstance<KSClassDeclaration>()
            .toSet()
        val unresolved = result.values.implement(
            codeGenerator = codeGenerator,
            resolver = resolver,
            logger = logger,
            deferredDeclarations = deferredDeclarations,
        )
        return result.deferred + unresolved.map { it.declaration }
    }
}
