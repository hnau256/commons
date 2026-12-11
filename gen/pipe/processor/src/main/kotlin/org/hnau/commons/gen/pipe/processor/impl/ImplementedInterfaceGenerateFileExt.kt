package org.hnau.commons.gen.pipe.processor.impl

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSName
import com.google.devtools.ksp.symbol.KSTypeParameter
import arrow.core.NonEmptyList
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.ksp.TypeParameterResolver
import com.squareup.kotlinpoet.ksp.toClassName
import com.squareup.kotlinpoet.ksp.toTypeName
import com.squareup.kotlinpoet.ksp.toTypeVariableName
import com.squareup.kotlinpoet.ksp.writeTo
import org.hnau.commons.gen.common.modifiers
import org.hnau.commons.gen.common.packageName
import org.hnau.commons.gen.pipe.processor.data.Argument
import org.hnau.commons.gen.pipe.processor.ext.isPubliclyVisible
import org.hnau.commons.gen.pipe.processor.utils.annotationInfo
import org.hnau.commons.kotlin.foldBoolean
import org.hnau.commons.kotlin.foldNullable

private fun KSName.toClassName(): ClassName = ClassName(
    packageName = packageName,
    simpleNames = getShortName().split("."),
)

fun TypeParameterResolver(
    parametersMap: Map<String, TypeVariableName>,
): TypeParameterResolver = object : TypeParameterResolver {
    override val parametersMap: Map<String, TypeVariableName> = parametersMap
    override fun get(index: String): TypeVariableName = parametersMap.getValue(index)
}

private fun KSTypeParameter.toTypeVariableNameLocal(): TypeVariableName {
    return toTypeVariableName(
        typeParamResolver = TypeParameterResolver(
            parametersMap = typeParameters.associate { typeParameter ->
                typeParameter.name.getQualifier() to typeParameter.toTypeVariableNameLocal()

            }
        )
    )
}

private fun ImplementedInterface.toInputsTypeSpec(
    inputsArguments: NonEmptyList<Argument>?,
    inputsClassName: ClassName,
    typeParameterResolver: TypeParameterResolver,
): TypeSpec = inputsArguments.foldNullable(
    ifNull = {
        TypeSpec
            .classBuilder(inputsClassName)
            .build()
    },
    ifNotNull = { arguments ->
        TypeSpec
            .classBuilder(inputsClassName)
            .addModifiers(KModifier.DATA)
            .primaryConstructor(
                FunSpec
                    .constructorBuilder()
                    .addParameters(
                        arguments.map { argument ->
                            ParameterSpec(
                                name = argument.name,
                                type = argument.type.toTypeName(typeParameterResolver),
                            )
                        },
                    )
                    .build()
            )
            .addProperties(
                arguments.map { argument ->
                    PropertySpec
                        .builder(
                            name = argument.name,
                            type = argument.type.toTypeName(typeParameterResolver),
                        )
                        .initializer(argument.name)
                        .build()
                },
            )
            .build()
    },
)

private fun ImplementedInterface.toInputsDependenciesFunSpec(
    inputsArguments: NonEmptyList<Argument>?,
    inputsClassName: ClassName,
    interfaceClass: ClassName,
): FunSpec = FunSpec
    .builder("to" + interfaceClass.simpleNames.joinToString(""))
    .addModifiers(*interfaceToImplement.visibility.modifiers.toTypedArray())
    .receiver(inputsClassName)
    .returns(interfaceClass)
    .addCode(
        inputsArguments.foldNullable(
            ifNull = {
                CodeBlock.of(
                    "return %T()",
                    impl.toClassName(),
                )
            },
            ifNotNull = { arguments ->
                CodeBlock
                    .builder()
                    .add("return %T(\n", impl.toClassName())
                    .apply {
                        arguments.forEach { argument ->
                            add("%N = %N,\n", argument.name, argument.name)
                        }
                    }
                    .add(")")
                    .build()
            },
        )
    )
    .build()

