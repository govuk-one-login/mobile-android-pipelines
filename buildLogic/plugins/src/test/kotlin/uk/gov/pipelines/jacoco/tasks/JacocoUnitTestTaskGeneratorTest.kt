package uk.gov.pipelines.jacoco.tasks

import com.android.build.gradle.tasks.factory.AndroidUnitTest
import org.gradle.api.Project
import org.gradle.api.internal.TaskInternal
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import uk.gov.pipelines.filetree.fetcher.FileTreeFetcher
import java.io.File

/**
 * Runs in the same process as the test task, so that Jacoco can record coverage. Tests that use
 * Gradle TestKit run in a separate process, which Jacoco doesn't see.
 */
class JacocoUnitTestTaskGeneratorTest {
    @TempDir
    lateinit var projectDir: File

    private lateinit var project: Project
    private lateinit var executionData: File

    @BeforeEach
    fun setUp() {
        project = ProjectBuilder.builder().withProjectDir(projectDir).build()
        executionData = projectDir.resolve("$UNIT_TEST_TASK.exec")

        project.tasks
            .register(UNIT_TEST_TASK, AndroidUnitTest::class.java)
            .get()
            .jacocoCoverageOutputFile
            .set(executionData)
        project.tasks.register(COVERAGE_TASK)

        JacocoUnitTestTaskGenerator(
            project = project,
            classDirectoriesFetcher =
                FileTreeFetcher { project.provider { project.fileTree("./") } },
            variant = "debug",
        ).generate()
    }

    @Test
    fun `coverage report is skipped without unit test execution data`() {
        assertFalse(coverageTaskWouldRun())
    }

    @Test
    fun `coverage report runs with unit test execution data`() {
        executionData.createNewFile()

        assertTrue(coverageTaskWouldRun())
    }

    private fun coverageTaskWouldRun(): Boolean {
        val task = project.tasks.getByName(COVERAGE_TASK) as TaskInternal
        return task.onlyIf.isSatisfiedBy(task)
    }

    private companion object {
        const val UNIT_TEST_TASK = "testDebugUnitTest"
        const val COVERAGE_TASK = "createDebugUnitTestCoverageReport"
    }
}
