package org.hnau.commons.plugins.project.projectext

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.hnau.commons.plugins.Versions
import org.hnau.commons.plugins.project.utils.Constants
import org.hnau.commons.plugins.project.utils.ProjectConfig
import org.hnau.commons.plugins.project.utils.ProjectType
import org.hnau.commons.plugins.project.utils.androidNamespace
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

internal fun Project.configureJvm(
    config: ProjectConfig,
    isAndroidApp: Boolean,
): ProjectType {

    val projectType = ProjectType.Jvm(
        isPlugins = false,
    )

    when (isAndroidApp) {
        false -> {
            applyPlugin(Versions.Plugins.kotlinJvm.withoutAlias.withoutVersion)
            configureTestEngine()

            project
                .extensions
                .getByType(JavaPluginExtension::class.java)
                .targetCompatibility = JavaVersion.toVersion(Versions.jvmTargetInt)

            tasks.withType(JavaCompile::class.java).configureEach { task ->
                task.options.release.set(Versions.jvmTargetInt)
            }
        }

        true -> {
            applyPlugin(Versions.Plugins.googleServices.withoutAlias.withoutVersion)
            applyPlugin(Versions.Plugins.androidApplication.withoutAlias.withoutVersion)

            val builtInKotlinEnabled = project
                .findProperty("android.builtInKotlin")
                ?.toString()
                ?.toBoolean()
                ?: true
            if (!builtInKotlinEnabled) {
                applyPlugin(Versions.Plugins.kotlinAndroid.withoutAlias.withoutVersion)
            }

            applyKotlinComposePlugin()

            val applicationExtension = project
                .extensions
                .getByType(ApplicationExtension::class.java)
            applicationExtension.apply {
                namespace = config.androidNamespace
                compileSdk(Versions.AndroidSdk::configureCompileSdk)
                defaultConfig {
                    minSdk = Versions.AndroidSdk.minSdk
                }
                compileOptions {
                    val javaVersion = JavaVersion.toVersion(Versions.jvmTargetInt)
                    sourceCompatibility = javaVersion
                    targetCompatibility = javaVersion
                }
            }
            configureAndroidVersion(
                applicationExtension = applicationExtension,
            )

            addAndroidDependencies(
                projectType = projectType,
                addCompose = true,
            )

            addComposeDependencies(
                dependencies = Versions.jetpackCompose,
                projectType = projectType,
            )
        }
    }

    tasks.withType(KotlinCompile::class.java).configureEach { task ->
        task.compilerOptions {
            jvmTarget.set(Versions.jvmTarget)
            freeCompilerArgs.addAll(Constants.kotlinFreeCompilerArgs)
        }
    }

    return projectType
}
