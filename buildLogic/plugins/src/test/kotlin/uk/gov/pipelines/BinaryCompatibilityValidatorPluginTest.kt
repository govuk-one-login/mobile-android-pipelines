package uk.gov.pipelines

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class BinaryCompatibilityValidatorPluginTest {
    @TempDir
    lateinit var projectDir: File

    private val pluginIds = mutableListOf<String>()
    private val buildScriptLines = mutableListOf<String>()

    @Test
    fun `given Kotlin project, it creates the update Kotlin ABI task`() {
        givenKotlinProject()
        givenBinaryCompatibilityValidatorPlugin()

        val result = whenRunning("tasks", "--all")

        assertTrue(result.output.contains("updateKotlinAbi"))
    }

    @Test
    fun `given Kotlin project, it creates the check Kotlin ABI task`() {
        givenKotlinProject()
        givenBinaryCompatibilityValidatorPlugin()

        val result = whenRunning("tasks", "--all")

        assertTrue(result.output.contains("checkKotlinAbi"))
    }

    @Test
    fun `given Kotlin project, ABI validation is disabled by default`() {
        givenKotlinProject()
        givenBinaryCompatibilityValidatorPlugin()

        val result = whenRunning("checkKotlinAbi")

        assertTrue(result.output.contains("Kotlin ABI validation is off"))
    }

    @Test
    fun `given Kotlin project, it skips the ABI check when running check by default`() {
        givenKotlinProject()
        givenBinaryCompatibilityValidatorPlugin()

        val result = whenRunning("check")

        assertTrue(result.output.contains("Kotlin ABI validation is off"), result.output)
    }

    @Test
    fun `given Kotlin project opted in, it wires check to the ABI check`() {
        givenKotlinProject()
        givenBinaryCompatibilityValidatorPlugin()
        givenAbiValidationEnabled()
        givenLibrarySource()

        whenRunning("updateKotlinAbi")
        val result = whenRunning("check")

        assertEquals(TaskOutcome.SUCCESS, result.task(":checkKotlinAbi")?.outcome)
        assertFalse(result.output.contains("Kotlin ABI validation is off"), result.output)
    }

    @Test
    fun `given Android project, it creates the check Kotlin ABI task`() {
        givenAndroidLibraryProject()
        givenBinaryCompatibilityValidatorPlugin()

        val result = whenRunning("tasks", "--all")

        assertTrue(result.output.contains("checkKotlinAbi"))
    }

    @Test
    fun `given Android project, it creates the update Kotlin ABI task`() {
        givenAndroidLibraryProject()
        givenBinaryCompatibilityValidatorPlugin()

        val result = whenRunning("tasks", "--all")

        assertTrue(result.output.contains("updateKotlinAbi"))
    }

    @Test
    fun `given Android project, ABI validation is disabled by default`() {
        givenAndroidLibraryProject()
        givenBinaryCompatibilityValidatorPlugin()

        val result = whenRunning("checkKotlinAbi")

        assertTrue(result.output.contains("Kotlin ABI validation is off"))
    }

    @Test
    fun `given Android project, it doesn't wire check to the ABI check by default`() {
        givenAndroidLibraryProject()
        givenBinaryCompatibilityValidatorPlugin()

        val result = whenRunning("check", "--dry-run")

        assertFalse(result.output.contains(":checkKotlinAbi"), result.output)
    }

    @Test
    fun `given Android project opted in, it wires check to the ABI check`() {
        givenAndroidLibraryProject()
        givenBinaryCompatibilityValidatorPlugin()
        givenAbiValidationEnabled()

        val result = whenRunning("check", "--dry-run")

        assertTrue(result.output.contains(":checkKotlinAbi"))
    }

    @Test
    fun `given Android project opted in, it writes the API file when updating the ABI dump`() {
        givenAndroidLibraryProject()
        givenBinaryCompatibilityValidatorPlugin()
        givenAbiValidationEnabled()
        givenLibrarySource()

        whenRunning("updateKotlinAbi")

        assertTrue(projectDir.resolve("api/$PROJECT_NAME.api").readText().contains("HelloWorld"))
    }

    @Test
    fun `given Android project opted in and a current API file, it passes the ABI check`() {
        givenAndroidLibraryProject()
        givenBinaryCompatibilityValidatorPlugin()
        givenAbiValidationEnabled()
        givenLibrarySource()

        whenRunning("updateKotlinAbi")
        val result = whenRunning("checkKotlinAbi")

        assertEquals(TaskOutcome.SUCCESS, result.task(":checkKotlinAbi")?.outcome)
        assertFalse(result.output.contains("Kotlin ABI validation is off"), result.output)
    }

    @Test
    fun `given Android project opted in and an out-of-date API file, it fails the ABI check`() {
        givenAndroidLibraryProject()
        givenBinaryCompatibilityValidatorPlugin()
        givenAbiValidationEnabled()
        givenLibrarySource()
        givenOutOfDateApiFile()

        val result = whenRunningAndFailing("checkKotlinAbi")

        assertEquals(TaskOutcome.FAILED, result.task(":checkKotlinAbi")?.outcome)
    }

    private fun givenKotlinProject() {
        pluginIds.add("org.jetbrains.kotlin.jvm")
        buildScriptLines.add("repositories { mavenCentral() }")
    }

    private fun givenAndroidLibraryProject() {
        pluginIds.add("com.android.library")
        buildScriptLines.add("repositories { google(); mavenCentral() }")
        buildScriptLines.add(
            """
            android {
                namespace = "uk.gov.pipelines.abivalidationtest"
                compileSdk = 36
            }
            """.trimIndent(),
        )
    }

    private fun givenBinaryCompatibilityValidatorPlugin() {
        pluginIds.add("uk.gov.pipelines.binary-compatibility-validator")
    }

    private fun givenAbiValidationEnabled() {
        buildScriptLines.add("gds { abiValidation = true }")
    }

    private fun givenLibrarySource() {
        projectDir.resolve("src/main/kotlin/HelloWorld.kt").apply {
            parentFile.mkdirs()
            writeText("class HelloWorld\n")
        }
    }

    private fun givenOutOfDateApiFile() {
        projectDir.resolve("api/$PROJECT_NAME.api").apply {
            parentFile.mkdirs()
            writeText("public final class GoodbyeWorld {\n}\n")
        }
    }

    private fun whenRunning(vararg arguments: String): BuildResult = runner(*arguments).build()

    private fun whenRunningAndFailing(vararg arguments: String): BuildResult = runner(*arguments).buildAndFail()

    private fun runner(vararg arguments: String): GradleRunner {
        // Groovy build scripts resolve the Android DSL dynamically, so the test doesn't depend on
        // Kotlin script accessors being generated for plugins applied from the injected classpath.
        projectDir.resolve("settings.gradle").writeText("rootProject.name = '$PROJECT_NAME'")
        projectDir.resolve("build.gradle").writeText(
            buildString {
                appendLine("plugins {")
                pluginIds.forEach { appendLine("    id '$it'") }
                appendLine("}")
                buildScriptLines.forEach(::appendLine)
            },
        )

        return GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*arguments)
            .withDebug(true)
    }

    private companion object {
        const val PROJECT_NAME = "abi-validation-test"
    }
}
