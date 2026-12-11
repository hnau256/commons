package org.hnau.commons.gen.pipe.processor.impl

import com.google.devtools.ksp.symbol.KSName
import com.google.devtools.ksp.symbol.KSType
import arrow.core.NonEmptyList
import arrow.core.toNonEmptyListOrNull
import org.hnau.commons.gen.pipe.processor.data.Argument
import org.hnau.commons.gen.pipe.processor.ext.implementationName

internal data class ImplementedInterface(
    val interfaceToImplement: InterfaceToImplement,
    val overrideArguments: List<Argument>,
    val privateArguments: List<Argument>,
    val factoryMethods: List<FactoryMethod>,
) : Dependent {

    override val arguments: NonEmptyList<Argument>?
        get() = (overrideArguments + privateArguments).toNonEmptyListOrNull()

    override val impl: KSName =
        interfaceToImplement.declaration.implementationName

    data class FactoryMethod(
        val name: String,
        val result: KSType,
        val resultImpl: KSName,
        val arguments: List<Argument>,
        val dependentConstructorArguments: NonEmptyList<Pair<String, String>>?,
    )
}