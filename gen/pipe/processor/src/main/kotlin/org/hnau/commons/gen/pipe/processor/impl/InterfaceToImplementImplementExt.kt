package org.hnau.commons.gen.pipe.processor.impl

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.Nullability
import org.hnau.commons.gen.pipe.processor.data.Argument
import org.hnau.commons.gen.common.log
import org.hnau.commons.gen.common.qualifiedNameOrThrow

internal fun Iterable<InterfaceToImplement>.implement(
    resolver: Resolver,
    logger: KSPLogger,
    codeGenerator: CodeGenerator,
    deferredDeclarations: Set<KSClassDeclaration>,
): Set<InterfaceToImplement> {
    val implemented = HashMap<KSClassDeclaration, ImplementedInterface>()
    var toImplement: Set<InterfaceToImplement> = toSet()
    val toImplementLog = toImplement.joinToString { it.declaration.qualifiedNameOrThrow.log }
    logger.info("Need implement: $toImplementLog")

    do {
        val implementedOnThisStep = toImplement
            .mapNotNull { interfaceToImplement ->
                val implementedInterface = interfaceToImplement
                    .tryImplement(
                        alreadyImplemented = implemented,
                        toImplement = toImplement,
                        deferredDeclarations = deferredDeclarations,
                        resolver = resolver,
                        logger = logger,
                    )
                    ?: return@mapNotNull null
                implementedInterface.generateFile(
                    codeGenerator = codeGenerator,
                    logger = logger,
                )
                implemented[interfaceToImplement.declaration] = implementedInterface
                interfaceToImplement
            }
            .toSet()
        toImplement = toImplement - implementedOnThisStep
        if (toImplement.isEmpty()) {
            return emptySet()
        }

        if (implementedOnThisStep.isEmpty()) {
            val remainingInterfaces = toImplement.joinToString(
                separator = ", ",
                prefix = "[",
                postfix = "]",
                transform = { it.declaration.qualifiedNameOrThrow.log },
            )
            logger.warn("Unable to implement pipe interfaces in this round, deferring: $remainingInterfaces")
            return toImplement
        }
    } while (true)
}

private fun InterfaceToImplement.tryImplement(
    resolver: Resolver,
    logger: KSPLogger,
    toImplement: Set<InterfaceToImplement>,
    deferredDeclarations: Set<KSClassDeclaration>,
    alreadyImplemented: Map<KSClassDeclaration, ImplementedInterface>,
): ImplementedInterface? {


    val dependents: Map<InterfaceToImplement.FactoryMethod, Dependent> =
        factoryMethods.associateWith { dependent ->
            val dependentType = dependent.result
            val dependentDeclaration = dependentType.declaration as KSClassDeclaration
            alreadyImplemented[dependentDeclaration] ?: run {
                val willBeImplementedInFuture =
                    toImplement.any { it.declaration == dependentDeclaration } ||
                        dependentDeclaration in deferredDeclarations
                if (willBeImplementedInFuture) {
                    null
                } else {
                    ForeignDependentImplementation.create(
                        interfaceDeclaration = dependentDeclaration,
                        resolver = resolver,
                        logger = logger,
                    )
                }
            } ?: return null
        }

    logger.info("Implementing interface ${declaration.qualifiedNameOrThrow.log}")

    val overrideConstructorProperties = properties
    val privateConstructorProperties = mutableListOf<Argument>()
    val factoryMethodsParameterNames = factoryMethods
        .flatMap { it.parameters }
        .map(Argument::name)
        .toSet()

    val factoryMethods = dependents.map { (factoryMethod, dependentImplementation) ->
        factoryMethod.implement(
            interfaceClassInfo = declaration,
            dependentImplementation = dependentImplementation,
            overrideConstructorProperties = overrideConstructorProperties,
            privateConstructorProperties = privateConstructorProperties,
            reservedArgumentNames = factoryMethodsParameterNames,
        )
    }

    return ImplementedInterface(
        interfaceToImplement = this,
        overrideArguments = overrideConstructorProperties,
        privateArguments = privateConstructorProperties,
        factoryMethods = factoryMethods,
    )
}

private fun InterfaceToImplement.FactoryMethod.implement(
    interfaceClassInfo: KSClassDeclaration,
    dependentImplementation: Dependent,
    overrideConstructorProperties: List<Argument>,
    privateConstructorProperties: MutableList<Argument>,
    reservedArgumentNames: Set<String>,
): ImplementedInterface.FactoryMethod {
    val factoryMethodsParameters = parameters.toMutableList()
    val result = ImplementedInterface.FactoryMethod(
        name = name,
        result = result,
        resultImpl = dependentImplementation.impl,
        arguments = parameters,
        dependentConstructorArguments = dependentImplementation
            .arguments
            ?.map { dependentConstructorArgument ->
                val key = dependentConstructorArgument.name
                val factoryMethodParameter = factoryMethodsParameters
                    .firstOrNull { it.canProvide(dependentConstructorArgument) }
                if (factoryMethodParameter != null) {
                    factoryMethodsParameters.remove(factoryMethodParameter)
                    return@map key to factoryMethodParameter.name
                }
                val availableConstructorProperty =
                    (overrideConstructorProperties + privateConstructorProperties)
                        .firstOrNull { it.canProvide(dependentConstructorArgument) }
                if (availableConstructorProperty != null) {
                    return@map key to availableConstructorProperty.name
                }
                val usedNames = reservedArgumentNames +
                    overrideConstructorProperties.map(Argument::name) +
                    privateConstructorProperties.map(Argument::name)
                val argumentName = dependentImplementation.createArgumentName(
                    preferredName = key,
                    usedNames = usedNames,
                )
                privateConstructorProperties.add(
                    Argument(
                        name = argumentName,
                        type = dependentConstructorArgument.type,
                    )
                )
                key to argumentName
            },
    )
    if (factoryMethodsParameters.isNotEmpty()) {
        val unusedParameters = factoryMethodsParameters.joinToString(
            prefix = "[",
            postfix = "]",
            separator = ", ",
            transform = { propertyInfo -> propertyInfo.name },
        )
        error("Factory method `$name` of interface `${interfaceClassInfo.log}` has unused parameters: $unusedParameters")
    }
    return result
}

private fun Argument.canProvide(
    required: Argument,
): Boolean = when {
    type == required.type -> true
    required.type.nullability == Nullability.NULLABLE -> type == required.type.makeNotNullable()
    else -> false
}

private val Dependent.implNamePrefix: String
    get() = impl
        .getShortName()
        .removeSuffix("Impl")
        .removeSuffix("Dependencies")
        .replaceFirstChar(Char::lowercaseChar)

private fun Dependent.createArgumentName(
    preferredName: String,
    usedNames: Set<String>,
): String {
    val baseName = if (preferredName in usedNames) {
        implNamePrefix + preferredName.replaceFirstChar(Char::uppercaseChar)
    } else {
        preferredName
    }
    var candidateName = baseName
    var index = 2
    while (candidateName in usedNames) {
        candidateName = baseName + index
        index++
    }
    return candidateName
}