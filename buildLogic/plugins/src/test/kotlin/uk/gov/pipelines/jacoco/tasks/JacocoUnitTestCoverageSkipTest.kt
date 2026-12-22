package uk.gov.pipelines.jacoco.tasks

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * Functional tests for the onlyIf on AGP's create<Variant>UnitTestCoverageReport.
 * They run a real Android build, so they need an Android SDK and are skipped without one.
 */
class JacocoUnitTestCoverageSkipTest {
    @TempDir
    lateinit var projectDir: File

    private val androidSdk: String? =
        System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")

    @BeforeEach
    fun setUp() {
        assumeTrue(androidSdk != null, "Android SDK not available; skipping functional test")

        projectDir
            .resolve("local.properties")
            .writeText("sdk.dir=${androidSdk!!.replace("\\", "\\\\")}")

        projectDir.resolve("settings.gradle.kts").writeText(
            """
            pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
            dependencyResolutionManagement { repositories { google(); mavenCentral() } }
            rootProject.name = "coverage-fixture"
            """.trimIndent(),
        )

        projectDir.resolve("src/main/java/uk/gov/pipelines/fixture/Greeter.java").apply {
            parentFile.mkdirs()
            writeText(
                """
                package uk.gov.pipelines.fixture;
                public class Greeter { public String greet() { return "hello"; } }
                """.trimIndent(),
            )
        }
    }

    @Test
    fun `AGP unit test coverage report is skipped when the module has no tests`() {
        writeBuildFile(withTests = false)

        val result = run(":createDebugUnitTestCoverageReport")

        assertThat(
            result.task(":createDebugUnitTestCoverageReport")?.outcome,
            equalTo(TaskOutcome.SKIPPED),
        )
    }

    @Test
    fun `AGP unit test coverage report still runs when the module has tests`() {
        writeBuildFile(withTests = true)
        projectDir.resolve("src/test/java/uk/gov/pipelines/fixture/GreeterTest.java").apply {
            parentFile.mkdirs()
            writeText(
                """
                package uk.gov.pipelines.fixture;
                import org.junit.Test;
                import static org.junit.Assert.assertEquals;
                public class GreeterTest {
                    @Test public void greets() { assertEquals("hello", new Greeter().greet()); }
                }
                """.trimIndent(),
            )
        }

        val result = run(":createDebugUnitTestCoverageReport")

        assertThat(result.task(":testDebugUnitTest")?.outcome, equalTo(TaskOutcome.SUCCESS))
        assertThat(
            result.task(":createDebugUnitTestCoverageReport")?.outcome,
            equalTo(TaskOutcome.SUCCESS),
        )
    }

    private fun writeBuildFile(withTests: Boolean) {
        val testDeps =
            if (withTests) {
                """dependencies { testImplementation("junit:junit:4.13.2") }"""
            } else {
                ""
            }
        projectDir.resolve("build.gradle.kts").writeText(
            """
            plugins {
                id("com.android.library")
                id("uk.gov.pipelines.jacoco-lib-config")
            }
            android {
                namespace = "uk.gov.pipelines.fixture"
                compileSdk = 35
                defaultConfig { minSdk = 26 }
            }
            $testDeps
            """.trimIndent(),
        )
    }

    private fun run(vararg tasks: String): BuildResult =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*tasks, "--configuration-cache", "--stacktrace")
            .build()
}
