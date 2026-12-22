package com.alex.karoo.doppio.app.log

import java.io.File
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import timber.log.Timber

/** The debug log with its real thread and real files; [DebugLog.flush] waits for what it wrote. */
class DebugLogTest {
    @get:Rule val temp = TemporaryFolder()

    private val folder by lazy { File(temp.root, "logs") }
    private val time = LocalDateTime.of(2026, 12, 21, 19, 5, 1, 7_000_000)
    private val log by lazy { log() }

    private fun log(
        opening: (File?) -> List<String> = { emptyList() },
        stored: () -> Boolean = { false },
    ) = DebugLog(
        LogFiles({ listOf(folder) }, { listOf("head") }, { 0L }, { time }),
        opening,
        { time },
        stored,
    )

    @Before fun plant() = Timber.plant(log.tree)

    @After fun uproot() = Timber.uprootAll()

    /** The lines of every file in order, without their time. */
    private fun lines(): List<String> =
        folder.listFiles().orEmpty().sorted().flatMap { it.readLines() }
            .map { it.removePrefix("2026-12-21 19:05:01.007 ") }

    @Test
    fun offKeepsNothingRunsNoMessageAndMakesNoFolder() {
        log.d { "before the switch is known" }
        log.set(false)
        var ran = false
        log.d { "never".also { ran = true } }
        Timber.w("a warning")
        assertFalse(ran)
        assertEquals(0, log.recording)
        assertFalse(log.flush(50))
        assertFalse(folder.exists())
    }

    @Test
    fun theLinesBeforeTheSwitchIsKnownBeginTheRecording() {
        log.d { "early" }
        Timber.i("start")
        log.set(true)
        log.d { "later" }
        assertTrue(log.flush())
        assertEquals(
            listOf("head", "S recording 1 on", "D early", "I start", "D later"),
            lines(),
        )
    }

    @Test
    fun offEndsWithTheLastLineAndOnBeginsANewFile() {
        log.set(true)
        assertEquals(1, log.recording)
        log.d { "one" }
        log.set(false)
        log.d { "not written" }
        log.set(true)
        assertEquals(2, log.recording)
        log.d { "two" }
        log.set(true)
        assertTrue(log.flush())
        assertEquals(
            listOf(
                "head", "S recording 1 on", "D one", "S recording off",
                "head", "S recording 2 on", "D two",
            ),
            lines(),
        )
        assertEquals(2, folder.list()!!.size)
    }

    @Test
    fun timberLinesHaveTheirLevelAndAnErrorItsStackTrace() {
        log.set(true)
        Timber.d("detail")
        Timber.w("warning")
        Timber.e(IllegalStateException("why"), "failed")
        assertTrue(log.flush())
        val lines = lines().drop(2)
        assertEquals(listOf("D detail", "W warning", "E failed"), lines.take(3))
        assertTrue(lines[3], lines[3].startsWith("    java.lang.IllegalStateException: why"))
        assertTrue(lines[4], lines[4].trim().startsWith("at "))
    }

    @Test
    fun aMessageThatThrowsIsALineAndNothingElse() {
        log.set(true)
        log.d { throw IllegalStateException("bad line") }
        log.d { "next" }
        assertTrue(log.flush())
        assertEquals(
            listOf("D log.failed java.lang.IllegalStateException", "D next"),
            lines().drop(2),
        )
    }

    @Test
    fun aFullQueueDropsLinesAndSaysHowManyButNeverTheSwitch() {
        // The writer stands still in the opening until the queue is over its limit.
        val go = CountDownLatch(1)
        val log = log(opening = { go.await(10, TimeUnit.SECONDS).let { emptyList() } })
        log.set(true)
        repeat(DebugLog.MAX_WAITING + 100) { n -> log.d { "line $n" } }
        log.set(false)
        go.countDown()
        assertTrue(log.flush(5_000))
        val lines = lines()
        assertTrue(lines.count { it.startsWith("D line") } in 1..DebugLog.MAX_WAITING)
        assertEquals("S recording off", lines.last())
        log.set(true)
        log.d { "after" }
        assertTrue(log.flush())
        assertEquals("D after", lines().last { it.startsWith("D") })
        assertTrue(lines().toString(), lines().any { it.startsWith("W log.dropped lines=") })
    }

    @Test
    fun aCrashIsWrittenBeforeTheHandlerThatWasThereRuns() {
        log.set(true)
        val before = Thread.getDefaultUncaughtExceptionHandler()
        try {
            var written: List<String>? = null
            Thread.setDefaultUncaughtExceptionHandler { _, _ -> written = lines() }
            log.catchCrashes()
            Thread { throw IllegalStateException("boom") }.apply {
                name = "ride"
                start()
                join(5_000)
            }
            val lines = written.orEmpty()
            assertTrue("$lines", "E crash thread=ride" in lines)
            assertTrue("$lines", lines.any { "IllegalStateException: boom" in it })
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
    }

    @Test
    fun aCrashWhileOffWritesNothingAndStillReachesTheHandler() {
        log.set(false)
        val before = Thread.getDefaultUncaughtExceptionHandler()
        try {
            var reached = false
            Thread.setDefaultUncaughtExceptionHandler { _, _ -> reached = true }
            log.catchCrashes()
            Thread { throw IllegalStateException("boom") }.apply {
                start()
                join(5_000)
            }
            assertTrue(reached)
            assertFalse(folder.exists())
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
    }

    /** The graph that would tell the switch cannot be built: the log asks the store itself. */
    @Test
    fun aCrashBeforeTheSwitchIsToldIsWrittenWhenTheStoreSaysOn() {
        val log = log(stored = { true })
        log.d { "early" }
        log.crashed(Thread.currentThread(), IllegalStateException("no graph"))
        val lines = lines()
        assertTrue("$lines", "D early" in lines)
        assertTrue("$lines", lines.any { "IllegalStateException: no graph" in it })
    }

    @Test
    fun aCrashBeforeTheSwitchIsToldWaitsForNothingWhenTheStoreSaysOff() {
        val log = log(stored = { false })
        log.d { "early" }
        val start = System.nanoTime()
        log.crashed(Thread.currentThread(), IllegalStateException("no graph"))
        assertTrue(System.nanoTime() - start < TimeUnit.MILLISECONDS.toNanos(500))
        assertFalse(folder.exists())
    }

    @Test
    fun theOpeningGetsTheFolderAndARecordingGoesOnWithoutIt() {
        var asked: File? = null
        val log = log(opening = { asked = it; throw IllegalStateException("no reasons") })
        log.set(true)
        log.d { "one" }
        assertTrue(log.flush())
        assertEquals(folder, asked)
        assertTrue(lines().any { "no reasons" in it })
        assertEquals("D one", lines().last())
    }

    @Test
    fun aLongTextIsCut() {
        val line = DebugLog.line(time, 'E', (1..100).joinToString("\n") { "$it" })
        assertEquals(61, line.trimEnd().lines().size)
        assertTrue(line, line.endsWith("    … 40 more lines\n"))
        assertEquals(1, DebugLog.line(time, 'D', "one").trimEnd().lines().size)
        assertTrue(DebugLog.line(time, 'D', "a".repeat(9_000)).length < 2_100)
    }
}
