package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.shell.ScreenId
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every screen has a parity test (KE-134): a test of the package `screens` calls
 * [ScreenParity.check], or `HomeFieldChecks.parity` for `home`, `fields` and `field`, with its
 * [ScreenId]. The recording holds lines of every screen ([FixtureFilesTest]); a screen that no
 * test compares leaves its lines unread.
 *
 * Reads the screen tests' sources, comments left out, so it needs no fixtures and never skips.
 * It reads text, not what runs: a call in an ignored test or a helper nothing calls counts too,
 * and a comment marker inside a string reads as a comment. Gradle runs it in the module's
 * folder.
 */
class ScreenParityCoverageTest {
    @Test
    fun everyScreenHasAParityTest() {
        assertTrue("runs in app-shell's folder: no folder $SCREEN_TESTS", SCREEN_TESTS.isDirectory)
        val files = SCREEN_TESTS.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val covered = files.flatMap { compared(it.readText()) }.toSet()
        val missing = ScreenId.entries.filter { it.name !in covered }
        assertTrue(
            "no parity test compares ${missing.map { it.id }}: call ScreenParity.check with " +
                "its ScreenId in the screen's test, in the package screens",
            missing.isEmpty(),
        )
        println("${covered.size} screens compared in ${files.size} screen test files")
    }

    /** The check above stands on this: each form of call is found, and nothing else. */
    @Test
    fun theScanFindsEveryFormOfCallAndNoComment() {
        assertEquals(listOf("STYLE"), compared("val n = ScreenParity.check(ScreenId.STYLE)"))
        assertEquals(
            listOf("TINT", "COLOUR"),
            compared("ScreenParity.check(ScreenId.TINT, ScreenId.COLOUR)"),
        )
        assertEquals(
            listOf("SETUP1", "PRESETS"),
            compared("ScreenParity.check(\n    ScreenId.SETUP1,\n    ScreenId.PRESETS,\n)"),
        )
        assertEquals(
            listOf("HOME"),
            compared("HomeFieldChecks.parity(ScreenId.HOME, HomeScreen)"),
        )
        listOf(
            "ScreenFixtures.line(en, Route(ScreenId.STYLE), \"fresh\")",
            "// ScreenParity.check(ScreenId.STYLE)",
            "/** ScreenParity.check(ScreenId.STYLE) */",
            "/*\n * ScreenParity.check(ScreenId.STYLE)\n */",
        ).forEach { assertEquals(it, emptyList<String>(), compared(it)) }
    }

    private companion object {
        /** The screen tests' folder, from the module's folder, where the test runs. */
        val SCREEN_TESTS = File("src/test/kotlin/com/alex/karoo/doppio/app/shell/screens")

        val COMMENT = Regex("""/\*.*?\*/|//[^\n]*""", RegexOption.DOT_MATCHES_ALL)
        val CALL = Regex("""(?:ScreenParity\.check|HomeFieldChecks\.parity)\(([^)]*)\)""")
        val ID = Regex("""ScreenId\.([A-Z0-9_]+)""")

        /** The names of the [ScreenId]s that the parity calls of [source] compare, in order. */
        fun compared(source: String): List<String> =
            CALL.findAll(source.replace(COMMENT, " "))
                .flatMap { call -> ID.findAll(call.groupValues[1]).map { it.groupValues[1] } }
                .toList()
    }
}
