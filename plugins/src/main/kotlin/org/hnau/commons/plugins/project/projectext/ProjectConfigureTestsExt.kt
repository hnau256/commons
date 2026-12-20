package org.hnau.commons.plugins.project.projectext

import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test

internal fun Project.configureTestEngine() {
    tasks.withType(Test::class.java).configureEach { testTask ->
        testTask.useJUnitPlatform()
    }
}
