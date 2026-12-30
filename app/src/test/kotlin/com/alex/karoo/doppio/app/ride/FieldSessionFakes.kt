package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.Ground
import com.alex.karoo.doppio.app.core.field.RowInk
import com.alex.karoo.doppio.app.core.field.RowProbe
import com.alex.karoo.doppio.app.core.field.RowSpan
import com.alex.karoo.doppio.app.core.field.TextBox
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.model.FieldPlace
import com.alex.karoo.doppio.app.core.model.Slot
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

// The fakes of FieldSessionTest: a sink that records and can throw, the three sources, a ride
// log that records, and the failing seams.

/**
 * A [FrameSink] that records each frame that went out and each stamp, with the time of [clock].
 * [throwBefore] makes the next sends throw before the stamp (a paint failure), [throwAfter]
 * after it (a send failure). [paintMs] and [sendMs]: how long each takes. [standIns] has each
 * stand-in that was shown, whatever came before it: that none comes late is the session's part.
 * [standInMs]: how long its paint takes. [throwStandIn] fails it.
 */
class FakeSink(private val clock: () -> Long) : FrameSink {
    val frames = mutableListOf<Sent>()
    val stamps = mutableListOf<Long>()
    val standIns = mutableListOf<Sent>()
    var throwBefore = 0
    var throwAfter = 0
    var throwStandIn = false
    var paintMs = 0L
    var sendMs = 0L
    var standInMs = 0L

    class Sent(val at: Long, val frame: FieldFrame)

    override suspend fun send(frame: FieldFrame, stamp: () -> Unit) {
        if (throwBefore > 0) {
            throwBefore--
            throw IllegalStateException("paint failed")
        }
        delay(paintMs)
        stamp()
        stamps += clock()
        delay(sendMs)
        if (throwAfter > 0) {
            throwAfter--
            throw IllegalStateException("binder failed")
        }
        frames += Sent(clock(), frame)
    }

    override suspend fun standIn(stamp: () -> Unit, frame: suspend () -> FieldFrame?) {
        val made = frame() ?: return
        if (throwStandIn) throw IllegalStateException("stand-in failed")
        delay(standInMs)
        stamp()
        standIns += Sent(clock(), made)
    }

    val times: List<Long> get() = frames.map { it.at }

    val last: FieldFrame get() = frames.last().frame
}

/** A plan lane that is [busy] with the plans of other fields: it takes this one's up after them. */
class BusyLane(private val lane: CoroutineDispatcher) : CoroutineDispatcher() {
    private val waiting = mutableListOf<Pair<CoroutineContext, Runnable>>()

    var busy = false
        set(value) {
            field = value
            if (value) return
            waiting.forEach { (context, block) -> lane.dispatch(context, block) }
            waiting.clear()
        }

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        if (busy) waiting += context to block else lane.dispatch(context, block)
    }
}

class FakeTheme : ThemeSource {
    override val theme = MutableStateFlow(Theme.LIGHT)

    override fun reread(): Theme = theme.value
}

/** On screen while [shown] is true, with [ground] behind it. [left]: how often it was left. */
class FakePlace : PlacedView {
    val shown = MutableStateFlow(true)
    val ground = MutableStateFlow(Ground.PAGE)

    override val spot: Flow<Spot> = combine(shown, ground, ::Spot)

    var left = 0
        private set

    override fun leave() {
        left++
    }
}

class FakeDisplay : DisplaySource {
    override val on = MutableStateFlow(true)
}

/** [tell] says that the zone or the clock setting changed, as Android does. */
class FakeLocale : LocaleSource {
    override val system = MutableStateFlow("en-US")
    override val timeChanges = MutableStateFlow(0)
    var is24 = true
    var timeZone: ZoneId = ZoneOffset.UTC

    override fun clock24h(): Boolean = is24

    override fun zone(): ZoneId = timeZone

    fun tell() {
        timeChanges.value++
    }
}

/**
 * A [RideLog] that keeps its lines, each with its level letter, and its counts. The lines of the
 * debug log go to [details] while [recording] is not 0; with [badDetail] each one throws, as a
 * log that broke its own rule would.
 */
class RecordingLog : RideLog {
    val lines = mutableListOf<String>()
    val details = mutableListOf<String>()

    /** When each of the [details] was written, by [clock]. */
    val detailTimes = mutableListOf<Long>()
    var clock: () -> Long = { 0 }
    override var recording = 0
    var badDetail = false
    private val counts = HashMap<Pair<FieldPlace?, Counter>, Int>()

    @Synchronized override fun d(msg: () -> String) {
        if (recording == 0) return
        if (badDetail) throw IllegalStateException("log down")
        details += msg()
        detailTimes += clock()
    }

    @Synchronized override fun i(msg: String) {
        lines += "I $msg"
    }

    @Synchronized override fun w(msg: String) {
        lines += "W $msg"
    }

    @Synchronized override fun e(msg: String, t: Throwable?) {
        lines += "E $msg"
    }

    @Synchronized override fun count(slot: FieldPlace?, c: Counter) {
        counts.merge(slot to c, 1, Int::plus)
    }

    @Synchronized fun count(c: Counter, slot: FieldPlace? = Slot(1)): Int = counts[slot to c] ?: 0
}

/**
 * The recorded measurements, or a failure on demand: then every plan fails. The unset tile's tap
 * hints, whole or in part, measure half their size a letter: a stand-in from KE-119, when the
 * hint was younger than the recording. Since KE-123 the recording holds it: one line at the
 * words' size in every cell of the Karoo.
 */
class FailingMetrics(private val inner: FieldMetrics) : FieldMetrics {
    var fail = false

    override val id: String get() = inner.id
    override val standIn: Boolean get() = inner.standIn

    override fun text(face: Face, sizePx: Double, text: String): TextBox =
        check().run {
            val hint = text.length > 1 && TAP_HINTS.any { text in it }
            if (hint) half(text, sizePx) else inner.text(face, sizePx, text)
        }

    override fun rows(probe: RowProbe): RowSpan = check().run { inner.rows(probe) }

    override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> =
        check().run { inner.glyphRows(face, sizePx, ch) }

    private fun check() {
        if (fail) throw IllegalStateException("metrics down")
    }

    private fun half(text: String, sizePx: Double): TextBox {
        val w = text.length * sizePx / 2
        return TextBox(w, inkLeft = 0.0, inkRight = w, ascent = sizePx * 0.7, descent = 0.0)
    }

    private companion object {
        val TAP_HINTS = listOf("Tap to set it up", "Tap to set up")
    }
}

/** The real catalogue, or a failure on demand: then every assembly fails. */
class FailingCatalogue(private val inner: Catalogue) : Catalogue by inner {
    var fail = false

    override fun byId(id: com.alex.karoo.doppio.app.core.model.ValueId) =
        if (fail) throw IllegalStateException("catalogue down") else inner.byId(id)
}
