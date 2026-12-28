package com.alex.karoo.doppio.app.ride

import android.content.Context
import com.alex.karoo.doppio.app.core.model.FieldPlace
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.log.DebugLog
import com.alex.karoo.doppio.kit.RideLogFile
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import timber.log.Timber

/**
 * The ride log over the ride kit's [RideLogFile], `files/ridelog.txt`, in every build type. It
 * plants that log once, here: the graph that builds it lives as long as the process, and a second
 * one would write every line twice.
 *
 * The counts live in [RideCounts], which takes no `Context`. Every [COUNTERS_EVERY_MS] its own
 * timer writes one `I counters …` line per slot whose counts changed.
 *
 * [d] goes to [debug] straight, never through Timber: the ride log is always on, and the detail
 * is the debug log's alone. The other lines reach [debug] through its own Timber tree.
 */
class FileRideLog(context: Context, private val debug: DebugLog) : RideLog {
    private val counts = RideCounts()

    init {
        Timber.plant(RideLogFile(context.applicationContext))
        Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "ridelog-counters").apply { isDaemon = true }
        }.scheduleWithFixedDelay(
            { counts.lines().forEach(::i) },
            COUNTERS_EVERY_MS,
            COUNTERS_EVERY_MS,
            TimeUnit.MILLISECONDS,
        )
    }

    override fun i(msg: String) = Timber.i(msg)

    override fun w(msg: String) = Timber.w(msg)

    override fun e(msg: String, t: Throwable?) = if (t == null) Timber.e(msg) else Timber.e(t, msg)

    override fun d(msg: () -> String) = debug.d(msg)

    override val recording: Int get() = debug.recording

    override fun count(slot: FieldPlace?, c: Counter) = counts.count(slot, c)

    private companion object {
        const val COUNTERS_EVERY_MS = 60_000L
    }
}

/** A field in a log line: `slot=3` for Blend 3, `special=2` for specialty field 2. */
internal val FieldPlace?.logged: String
    get() = when (this) {
        null -> "slot=-"
        is Slot -> "slot=$n"
        is SpecialSlot -> "special=$n"
    }

/**
 * The counts of a ride log, per field and [Counter], with no `Context`. `null` is the field of a
 * count that belongs to none. Any thread.
 */
class RideCounts {
    private val totals = HashMap<FieldPlace?, IntArray>()
    private val changed = HashSet<FieldPlace?>()

    @Synchronized
    fun count(slot: FieldPlace?, c: Counter) {
        totals.getOrPut(slot) { IntArray(Counter.entries.size) }[c.ordinal]++
        changed += slot
    }

    /**
     * One line per field whose counts changed since the last call, its totals so far:
     * `counters slot=<n or -> <NAME>=<total> …`, the counters that are not zero, in [Counter]
     * order. The Blends in their order, then the specialty fields, the counts of no field last.
     */
    @Synchronized
    fun lines(): List<String> {
        val slots = changed.sortedWith(
            compareBy({ if (it == null) 2 else if (it is SpecialSlot) 1 else 0 }, { it?.n }),
        )
        changed.clear()
        return slots.map { slot ->
            val row = totals.getValue(slot)
            val parts = Counter.entries.filter { row[it.ordinal] > 0 }
                .joinToString(" ") { "${it.name}=${row[it.ordinal]}" }
            "counters ${slot.logged} $parts"
        }
    }
}
