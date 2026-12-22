package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.i18n.gen.PluralIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every text of the string tables is used (KE-163): an id that no main source names keeps rows in
 * five languages which no rider can see, and someone goes on translating them.
 *
 * A use is the constant, `StringIds.X` or `PluralIds.X`, or the id in quotes, `StringId("x")`,
 * as the value, preset, language, colour and release tables write it. The `i18n/gen` tables
 * themselves do not count, and neither do tests and debug sources.
 *
 * A failure names the ids: delete each from its list and its constant, and its row from the five
 * tables. The files read are not inputs of this test task, so Gradle may skip it as up to date:
 * run it with `--rerun`, as the local check does.
 */
class TextIdsUsedTest {
    @Test
    fun everyTextIdIsNamedInAMainSource() {
        val sources = mainSources()
        assertTrue("only ${sources.size} files read", sources.size > 100)
        val used = sources.flatMapTo(HashSet()) { uses(it.readText()) }
        val strings = StringIds.SHIPS + StringIds.SPOKEN + StringIds.EXTRA_EN
        val plurals = PluralIds.SHIPS + PluralIds.SPOKEN + PluralIds.EXTRA_EN
        val unused = (strings.map { it.value } + plurals.map { it.value }).filter { it !in used }
        assertEquals("texts that nothing shows or speaks", emptyList<String>(), unused)
    }

    // The check above stands on this: it proves the matching on known lines.

    @Test
    fun aUseIsTheConstantOrTheQuotedId() {
        assertEquals(setOf("tap_none"), uses("ctx.t[StringIds.TAP_NONE]"))
        assertEquals(setOf("n_values"), uses("t.plural(PluralIds.N_VALUES, 3)"))
        assertEquals(setOf("german"), uses("name = StringId(\"german\"),"))
        assertEquals(emptySet<String>(), uses("Change.NOTHING; \"right\"; FieldNameIds.LEFT"))
    }

    private companion object {
        val CONSTANT = Regex("""\b(?:StringIds|PluralIds)\.([A-Z][A-Z0-9_]*)\b""")
        val QUOTED = Regex("""\b(?:StringId|PluralId)\("([a-z0-9_]+)"\)""")

        fun uses(text: String): Set<String> =
            CONSTANT.findAll(text).mapTo(HashSet()) { it.groupValues[1].lowercase() } +
                QUOTED.findAll(text).map { it.groupValues[1] }

        /** The Kotlin files of every module's `src/main`, without the string tables. */
        fun mainSources(): List<File> {
            val root = checkNotNull(File("").absoluteFile.parentFile)
            check(root.resolve("settings.gradle.kts").isFile) {
                "TextIdsUsedTest runs in a module folder of the repository, not in $root"
            }
            return root.listFiles().orEmpty()
                .map { it.resolve("src/main") }
                .filter { it.isDirectory }
                .flatMap { main -> main.walkTopDown().filter { it.extension == "kt" }.toList() }
                .filter { "/i18n/gen/" !in it.invariantSeparatorsPath }
        }
    }
}
