package uk.gov.pipelines

import org.gradle.api.plugins.ExtensionContainer

open class GdsExtension {
    /**
     * Opts the module in for binary compatibility validation.
     *
     * See https://kotlinlang.org/docs/gradle-binary-compatibility-validation.html
     */
    var abiValidation: Boolean = false

    companion object {
        const val NAME = "gds"
    }
}

internal fun ExtensionContainer.findOrCreateGdsExtension(): GdsExtension =
    findByType(GdsExtension::class.java)
        ?: create(GdsExtension.NAME, GdsExtension::class.java)
