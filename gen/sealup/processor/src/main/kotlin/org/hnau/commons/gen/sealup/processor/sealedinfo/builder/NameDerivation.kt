package org.hnau.commons.gen.sealup.processor.sealedinfo.builder

import com.google.devtools.ksp.symbol.KSDeclaration
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.ifNull

internal fun KSDeclaration.relativeNamePath(): String {
    val name = qualifiedName
        ?.asString()
        .ifNull { simpleName.asString() }
    return name
        .removePrefix(packageName.asString())
        .removePrefix(".")
}

internal fun deriveSealedInterfaceName(
    declaration: KSDeclaration,
): String {
    val relativeNamePath = declaration.relativeNamePath()
    val name = relativeNamePath.replace(".", "")
    val suffix = (name == relativeNamePath).foldBoolean(
        ifTrue = { "Sealed" },
        ifFalse = { "" },
    )
    return name.plus(suffix)
}

internal fun String.decapitalize(): String {
    val leadingUppercaseCount = takeWhile(Char::isUpperCase).length
    if (leadingUppercaseCount == 0) {
        return this
    }
    val lowercasedLength = when (leadingUppercaseCount) {
        length -> length
        1 -> 1
        else -> leadingUppercaseCount - 1
    }
    return substring(0, lowercasedLength)
        .lowercase()
        .plus(substring(lowercasedLength))
}

internal fun KSDeclaration.relativeNameIdentifier(): String = relativeNamePath()
    .replace(".", "")
    .decapitalize()

