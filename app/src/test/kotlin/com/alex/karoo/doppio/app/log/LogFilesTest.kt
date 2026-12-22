package com.alex.karoo.doppio.app.log

import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The files of the debug log on real folders, with a clock and an uptime of the test's own. */
class LogFilesTest {
    @get:Rule val temp = TemporaryFolder()

    private val shared by lazy { File(temp.root, "shared/logs") }
    private val own by lazy { File(temp.root, "own/logs") }
    private var time = LocalDateTime.of(2026, 12, 21, 19, 5, 1)
    private var uptime = 0L
    private val failures = mutableListOf<Exception>()

    private fun files(
        limits: LogFiles.Limits = LogFiles.Limits(),
        header: () -> List<String> = { listOf("head") },
        folders: () -> List<File?> = { listOf(shared, own) },
    ) = LogFiles(folders, header, { uptime }, { time }, limits, { failures += it })

    private fun names(folder: File) = folder.list().orEmpty().sorted()

    /** A folder that cannot be made: a file has its name. */
    private fun blocked(): File = File(temp.newFile(), "logs")

    @Test
    fun aFileBeginsWithTheHeaderAndTakesEachWrite() {
        val files = files()
        files.write("one\n")
        files.write("two\n", sync = true)
        assertEquals(listOf("debug-0001-2026-12-21-190501.txt"), names(shared))
        assertEquals("head\none\ntwo\n", shared.listFiles()!!.single().readText())
        assertEquals(shared, files.folder)
    }

    @Test
    fun beginAndAFullFileGoOnInTheNextNumberWithAHeaderOfItsOwn() {
        val files = files(LogFiles.Limits(fileBytes = 12))
        files.write("one\n")
        files.write("two\n")
        files.write("six\n")
        files.begin()
        files.write("ten\n")
        assertEquals(
            listOf("one", "two", "six", "ten"),
            shared.listFiles()!!.sorted().map { it.readLines().last() },
        )
        assertTrue(shared.listFiles()!!.all { it.readLines().first() == "head" })
    }

    @Test
    fun manySmallFilesNeverPushOutABigOne() {
        val files = files(LogFiles.Limits(fileBytes = 1_000, totalBytes = 10_000))
        files.write("x".repeat(900) + "\n")
        val big = shared.listFiles()!!.single()
        repeat(50) {
            files.begin()
            files.write("tiny\n")
        }
        assertTrue(big.exists())
        assertEquals(51, names(shared).size)
    }

    @Test
    fun theOldestGoWhenAllAreOverTheLimitWhateverTheClockSays() {
        val files = files(LogFiles.Limits(fileBytes = 100, totalBytes = 300))
        repeat(6) {
            files.begin()
            files.write("y".repeat(80) + "\n")
            // The Karoo's clock steps back: the numbers still tell the order.
            time = time.minusDays(1)
        }
        assertEquals(listOf("0004", "0005", "0006"), names(shared).map { it.substring(6, 10) })
    }

    @Test
    fun withoutTheBestFolderItWritesToTheNextAndMovesItsFilesLater() {
        var there = false
        val files = files { listOf(shared.takeIf { there }, own) }
        files.write("early\n")
        assertEquals(1, names(own).size)
        assertTrue(failures.isEmpty())
        there = true
        files.write("still there\n")
        assertFalse(shared.exists())
        uptime += LogFiles.RETRY_MS
        files.write("late\n")
        assertEquals(emptyList<String>(), names(own))
        assertEquals(listOf("0001", "0002"), names(shared).map { it.substring(6, 10) })
        assertEquals(
            listOf("early", "still there", "late"),
            shared.listFiles()!!.sorted().flatMap { it.readLines() }.filter { it != "head" },
        )
    }

    /** The files of a start without shared storage are the newest there: they must not go first. */
    @Test
    fun movedFilesGetTheNextNumbersAlsoInAFullFolder() {
        val limits = LogFiles.Limits(fileBytes = 1_000, totalBytes = 100_000, files = 5)
        files(limits).apply {
            repeat(5) {
                begin()
                write("old $it\n")
            }
        }
        var there = false
        val files = files(limits) { listOf(shared.takeIf { there }, own) }
        files.write("start\n")
        assertEquals("0001", names(own).single().substring(6, 10))
        File(own, "ridelog.txt").writeText("copy of this start")
        File(shared, "ridelog.txt").writeText("older copy")
        there = true
        uptime += LogFiles.RETRY_MS
        files.write("ride\n")
        val logs = shared.listFiles()!!.filter { it.name.startsWith("debug") }.sorted()
        assertEquals(
            listOf("old 2", "old 3", "old 4", "start", "ride"),
            logs.map { it.readLines()[1] },
        )
        assertEquals("0006-2026-12-21-190501.txt", logs[3].name.removePrefix("debug-"))
        assertEquals(emptyList<String>(), names(own))
        assertEquals("copy of this start", File(shared, "ridelog.txt").readText())
    }

    @Test
    fun aFileThatWasDeletedIsFollowedByOneWithAHeader() {
        val files = files()
        files.write("one\n")
        shared.listFiles()!!.single().delete()
        files.write("two\n")
        assertEquals("head\ntwo\n", shared.listFiles()!!.single().readText())
        shared.deleteRecursively()
        files.write("three\n")
        assertEquals("head\nthree\n", shared.listFiles()!!.single().readText())
        assertTrue(failures.isEmpty())
    }

    /** Shared storage goes away in the middle of a ride: the lines go on in the app's own. */
    @Test
    fun aFileThatFailsIsFollowedByOneInTheNextFolderWithTheSameText() {
        val files = files()
        files.write("one\n")
        assertTrue(shared.listFiles()!!.single().setWritable(false))
        assertTrue(shared.setWritable(false))
        try {
            files.write("two\n")
            files.write("three\n")
        } finally {
            shared.setWritable(true)
        }
        assertEquals("head\ntwo\nthree\n", own.listFiles()!!.single().readText())
        assertEquals(1, failures.size)
    }

    @Test
    fun aFolderThatIsThereButCannotBeUsedCountsAsMissing() {
        val bad = blocked()
        files { listOf(bad, own) }.write("one\n")
        assertEquals("head\none\n", own.listFiles()!!.single().readText())
    }

    @Test
    fun aFailureIsToldOnceNeverThrownAndTriedAgainLater() {
        var folder: File? = blocked()
        val files = files { listOf(folder) }
        repeat(5) { files.write("lost\n") }
        uptime += LogFiles.RETRY_MS
        files.write("lost\n")
        assertEquals(1, failures.size)
        assertTrue(failures.single() is IOException)
        folder = shared
        files.write("too soon\n")
        assertFalse(shared.exists())
        uptime += LogFiles.RETRY_MS
        files.write("back\n")
        assertEquals("head\nback\n", shared.listFiles()!!.single().readText())
    }

    @Test
    fun aHeaderThatFailsLeavesTheFile() {
        files(header = { throw IllegalStateException("down") }).write("one\n")
        val lines = shared.listFiles()!!.single().readLines()
        assertEquals("one", lines.last())
        assertTrue(lines.first(), "down" in lines.first())
    }

    @Test
    fun otherFilesOfTheFolderStay() {
        shared.mkdirs()
        val other = File(shared, "ridelog.txt").apply { writeText("z".repeat(500)) }
        val files = files(LogFiles.Limits(fileBytes = 10, totalBytes = 20, files = 1))
        repeat(3) {
            files.begin()
            files.write("a\n")
        }
        assertTrue(other.exists())
        assertEquals(2, names(shared).size)
    }
}
