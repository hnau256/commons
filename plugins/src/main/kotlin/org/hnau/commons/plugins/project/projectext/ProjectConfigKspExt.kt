package org.hnau.commons.plugins.project.projectext

import org.gradle.api.Project
import org.gradle.api.tasks.AbstractCopyTask
import org.hnau.commons.plugins.Versions
import org.hnau.commons.plugins.project.utils.Constants
import org.hnau.commons.plugins.project.utils.ProjectConfig
import org.hnau.commons.plugins.project.utils.ProjectType
import org.hnau.commons.plugins.project.utils.isCommons
import org.hnau.commons.plugins.utils.versions.LibraryId
import org.hnau.commons.plugins.utils.versions.Versioned
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSet
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

internal fun Project.configureKsp(
    projectType: ProjectType,
    config: ProjectConfig,
) {
    fun addProcessor(
        dependency: Versioned<LibraryId>,
    ) {
        addDependency(
            configurationName = when (projectType) {
                is ProjectType.Jvm -> "ksp"
                is ProjectType.Kmp -> "kspCommonMainMetadata"
            },
            dependency = dependency,
        )
    }

    if (!config.isCommons) {
        Versions.HnauCommons.gen.forEach { annotationWithProcessor ->
            addDependency(
                type = projectType,
                dependency = annotationWithProcessor.annotation,
            )
            addProcessor(annotationWithProcessor.processor)
        }
    }

    addProcessor(Versions.Arrow.opticsProcessor)

    when (projectType) {
        is ProjectType.Jvm -> Unit
        is ProjectType.Kmp -> {
            projectType.commonMainSourceSet.configure { sourceSet: KotlinSourceSet ->
                sourceSet.kotlin.srcDir("build/generated/ksp/metadata/commonMain/kotlin")
            }

            tasks.withType(KotlinCompilationTask::class.java).configureEach { task ->
                if (task.name == Constants.kspCommonMainKotlinMetadataTaskName) {
                    return@configureEach
                }
                task.dependsOn(Constants.kspCommonMainKotlinMetadataTaskName)
            }
            // KSP2 tasks (KspAATask) of other targets read commonMain sources,
            // including the generated metadata directory, but are not KotlinCompilationTask
            tasks
                .matching { task ->
                    task.name.startsWith("ksp") &&
                        task.name != Constants.kspCommonMainKotlinMetadataTaskName
                }
                .configureEach { task ->
                    task.dependsOn(Constants.kspCommonMainKotlinMetadataTaskName)
                }
            tasks.withType(AbstractCopyTask::class.java).configureEach { task ->
                task.dependsOn(Constants.kspCommonMainKotlinMetadataTaskName)
            }
        }
    }
}