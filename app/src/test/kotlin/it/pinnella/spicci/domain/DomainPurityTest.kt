package it.pinnella.spicci.domain

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** domain/ is plain Kotlin: no Android, AndroidX or Room imports (docs/PIANO-TECNICO.md, section 2). */
class DomainPurityTest {
    @Test
    fun domainImportsNothingFromAndroid() {
        // Unit tests run with the module directory (app/) as working directory.
        val domainDir = File("src/main/kotlin/it/pinnella/spicci/domain")
        assertTrue("Domain sources not found at ${domainDir.absolutePath}", domainDir.isDirectory)
        val files = domainDir.walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue(files.isNotEmpty())

        val offending = files.flatMap { file ->
            file.readLines()
                .filter { line -> line.startsWith("import android") || line.contains("LocalDate.now()") }
                .map { "${file.name}: $it" }
        }
        assertTrue("Forbidden lines in domain:\n${offending.joinToString("\n")}", offending.isEmpty())
    }
}
