package com.alex.karoo.doppio.app.log

import android.util.Log
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingDeque
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import timber.log.Timber

/**
 * The debug log: what Doppio does in detail, written to [files] while the rider records it
 * (`AppSettings.debugLogs`). It holds the lines of [d], and through [tree] every line that
 * Doppio, the ride kit and the Karoo's SDK write with Timber.
 *
 * Any thread may call it. A call only puts a line into a queue, and one thread of its own writes
 * them. **It never throws and never waits**: a field's session, a call the Karoo waits for and
 * the app's main thread all write here, and a failure of the log must not reach them.
 *
 * - The switch is stored, so it is not known in the first moments of a process. Lines are kept
 *   until [set] says what it is, so a start is recorded from its first line.
 * - While it is off, nothing is kept, no thread runs and no file is read or written.
 * - At most [MAX_WAITING] lines wait. More are dropped, and the log says how many.
 *
 * [opening] gives the lines a recording begins with; it gets the folder of the files. It runs on
 * the log's thread, as do the parts of [files]. [stored] reads the switch itself, for a crash
 * that comes before anyone called [set]: only then is it asked.
 */
class DebugLog(
    private val files: LogFiles,
    private val opening: (File?) -> List<String> = { emptyList() },
    private val now: () -> LocalDateTime = LocalDateTime::now,
    private val stored: () -> Boolean = { false },
) {
    private sealed interface Entry {
        /** [recording]: the one it belongs to. */
        class Line(
            val recording: Int,
            val time: LocalDateTime,
            val level: Char,
            val text: String,
        ) : Entry

        class On(val recording: Int) : Entry

        data object Off : Entry

        class Flush(val done: CountDownLatch) : Entry
    }

    private val queue = LinkedBlockingDeque<Entry>()
    private val waiting = AtomicInteger()
    private val dropped = AtomicInteger()

    /**
     * 0 while nothing is recorded, else the number of the recording in this process: it rises
     * each time the switch goes on. Not known yet counts as the first.
     */
    @Volatile
    var recording = FIRST
        private set

    // Guarded by this.
    private var known: Boolean? = null
    private var last = FIRST

    @Volatile private var writer: Thread? = null

    /** The writer's own: the recording it writes, 0 for none. */
    private var active = 0

    /** Takes every Timber line of the process while something is recorded. Plant it once. */
    val tree: Timber.Tree = object : Timber.Tree() {
        override fun isLoggable(tag: String?, priority: Int): Boolean = recording != 0

        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
            val level = when {
                priority >= Log.ERROR -> 'E'
                priority == Log.WARN -> 'W'
                priority == Log.INFO -> 'I'
                else -> 'D'
            }
            safely { offer(level, message) }
        }
    }

    /** One line of detail. [msg] runs only while something is recorded. */
    fun d(msg: () -> String) {
        if (recording == 0) return
        safely {
            val text = try {
                msg()
            } catch (t: Throwable) {
                "log.failed ${t.javaClass.name}"
            }
            offer('D', text)
        }
    }

    /**
     * The switch is [on]. Each change to on begins a new recording in a new file; the files of
     * the ones before stay. The same answer twice does nothing.
     */
    @Synchronized
    fun set(on: Boolean) {
        if (known == on) return
        val start = known == null
        known = on
        when {
            on -> {
                if (!start) last += 1
                // The lines that waited for the switch belong to this recording: it goes first.
                if (start) queue.putFirst(Entry.On(last)) else queue.put(Entry.On(last))
                // Only now: a line of the new recording that came before its start would be lost.
                recording = last
                if (writer == null) {
                    writer = Thread(::write, "debug-log").apply {
                        isDaemon = true
                        start()
                    }
                }
            }
            writer == null -> {
                recording = 0
                queue.filterIsInstance<Entry.Flush>().forEach { it.done.countDown() }
                queue.clear()
                waiting.set(0)
            }
            else -> {
                recording = 0
                queue.put(Entry.Off)
            }
        }
    }

    /** Waits until every line so far is written, at most [ms]. For the last lines of a process. */
    fun flush(ms: Long = FLUSH_MS): Boolean {
        val done = CountDownLatch(1)
        queue.put(Entry.Flush(done))
        return done.await(ms, TimeUnit.MILLISECONDS)
    }

    /**
     * Writes the stack trace of a crash, then lets the handler that was there before do its work,
     * whatever happens here. Call it once per process.
     */
    fun catchCrashes() {
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                crashed(thread, error)
            } catch (_: Throwable) {
                // The process ends anyway: the handler below must run.
            } finally {
                before?.uncaughtException(thread, error)
            }
        }
    }

    internal fun crashed(thread: Thread, error: Throwable) {
        if (recording == 0) return
        // Nobody has told the switch yet, and in this process nobody will.
        if (writer == null) set(stored())
        val number = recording
        if (number == 0) return
        val text = "crash thread=${thread.name}\n${error.stackTraceToString()}"
        // Past the limit on purpose: this is the line the log is there for.
        waiting.incrementAndGet()
        queue.put(Entry.Line(number, now(), 'E', text))
        if (thread !== writer) flush()
    }

    private fun offer(level: Char, text: String) {
        val number = recording
        if (number == 0) return
        if (waiting.incrementAndGet() > MAX_WAITING) {
            waiting.decrementAndGet()
            dropped.incrementAndGet()
            return
        }
        queue.put(Entry.Line(number, now(), level, text))
    }

    private inline fun safely(block: () -> Unit) {
        try {
            block()
        } catch (_: Throwable) {
            // A log line is never worth a field, not even when memory runs out.
        }
    }

    // The writer's thread.

    private fun write() {
        while (true) {
            safely { writeBatch(batch()) }
        }
    }

    /** What waits, at most [BATCH_MS] of it: one write a second instead of one a line. */
    private fun batch(): List<Entry> {
        val batch = ArrayList<Entry>()
        val until = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(BATCH_MS)
        var entry: Entry? = queue.take()
        while (entry != null) {
            batch += entry
            if (entry !is Entry.Line || entry.level in URGENT) break
            entry = queue.poll(until - System.nanoTime(), TimeUnit.NANOSECONDS)
        }
        return batch
    }

    private fun writeBatch(batch: List<Entry>) {
        val text = StringBuilder()
        var sync = false
        for (entry in batch) {
            when (entry) {
                is Entry.Line -> {
                    waiting.decrementAndGet()
                    // One that a thread put in just after the switch went off.
                    if (entry.recording != active) continue
                    text.append(line(entry.time, entry.level, entry.text))
                    sync = sync || entry.level in URGENT
                }
                is Entry.On -> {
                    active = entry.recording
                    files.begin()
                    files.write(line(now(), 'S', "recording ${entry.recording} on"))
                    for (first in opened()) text.append(line(now(), 'S', first))
                }
                Entry.Off -> {
                    text.append(line(now(), 'S', "recording off"))
                    sync = true
                    files.write(text.toString(), sync = true)
                    text.clear()
                    active = 0
                }
                is Entry.Flush -> {
                    files.write(text.toString(), sync = true)
                    text.clear()
                    entry.done.countDown()
                }
            }
        }
        if (active == 0) return
        val lost = dropped.getAndSet(0)
        if (lost > 0) text.append(line(now(), 'W', "log.dropped lines=$lost"))
        files.write(text.toString(), sync)
    }

    /** The lines of [opening]: a recording goes on without them. */
    private fun opened(): List<String> = try {
        opening(files.folder)
    } catch (e: Exception) {
        listOf("opening failed: $e")
    }

    companion object {
        /** The lines that may wait for the writer. */
        const val MAX_WAITING = 2_000

        /** How long a line waits for others before it is written; a warning does not wait. */
        const val BATCH_MS = 1_000L

        private const val FLUSH_MS = 1_000L
        private const val FIRST = 1
        private const val MAX_LINES = 60
        private const val MAX_LINE = 2_000
        private val URGENT = setOf('W', 'E')
        private val TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")

        /**
         * One entry as text: the time, the [level] (S the log's own, D, I, W, E) and the text. The
         * further lines of a stack trace are indented; a long one is cut.
         */
        internal fun line(time: LocalDateTime, level: Char, text: String): String {
            val lines = text.trimEnd().lines()
            val shown = lines.take(MAX_LINES).map { it.take(MAX_LINE) }
            val more = if (lines.size > MAX_LINES) {
                "\n    … ${lines.size - MAX_LINES} more lines"
            } else {
                ""
            }
            return "${time.format(TIME)} $level ${shown.joinToString("\n    ")}$more\n"
        }
    }
}