internal fun ImplementedInterface.generateFile(
    codeGenerator: CodeGenerator,
    logger: KSPLogger,
) {

    if (interfaceToImplement.fromInputs) {
        val nonPublicArgument = arguments?.firstOrNull { argument ->
            !argument.type.isPubliclyVisible()
        }
        if (nonPublicArgument != null) {
            logger.error(
                "@${annotationInfo.simpleName}(fromInputs = true) requires public dependency types: " +
                    "'${nonPublicArgument.name}' is not public",
                interfaceToImplement.declaration,
            )
            return
        }
    }

    val interfaceClass = interfaceToImplement.declaration.toClassName()
    val packageName = interfaceClass.packageName
    val implClass = impl.toClassName()
    val inputsClassName = ClassName(
        packageName = packageName,
        simpleNames = listOf(interfaceClass.simpleNames.joinToString("") + "Inputs"),
    )
    val a = buildList {
        add(interfaceToImplement.declaration)
        addAll(
            factoryMethods.map { it.result.declaration }
        )
    }
    val implTypeParametersResolver =
        TypeParameterResolver(a.flatMap { it.typeParameters }.associate { typeParameter ->
            typeParameter.name.asString() to typeParameter.toTypeVariableName()
        }
        )
    val implTypeBuilder = arguments.foldNullable(
        ifNull = {
            TypeSpec
                .classBuilder(implClass)
        },
        ifNotNull = { arguments ->
            TypeSpec
                .classBuilder(implClass)
                .addModifiers(KModifier.DATA)
                .primaryConstructor(
                    FunSpec
                        .constructorBuilder()
                        .addParameters(
                            arguments.map { argument ->
                                try {
                                    ParameterSpec(
                                        name = argument.name,
                                        type = argument.type.toTypeName(implTypeParametersResolver),
                                    )
                                } catch (th: Throwable) {
                                    throw IllegalStateException(
                                        "Argument: ${argument}. Resolver: ${implTypeParametersResolver.parametersMap}. Class: $implClass",
                                        th
                                    )
                                }
                            }
                        )
                        .build()
                )
                .addProperties(
                    overrideArguments.map { argument ->
                        PropertySpec
                            .builder(
                                name = argument.name,
                                type = argument.type.toTypeName(implTypeParametersResolver),
                            )
                            .initializer(argument.name)
                            .addModifiers(KModifier.OVERRIDE)
                            .build()
                    }
                )
                .addProperties(
                    privateArguments.map { argument ->
                        PropertySpec
                            .builder(
                                name = argument.name,
                                type = argument.type.toTypeName(implTypeParametersResolver),
                            )
                            .initializer(argument.name)
                            .addModifiers(KModifier.PRIVATE)
                            .build()
                    }
                )
        },
    )
    FileSpec
        .builder(
            packageName = packageName,
            fileName = implClass.simpleName,
        )
        .addType(
            implTypeBuilder
                .apply {
                    modifiers += interfaceToImplement.visibility.modifiers
                }
                .addSuperinterface(interfaceClass)
                .addFunctions(
                    factoryMethods.map { method ->
                        FunSpec
                            .builder(method.name)
                            .addModifiers(KModifier.OVERRIDE)
                            .addParameters(
                                method.arguments.map { argument ->
                                    ParameterSpec(
                                        name = argument.name,
                                        type = argument.type.toTypeName(),
                                    )
                                }
                            )
                            .returns(method.result.toTypeName())
                            .addCode(
                                method.dependentConstructorArguments.foldNullable(
                                    ifNull = {
                                        CodeBlock.of(
                                            "return %T()",
                                            method.resultImpl.toClassName(),
                                        )
                                    },
                                    ifNotNull = { dependentConstructorArguments ->
                                        CodeBlock
                                            .builder()
                                            .add("return %T(\n", method.resultImpl.toClassName())
                                            .apply {
                                                dependentConstructorArguments.forEach { (key, value) ->
                                                    add("%N = %N,\n", key, value)
                                                }
                                            }
                                            .add(")")
                                            .build()
                                    },
                                )
                            )
                            .build()
                    }
                )
                .build()
        )
        .apply {
            if (interfaceToImplement.fromInputs) {
                addType(
                    toInputsTypeSpec(
                        inputsArguments = arguments,
                        inputsClassName = inputsClassName,
                        typeParameterResolver = implTypeParametersResolver,
                    ),
                )
                addFunction(
                    toInputsDependenciesFunSpec(
                        inputsArguments = arguments,
                        inputsClassName = inputsClassName,
                        interfaceClass = interfaceClass,
                    ),
                )
            }
            if (interfaceToImplement.fromArguments) {
                arguments.foldNullable(
                    ifNull = {
                        addProperty(
                            PropertySpec
                                .builder("impl", interfaceClass)
                                .addModifiers(*interfaceToImplement.visibility.modifiers.toTypedArray())
                                .receiver(interfaceClass.nestedClass("Companion"))
                                .getter(
                                    FunSpec
                                        .getterBuilder()
                                        .addCode("return %T()", implClass)
                                        .build()
                                )
                                .build()
                        )
                    },
                    ifNotNull = { arguments ->
                        addFunction(
                            FunSpec
                                .builder("impl")
                                .addModifiers(*interfaceToImplement.visibility.modifiers.toTypedArray())
                                .receiver(interfaceClass.nestedClass("Companion"))
                                .addParameters(
                                    arguments.map { argument ->
                                        ParameterSpec(
                                            name = argument.name,
                                            type = argument.type.toTypeName(implTypeParametersResolver),
                                        )
                                    }
                                )
                                .returns(interfaceClass)
                                .addCode(
                                    CodeBlock
                                        .builder()
                                        .add("return %T(\n", impl.toClassName())
                                        .apply {
                                            arguments.forEach { (key) ->
                                                add("%N = %N,\n", key, key)
                                            }
                                        }
                                        .add(")")
                                        .build()
                                )
                                .build()
                        )
                    },
                )
            }
        }
        .build()
        .writeTo(
            codeGenerator = codeGenerator,
            aggregating = true,
            originatingKSFiles = listOf(interfaceToImplement.file),
        )
}