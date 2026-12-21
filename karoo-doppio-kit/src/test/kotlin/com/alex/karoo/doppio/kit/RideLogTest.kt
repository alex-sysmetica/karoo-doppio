package com.alex.karoo.doppio.kit

import android.util.Log
import java.io.File
import java.io.IOException
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.Executor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import timber.log.Timber

/** The ride log: its lines, its two files, and what of Timber reaches them. */
class RideLogTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val current get() = File(folder.root, "ridelog.txt")
    private val older get() = File(folder.root, "ridelog.1.txt")

    @After
    fun uproot() = Timber.uprootAll()

    // The line.

    private fun line(text: String, error: Throwable? = null, priority: Int = Log.INFO) =
        LogLine.of(AT, ZoneOffset.UTC, priority, text, error)

    @Test
    fun aLineHasTheTimeTheLevelAndTheText() {
        assertEquals("2026-05-09 14:03:27.081 I cells ready", line("cells ready"))
        assertEquals("2026-05-09 14:03:27.081 W slow", line("slow", priority = Log.WARN))
        assertEquals("2026-05-09 14:03:27.081 E gone", line("gone", priority = Log.ERROR))
        assertEquals("2026-05-09 14:03:27.081 A never", line("never", priority = Log.ASSERT))
    }

    @Test
    fun theTimeIsTheZonesOwn() {
        val warsaw = LogLine.of(AT, ZoneId.of("Europe/Warsaw"), Log.INFO, "x", null)
        assertEquals("2026-05-09 16:03:27.081 I x", warsaw)
    }

    @Test
    fun breaksInATextStayOnTheLine() {
        assertEquals("2026-05-09 14:03:27.081 I one / two / three", line("one\ntwo \r\n\n three\n"))
    }

    @Test
    fun anExceptionIsToldInShort() {
        val error = IOException("no\nlink", IllegalStateException("closed")).apply {
            stackTrace = arrayOf(StackTraceElement("a.Port", "send", "Port.kt", 41))
            cause?.stackTrace = emptyArray()
        }
        val short = "IOException \"no / link\" at Port.kt:41, " +
            "caused by IllegalStateException \"closed\""
        val text = "send failed\n\n" + error.stackTraceToString()
        assertEquals("2026-05-09 14:03:27.081 E send failed: $short", line(text, error, Log.ERROR))
        // Timber hands on the trace alone when the caller gave no text.
        val alone = line(error.stackTraceToString(), error, Log.ERROR)
        assertEquals("2026-05-09 14:03:27.081 E $short", alone)
    }

    @Test
    fun anExceptionWithNoMessageAndACauseThatIsItselfEnds() {
        val a = IllegalStateException()
        val b = RuntimeException("b", a)
        a.initCause(b)
        val told = line("x", a)
        assertFalse("null" in told)
        assertEquals(3, Regex("caused by").findAll(told).count())
    }

    // The files.

    @Test
    fun aFullFileBecomesTheOlderOne() {
        val log = TwoFileLog(current, older, fullBytes = 20)
        repeat(3) { log.add("line $it") }
        assertEquals("line 0\nline 1\nline 2\n", current.readText())
        assertFalse(older.exists())
        log.add("line 3")
        assertEquals("line 0\nline 1\nline 2\n", older.readText())
        assertEquals("line 3\n", current.readText())
    }

    @Test
    fun onlyOneOlderFileIsKept() {
        val log = TwoFileLog(current, older, fullBytes = 1)
        repeat(4) { log.add("$it") }
        assertEquals("3\n", current.readText())
        assertEquals("2\n", older.readText())
        assertEquals(2, folder.root.list()?.size)
    }

    // The tree.

    private val waiting = ArrayDeque<Runnable>()

    private fun plant(writing: Executor = Executor { it.run() }) =
        Timber.plant(RideLogFile(folder.root, "app a.b, version 1.0.0 (55)", writing) { AT })

    private fun said(): List<String> = current.readLines().map { it.substring(TIME_LENGTH) }

    @Test
    fun theFirstLineSaysWhichAppAndEveryStartAddsOne() {
        plant()
        assertEquals(listOf("I app a.b, version 1.0.0 (55)"), said())
        Timber.uprootAll()
        plant()
        assertEquals(2, said().size)
    }

    @Test
    fun infoAndUpIsWrittenInOneLineEach() {
        plant()
        Timber.v("v")
        Timber.d("d")
        Timber.i("i %d", 1)
        Timber.tag("T").w("w")
        Timber.e(IOException("off"), "e")
        Timber.wtf("a")
        val lines = said().drop(1)
        assertEquals(listOf("I i 1", "W w"), lines.take(2))
        assertTrue(lines[2], lines[2].startsWith("E e: IOException \"off\" at RideLogTest.kt:"))
        assertEquals("A a", lines[3])
        assertEquals(4, lines.size)
    }

    @Test
    fun theCallerNeverTouchesTheFile() {
        plant { waiting.add(it) }
        Timber.i("later")
        assertFalse(current.exists())
        while (waiting.isNotEmpty()) waiting.removeFirst().run()
        assertEquals("I later", said().last())
    }

    @Test
    fun aDiskThatRefusesLosesTheEntryAndNothingElse() {
        assertTrue(current.mkdir())
        plant()
        Timber.i("lost")
        assertTrue(current.isDirectory)
    }

    private companion object {
        /** 2026-05-09 14:03:27.081 UTC. */
        const val AT = 1_778_335_407_081L

        /** The time and the space after it. */
        const val TIME_LENGTH = 24
    }
}
