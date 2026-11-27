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

        // "Now" must come from an injected Clock: no clock-less now() and no system clock.
        val clockless = Regex(
            "\\b(LocalDate|YearMonth|LocalDateTime|LocalTime|Instant|ZonedDateTime)\\.now\\(\\s*\\)|systemDefaultZone|systemUTC",
        )
        val offending = files.flatMap { file ->
            file.readLines()
                .filter { line -> line.startsWith("import android") || clockless.containsMatchIn(line) }
                .map { "${file.name}: $it" }
        }
        assertTrue("Forbidden lines in domain:\n${offending.joinToString("\n")}", offending.isEmpty())
    }
}
