package com.alex.karoo.doppio.app.core.guard

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The code states rules and reasons, never who asked for them (KE-129). The repository is public:
 * the licence names the copyright holder, and nothing else in the code names or quotes a person.
 *
 * Every Kotlin, Java, XML and Gradle file of every module is read line by line: each module's
 * `src` folder and its own Gradle files, and the Gradle files of the root. No line may hold a word
 * that starts with [WORD], in any case: not as a name, not in a comment, not in a string. The
 * vendored SDK in `karoo-ext` and build output are not read.
 *
 * One rule lets a word through: [WORD] joined to a letter before it, as in the framework names
 * `LifecycleOwner`, `SavedStateRegistryOwner` and `ViewModelStoreOwner`. Those are part of a
 * longer name and say nothing about a person.
 *
 * A failure gives the file and the line. Write the rule or the reason itself, in the file's own
 * voice; name a part of the code by what it is (a container, a host, a holder). Never add an
 * exception here. The files read are not inputs of this test task, so Gradle may skip it as up
 * to date: run it with `--rerun`, as the local check does.
 */
class NoOwnerQuotesTest {

    @Test
    fun noLineOfTheModulesHoldsTheWord() {
        val files = sourceFiles()
        val hits = files.flatMap { file ->
            hits(file.readText()).map { (line, text) -> "${rel(file)}:$line  ${text.trim()}" }
        }
        println("NoOwnerQuotesTest: ${files.size} files read")
        if (hits.isNotEmpty()) {
            fail(
                "KE-129: the code names no person and quotes no one. State the rule or the " +
                    "reason itself, and name a part of the code by what it is. ${hits.size} " +
                    "hit(s):\n" + hits.joinToString("\n") { "  $it" },
            )
        }
    }

    /** Every module is read, the debug source sets and the Gradle files too; the SDK is not. */
    @Test
    fun theWalkReadsEveryModuleAndLeavesTheSdkOut() {
        val paths = sourceFiles().map { rel(it) }
        listOf(
            "app/src/main/", "app/src/debug/", "app-core/src/main/", "app-core/src/test/",
            "app-field/src/main/", "app-shell/src/main/", "karoo-doppio-ui/src/main/",
            "karoo-doppio-ui-android/src/main/", "karoo-doppio-kit/src/main/",
            "build-logic/src/main/",
        ).forEach { set -> assertTrue("nothing read under $set", paths.any { it.startsWith(set) }) }
        listOf("build.gradle.kts", "settings.gradle.kts", "app/build.gradle.kts").forEach {
            assertTrue("$it is not read", it in paths)
        }
        assertTrue(paths.none { it.startsWith("karoo-ext/") })
        assertTrue(paths.none { path -> path.split('/').any { it in SKIPPED_FOLDERS } })
        assertTrue(paths.any { it.endsWith(".xml") })
    }

    // The checks above stand on these: they prove the matching on known lines.

    @Test
    fun theWordIsFoundInEveryCaseAndForm() {
        val word = WORD
        val title = word.replaceFirstChar { it.uppercase() }
        listOf(
            "/** $title, 2001-01-01: \"two px more\". */",
            " * (KE-1; $word, 2001-01-01) a quote",
            "// as the $word's pick",
            "// ${word.uppercase()}: none",
            "val $word = 1",
            "private val _$word: View",
            "<string name=\"a\">The ${word}s</string>",
            "fun f() = ${word}View.invalidate()",
        ).forEach { line -> assertEquals(line, listOf(1), hits(line).map { it.first }) }
    }

    @Test
    fun aFrameworkNameJoinedToALetterPasses() {
        listOf(
            "import androidx.lifecycle.LifecycleOwner",
            "class A : SavedStateRegistryOwner, ViewModelStoreOwner",
            "val lifecycleOwner = this",
            "// no person here: town, grown, downer, known",
        ).forEach { line -> assertEquals(line, emptyList<Int>(), hits(line).map { it.first }) }
    }

    @Test
    fun aHitGivesItsLineNumber() {
        val text = "package x\n\n// fine\n// ${WORD.uppercase()} said so\nval a = 1\n"
        assertEquals(listOf(4), hits(text).map { it.first })
    }

    private companion object {
        /** The word, spelt in two parts so that this file passes its own scan. */
        val WORD = "own" + "er"

        /** [WORD] at the start of a word: no letter right before it, any case. */
        val MATCH = Regex("(?<![A-Za-z])$WORD", RegexOption.IGNORE_CASE)

        /** The files read: Kotlin, Kotlin script (Gradle), Java, XML and Groovy Gradle. */
        val EXTENSIONS = setOf("kt", "kts", "java", "xml", "gradle")

        /** Build output and tool caches, never read. */
        val SKIPPED_FOLDERS = setOf("build", "build.nosync", ".gradle", ".kotlin")

        /** The vendored Karoo SDK: its code and licence are not this project's to change. */
        const val SDK = "karoo-ext"

        /** The repository root: the test runs in the module's folder. */
        val root: File = checkNotNull(File("").absoluteFile.parentFile).also { root ->
            check(root.resolve("settings.gradle.kts").isFile) {
                "NoOwnerQuotesTest runs in a module folder of the repository, not in $root"
            }
        }

        /** The lines of [text] that hold [WORD], numbered from 1, with their text. */
        fun hits(text: String): List<Pair<Int, String>> =
            text.lines().withIndex()
                .filter { (_, line) -> MATCH.containsMatchIn(line) }
                .map { (index, line) -> index + 1 to line }

        /**
         * The modules: the root's folders with a `src` folder (the included `build-logic` too),
         * apart from the SDK. Their `src` trees and own Gradle files, and the root's Gradle files.
         */
        fun sourceFiles(): List<File> {
            val modules = root.listFiles().orEmpty()
                .filter { it.isDirectory && it.name != SDK && it.resolve("src").isDirectory }
            val gradle = (modules + root).flatMap { folder ->
                folder.listFiles().orEmpty().filter { it.isFile && it.isRead() }
            }
            val sources = modules.flatMap { module ->
                module.resolve("src").walkTopDown()
                    .onEnter { it.name !in SKIPPED_FOLDERS }
                    .filter { it.isFile && it.isRead() }
                    .toList()
            }
            return (gradle + sources).sortedBy { rel(it) }
        }

        fun File.isRead(): Boolean = extension in EXTENSIONS

        fun rel(file: File): String = file.relativeTo(root).invariantSeparatorsPath
    }
}
