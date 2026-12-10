@file:OptIn(ExperimentalAbiValidation::class)

package uk.gov.pipelines

import kotlinx.validation.KotlinApiBuildTask
import kotlinx.validation.KotlinApiCompareTask
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

val gds = extensions.findOrCreateGdsExtension()

// Kotlin/JVM libraries use the Kotlin Gradle plugin's built-in ABI validation
plugins.withId("org.jetbrains.kotlin.jvm") {
    extensions.configure<KotlinJvmProjectExtension>("kotlin") {
        abiValidation()
    }
}

// Kotlin's ABI validation doesn't yet support Android library projects
// (https://youtrack.jetbrains.com/issue/KT-78025).
//
// And since Android Gradle Plugin 9.0 the Kotlin Binary Compatibility
// Validator plugin (BCV) doesn't register tasks
// (https://github.com/Kotlin/binary-compatibility-validator/issues/312).
//
// So for the time being, we need to configure BCV tasks manually:
plugins.withId("com.android.library") {
    val apiFileName = "${project.name}.api"

    val abiBuild =
        tasks.register<KotlinApiBuildTask>("buildKotlinAbi") {
            description = "Generates the release ABI dump of the Android library."
            inputClassesDirs.from(tasks.named("compileReleaseKotlin").map { it.outputs.files })
            outputApiFile.set(layout.buildDirectory.file("abiValidation/$apiFileName"))
        }

    tasks.register<KotlinApiCompareTask>("checkKotlinAbi") {
        group = "verification"
        description = "Checks the release ABI of the Android library against api/$apiFileName."
        projectApiFile.set(layout.projectDirectory.file("api/$apiFileName"))
        generatedApiFile.set(abiBuild.flatMap { it.outputApiFile })
        mustRunAfter("updateKotlinAbi")
    }

    tasks.named("check") {
        dependsOn(
            Callable {
                if (gds.abiValidation) listOf("checkKotlinAbi") else emptyList<String>()
            },
        )
    }

    tasks.register<Copy>("updateKotlinAbi") {
        group = "other"
        description = "Writes the release ABI of the Android library to api/$apiFileName."
        from(abiBuild.flatMap { it.outputApiFile })
        into(layout.projectDirectory.dir("api"))
    }
}

listOf("checkKotlinAbi", "updateKotlinAbi").forEach { taskName ->
    tasks.named(taskName) {
        doFirst {
            if (!gds.abiValidation) {
                logger.lifecycle(
                    "Kotlin ABI validation is off for '$path'. Enable it with `gds { abiValidation = true }`.",
                )
                throw StopExecutionException()
            }
        }
    }
}
