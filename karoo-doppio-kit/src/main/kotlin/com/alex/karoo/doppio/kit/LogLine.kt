package com.alex.karoo.doppio.kit

import android.util.Log
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * One entry of a log as one line of text: `2026-05-09 14:03:27.081 I cells ready`.
 *
 * Whatever an entry holds, it stays one line: breaks in it become ` / `, and an exception is its
 * type, its message and where it was thrown, then the same for each cause.
 */
object LogLine {
    /** Enough causes to find the real one; also the end of a chain that runs in a circle. */
    private const val MOST_CAUSES = 4

    private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT)
    private val BREAK = Regex("\\s*[\\r\\n]+\\s*")

    /**
     * [text] as Timber hands it on, so with the whole stack trace of [error] at its end when
     * there is one; the trace is cut off and told in short.
     */
    fun of(atMs: Long, zone: ZoneId, priority: Int, text: String, error: Throwable?): String {
        val time = STAMP.format(Instant.ofEpochMilli(atMs).atZone(zone))
        val said = if (error == null) text else text.substringBefore(error.stackTraceToString())
        val parts = listOf(said.trim(), error?.let(::inShort).orEmpty())
        val entry = parts.filter { it.isNotEmpty() }.joinToString(": ")
        return "$time ${level(priority)} ${entry.replace(BREAK, " / ")}"
    }

    private fun level(priority: Int): Char = when (priority) {
        Log.VERBOSE -> 'V'
        Log.DEBUG -> 'D'
        Log.INFO -> 'I'
        Log.WARN -> 'W'
        Log.ERROR -> 'E'
        else -> 'A'
    }

    private fun inShort(error: Throwable): String =
        generateSequence(error) { it.cause }.take(MOST_CAUSES).joinToString(", caused by ") { e ->
            val place = e.stackTrace.firstOrNull()?.let { " at ${it.fileName}:${it.lineNumber}" }
            val message = e.message?.let { " \"$it\"" }
            e.javaClass.name.substringAfterLast('.') + message.orEmpty() + place.orEmpty()
        }
}
