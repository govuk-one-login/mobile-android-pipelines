package uk.gov.pipelines

import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class GdsExtensionTest {
    private val project = ProjectBuilder.builder().build()

    @Test
    fun `it disables ABI validation by default`() {
        val extension = project.extensions.findOrCreateGdsExtension()

        assertFalse(extension.abiValidation)
    }

    @Test
    fun `given no extension, findOrCreate creates the gds extension`() {
        val extension = project.extensions.findOrCreateGdsExtension()

        assertSame(extension, project.extensions.getByName(GdsExtension.NAME))
    }

    @Test
    fun `given extension already exists, findOrCreate returns the existing extension`() {
        val existingExtension = project.extensions.create(GdsExtension.NAME, GdsExtension::class.java)

        val extension = project.extensions.findOrCreateGdsExtension()

        assertSame(existingExtension, extension)
    }
}
