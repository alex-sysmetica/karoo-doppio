package com.alex.karoo.doppio.buildlogic

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * [uncommittedFiles], [headCommit], [describedCommit] and [currentBranch] in a repository of their
 * own, with one commit that holds `Old.kt`.
 */
class GitTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val other = TemporaryFolder()

    private val root: File get() = folder.root

    /** Runs git here and nowhere else, without the settings and hooks of this machine. */
    private fun git(vararg args: String, root: File = this.root): String {
        val own = listOf("user.name=Test", "user.email=none", "commit.gpgsign=false")
            .flatMap { listOf("-c", it) }
        val command = listOf("git") + own + args
        val process = ProcessBuilder(command).directory(root).redirectErrorStream(true).apply {
            environment().keys.removeIf { it.startsWith("GIT_") }
            environment()["GIT_CONFIG_GLOBAL"] = "/dev/null"
            environment()["GIT_CONFIG_NOSYSTEM"] = "1"
        }.start()
        val said = process.inputStream.bufferedReader().readText()
        assertEquals("$command: $said", 0, process.waitFor())
        return said.trim()
    }

    @Before
    fun commitOneFile() = commitOneFile(root, "First")

    private fun commitOneFile(root: File, message: String) {
        git("init", "--quiet", root = root)
        root.resolve(".gitignore").writeText("build/\n")
        root.resolve("Old.kt").writeText("val a = 1\n")
        git("add", ".", root = root)
        git("commit", "--quiet", "--message", message, root = root)
    }

    @Test
    fun aCleanCheckoutHasNone() {
        assertEquals(emptyList<String>(), uncommittedFiles(root))
    }

    @Test
    fun aChangedFileIsOne() {
        root.resolve("Old.kt").writeText("val a = 2\n")
        assertEquals(listOf(" M Old.kt"), uncommittedFiles(root))
        git("add", ".")
        assertEquals("staged is not committed", listOf("M  Old.kt"), uncommittedFiles(root))
    }

    /** The build stamp says nothing about this one. */
    @Test
    fun aNewFileIsOneWhateverTheSettingsSay() {
        root.resolve("New.kt").writeText("val b = 1\n")
        assertEquals(listOf("?? New.kt"), uncommittedFiles(root))
        git("config", "status.showUntrackedFiles", "no")
        assertEquals(listOf("?? New.kt"), uncommittedFiles(root))
        assertEquals(git("rev-parse", "--short=7", "HEAD"), describedCommit(root))
    }

    @Test
    fun knowsATagByItsWholeName() {
        assertEquals(false, hasTag(root, "v1.1.0"))
        git("tag", "v1.1.0")
        assertEquals(true, hasTag(root, "v1.1.0"))
        assertEquals("another one", false, hasTag(root, "v1.1"))
    }

    @Test
    fun aFileGitIgnoresIsNone() {
        root.resolve("build").mkdir()
        root.resolve("build/out.txt").writeText("made")
        assertEquals(emptyList<String>(), uncommittedFiles(root))
    }

    /** A log pulled into the assets would be in the APK, and `git status` never names it. */
    @Test
    fun namesTheIgnoredFilesAmongTheSourcesAlone() {
        root.resolve(".gitignore").writeText("build/\n*.log\n.DS_Store\n")
        for (path in listOf("app/src/main/assets", "app/src/debug/assets", "app/build/src/main")) {
            root.resolve(path).mkdirs()
            root.resolve("$path/ride.log").writeText("1")
        }
        root.resolve("app/src/main/.DS_Store").writeText("1")
        root.resolve("app/src/main/New.kt").writeText("val b = 1\n")
        root.resolve(".gitignore").appendText("trees/\n")
        commitOneFile(root.resolve("trees/other").apply { mkdirs() }, "Another checkout")
        assertEquals(listOf("app/src/main/assets/ride.log"), ignoredSources(root))
    }

    @Test
    fun aFolderThatIsNoCheckoutHasNoAnswer() {
        root.resolve(".git").deleteRecursively()
        assertNull(uncommittedFiles(root))
        assertNull(ignoredSources(root))
        assertNull(headCommit(root))
        assertNull(describedCommit(root))
    }

    @Test
    fun theCommitIsTheOneOfTheCheckoutNow() {
        val first = headCommit(root)
        assertEquals(git("rev-parse", "HEAD"), first)
        git("commit", "--quiet", "--allow-empty", "--message", "Second")
        assertEquals(git("rev-parse", "HEAD"), headCommit(root))
        assertNotEquals(first, headCommit(root))
    }

    @Test
    fun theBranchIsTheOneTheCheckoutIsOnAndNoneWhileACommitIsCheckedOut() {
        git("switch", "--quiet", "--create", "task/KE-1-one")
        assertEquals("task/KE-1-one", currentBranch(root))
        git("switch", "--quiet", "--detach")
        assertNull(currentBranch(root))
    }

    @Test
    fun aBranchNameIsPlainInTheBuild() {
        assertEquals("task/KE-1-one", plainName("task/KE-1-one"))
        assertEquals("fix-_wind_", plainName("fix-\"wind\""))
        assertEquals("", plainName(null))
    }

    /** As in a hook, an alias or `git rebase --exec` of another, clean checkout. */
    @Test
    fun anotherCheckoutInTheEnvironmentIsNotAsked() {
        val other = other.root.also { commitOneFile(it, "Other") }
        val inHook = System.getenv() + mapOf(
            "GIT_DIR" to other.resolve(".git").path,
            "GIT_WORK_TREE" to other.path,
            "GIT_INDEX_FILE" to other.resolve(".git/index").path,
        )
        root.resolve("Old.kt").writeText("val a = 2\n")
        assertEquals(listOf(" M Old.kt"), uncommittedFiles(root, inHook))
        assertEquals(git("rev-parse", "HEAD"), headCommit(root, inHook))
        val stamp = git("rev-parse", "--short=7", "HEAD") + "-dirty"
        assertEquals(stamp, describedCommit(root, inHook))
    }
}
