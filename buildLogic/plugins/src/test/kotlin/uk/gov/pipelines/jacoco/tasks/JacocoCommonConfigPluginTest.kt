package uk.gov.pipelines.jacoco.tasks

import org.gradle.api.tasks.testing.Test as GradleTest
import org.gradle.testfixtures.ProjectBuilder
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

class JacocoCommonConfigPluginTest {

    @Test
    fun `test tasks do not fail when no tests are discovered`() {
        val project = ProjectBuilder.builder().build()
        project.tasks.register("probeTest", GradleTest::class.java)

        project.plugins.apply("uk.gov.pipelines.jacoco-common-config")

        val testTask = project.tasks.named("probeTest", GradleTest::class.java).get()
        assertThat(testTask.failOnNoDiscoveredTests.get(), equalTo(false))
    }
}
