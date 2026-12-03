package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.FixtureLoader
import java.io.InputStream
import org.junit.Assume

/**
 * The field's fixture files, for the tests of this module. They are not part of this repository:
 * a test that reads one skips, with [ABSENT] as its message, where none of them is there. Where
 * only some are there, the files are broken, and the test fails.
 */
internal object RecordedFiles {
    const val METRICS = "metrics.json.gz"

    private val FILES = listOf(METRICS, "fits.jsonl.gz", "plans.jsonl.gz", "names.jsonl.gz")

    /** The skip message that `parityCheck` looks for. */
    private const val ABSENT = "fixtures absent (Q30)"

    /** Reads fixture file [name] with [read]. Skips the test where the fixtures are absent. */
    fun <T> read(name: String, read: (InputStream) -> T): T {
        Assume.assumeTrue(ABSENT, FILES.any { stream(it)?.use { true } == true })
        return checkNotNull(stream(name)) { "the fixtures are there, but not $name" }.use(read)
    }

    private fun stream(name: String): InputStream? =
        FixtureLoader::class.java.getResourceAsStream("/fixtures/field/$name")
}
