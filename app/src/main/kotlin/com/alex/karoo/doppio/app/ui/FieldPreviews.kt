package com.alex.karoo.doppio.app.ui

import android.os.SystemClock
import com.alex.karoo.doppio.app.core.field.Align
import com.alex.karoo.doppio.app.core.field.BarShot
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.ChipShot
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Shot
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.field.view.PreviewFrame
import com.alex.karoo.doppio.app.ride.RideLog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import timber.log.Timber

/**
 * The handle of a preview on its way: [cancel] drops it, and its callback never comes. A view
 * cancels it when it is given another element. Cancelling twice, or after the callback, does
 * nothing.
 */
fun interface Cancellable {
    fun cancel()
}

/**
 * Turns a shot into the frame the field element views draw. Every frame is planned on [lane]
 * with [engine], one at a time from a queue of their own ([PlanQueue]), so the ride's frames go
 * first; the answer comes back on the main thread. The last [CACHED_FRAMES] frames are kept.
 *
 * A field shot is planned as the app always draws it: on a card, right-aligned, with the shot's
 * own extra. Of a row of cards it can be one card alone ([FieldShot.card]). A plan that throws is
 * planned again with `safePlan`, and the ride log gets one line. A shot that cannot be planned at
 * all, a zone's example or a safe plan that throws, gets no answer and a line in the ride log: its
 * view keeps what it shows (KE-163). The debug log ([log]) gets a line for a frame that took
 * [SLOW_MS] or more.
 *
 * [request] is called on the main thread only, and the cache is used there only.
 * The engine is the lane's own: never the main thread's.
 */
class FieldPreviews(
    private val engine: FieldEngine,
    lane: CoroutineDispatcher,
    private val log: RideLog? = null,
) {
    /**
     * Whether a frame asked for from now on may get its line in the debug log. Not after the pages
     * turned dark or light (KE-176), until the rider does something: a turn may be the sunset, a
     * time the log leaves out.
     */
    var logs = true

    private val cache = PreviewCache<Shot, PreviewFrame>(CACHED_FRAMES)

    /** The cells the shots plan in, by key: used on the lane only. */
    private val cells = HashMap<String, Cell>()
    private val queue = PlanQueue(lane, Dispatchers.Main.immediate) { error ->
        Timber.w(error, "preview.failed")
    }

    /**
     * The frame of [shot], to [onReady] on the main thread: at once when it is kept, else once
     * the lane has planned it. An empty cup has no plan: its view draws it without asking.
     */
    fun request(shot: Shot, onReady: (PreviewFrame) -> Unit): Cancellable {
        require(shot !is FieldShot || shot.content != null) { "An empty cup has no plan" }
        cache[shot]?.let {
            onReady(it)
            return NOTHING
        }
        val asked = SystemClock.elapsedRealtime()
        val logged = logs
        return queue.ask(
            plan = {
                val began = SystemClock.elapsedRealtime()
                frameOf(shot).also { if (logged) slow(shot, asked, began) }
            },
            onReady = { frame ->
                cache[shot] = frame
                onReady(frame)
            },
        )
    }

    /**
     * Readies what every preview shares, on the lane: the preview cell, which each field shot
     * plans in, kept for every plan after. It knows no style, so it plans no shot.
     */
    fun warm() {
        queue.ask({ cellOf(PreviewCell.KEY) }) {}
    }

    /** The screens are gone: the previews still waiting are not planned, and no answer comes. */
    fun close() = queue.close()

    /** A slow frame: how long it waited for its turn from [asked], and how long it took. */
    private fun slow(shot: Shot, asked: Long, began: Long) {
        val done = SystemClock.elapsedRealtime()
        if (done - asked < SLOW_MS) return
        log?.d {
            val what = when (shot) {
                is FieldShot -> "cell=${shot.cellKey} ${shot.style}"
                is ChipShot -> "chip"
                is BarShot -> "bar"
            }
            "preview.slow lane=${began - asked} plan=${done - began} $what"
        }
    }

    private fun frameOf(shot: Shot): PreviewFrame = when (shot) {
        is FieldShot -> PreviewFrame(fieldPlan(shot), paletteOf(shot.palette))
        is ChipShot -> PreviewFrame(
            engine.zoneChip(shot.zone, shot.sizePx),
            paletteOf(shot.palette),
        )
        is BarShot -> PreviewFrame(engine.zoneBar(shot), paletteOf(shot.palette))
    }

    private fun fieldPlan(shot: FieldShot): FieldPlan {
        val content = requireNotNull(shot.content) { "An empty cup has no plan" }
        val env = FieldEnv(cardsOff = false, align = Align.RIGHT, extra = shot.extra)
        val spec = FieldSpec(cellOf(shot.cellKey), content, shot.style, env, shot.tapIcon)
        val plan = SafePreview.plan(spec, engine::plan, engine::safePlan) { error ->
            Timber.w("preview.safe cell=%s error=%s", shot.cellKey, error)
        }
        return shot.card?.let { plan.cards.getOrNull(it)?.plan } ?: plan
    }

    /** The cell of [key], made once. On the lane only. */
    private fun cellOf(key: String): Cell = cells.getOrPut(key) { engine.cell(key) }

    private fun paletteOf(spec: PaletteSpec): FieldPalette =
        FieldPalette.of(spec, ColourTableGen, FieldTokensGen)

    internal companion object {
        /**
         * Two fields of one page on a ride through the zones, 176 frames each, and the stills
         * beside them: with less room each frame would be planned again on every round.
         */
        const val CACHED_FRAMES = 400

        /** From the request to the plan, in ms: three frames of the screen. */
        private const val SLOW_MS = 50L

        /** The handle of an answer that came at once. */
        private val NOTHING = Cancellable { }
    }
}

/**
 * The plan of a preview that never fails: [plan], else [safe] of the same spec, with one call
 * of [log]. Plain Kotlin, so a JVM test reaches it.
 */
internal object SafePreview {
    fun <S, P> plan(spec: S, plan: (S) -> P, safe: (S) -> P, log: (Throwable) -> Unit): P = try {
        plan(spec)
    } catch (e: Exception) {
        log(e)
        safe(spec)
    }
}

/**
 * The last [size] entries by use: a get counts as a use, the oldest goes when one more is put.
 * Not thread-safe. Plain Kotlin, so a JVM test reaches it.
 */
internal class PreviewCache<K, V>(private val size: Int) {
    private val map = object : LinkedHashMap<K, V>(INITIAL, LOAD, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean =
            this.size > this@PreviewCache.size
    }

    operator fun get(key: K): V? = map[key]

    operator fun set(key: K, value: V) {
        map[key] = value
    }

    val count: Int get() = map.size

    private companion object {
        const val INITIAL = 16
        const val LOAD = 0.75f
    }
}
