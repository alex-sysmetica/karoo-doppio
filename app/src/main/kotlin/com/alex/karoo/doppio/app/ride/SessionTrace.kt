package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.CaptureTap
import com.alex.karoo.doppio.app.FieldTap
import com.alex.karoo.doppio.app.RingBell
import com.alex.karoo.doppio.app.TapTarget
import com.alex.karoo.doppio.app.core.catalogue.DeviceFieldIds
import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.Need
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Ground
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.TapIcon
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ViewInfo
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.FieldPlace
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.log.word
import java.util.concurrent.atomic.AtomicInteger

/** Why a [FieldSession] ended, for the debug log. */
enum class End {
    /** The Karoo stopped the view. */
    KAROO,

    /** `maxSendFailures` sends in a row threw. */
    SEND_FAILURES,

    /** An input flow failed. */
    INPUT,

    /** Its job ended, or never ran: its scope had ended. */
    JOB,

    /** One preview more than the registry keeps. */
    PREVIEW_CAP,

    /** The extension service stopped. */
    SERVICE,
}

/**
 * The lines one [FieldSession] writes to the debug log, through [RideLog.d]: its view, whether it
 * is on screen, each change of its readings, each new frame, each failure and its end.
 *
 * Every line has the session's number and its field, `s=17 slot=3` for a Blend and `s=17 special=2`
 * for a specialty field, whose cards are told one after the other: one field can stand on several
 * pages, and the Karoo can start a view before it stops the one it replaces.
 *
 * Only changes are written. A recording that starts while the session runs begins with the view,
 * the readings and the frame on screen, at the latest with the next resend, so it holds the
 * whole state of a field that is stuck too.
 *
 * A [PRIVATE] value is written as `private`, whatever it is: not its number, nor the room it
 * takes, nor that it changed, nor how many frames it made. Each would give the number away,
 * beside the time or another value. So the frame lines of a field that has one hold none of its
 * numbers. An auto-switch value is written by its own id, never by the side it is on, nor by the
 * state of that side: the moment it turns is the sunset, or a place on the route (KE-184). A value
 * of the sun is one word in every state, without data too: its stream changes what it says at the
 * sunset. Nor is the zone bar of a heart rate or a power written, nor that it moved: the zone
 * beside the number would tell the zone's limit (KE-206).
 *
 * [now] is the session's clock: a test's lines have its virtual time. Several threads call it:
 * the session's collector, its send loop, its stand-in and whoever closes it. It never throws:
 * the session draws a ride's field.
 */
class SessionTrace(
    private val log: RideLog,
    slot: FieldPlace,
    private val view: ViewInfo,
    private val cell: String,
    private val cellExact: Boolean,
    private val now: () -> Long,
) {
    private val who = "s=${numbers.incrementAndGet()} ${slot.logged}"

    /** The recording that has this session's state, 0 for none. */
    private var told = 0

    // The last inputs and the last frame, kept while nothing is recorded too: a new recording
    // begins with them.
    private var cards: List<FieldConfig>? = null
    private var readings: List<Reading?> = emptyList()
    private var visible = false
    private var drawn: Drawn? = null

    /** The field has, or had, a private value: how many frames went out stays unsaid. */
    private var hid = false

    // What the last lines said.
    private var shown: Boolean? = null
    private val said = HashMap<String, String>()
    private var frame: Frame? = null
    private var name: String? = null
    private val failures = HashMap<String, Int>()

    // The frame on its way: what it is doing, since when, and how long the steps before took.
    private var step: String? = null
    private var stepAt = 0L
    private var stuckTold = false
    private var waitMs = 0L
    private var planMs = 0L
    private var paintMs = 0L
    private var sendMs = 0L
    private var frames = 0

    /**
     * What a frame is made from, its private values hidden and its theme left out: a Karoo that
     * turns dark by itself does so at sunset. Two that are equal are one line.
     */
    private data class Frame(
        val content: FieldContent,
        val style: FieldStyle,
        val palette: PaletteSpec,
        val safe: Boolean,
        val tap: FieldTap?,
        val tapIcon: TapIcon?,
    )

    /** A frame that went out, as the session has it. */
    private class Drawn(
        val cards: List<FieldConfig>,
        val content: FieldContent,
        val style: FieldStyle,
        val palette: PaletteSpec,
        val safe: Boolean,
        val tap: FieldTap?,
        val plan: FieldPlan,
    )

    /**
     * The session has its view, or shows what it showed before: a recording that has begun since
     * gets its state.
     */
    @Synchronized
    fun still() = quietly { recording() }

    /** The first frame is late: the view shows its stand-in. */
    @Synchronized
    fun stoodIn() = quietly { if (recording()) log.d { "view.standin $who" } }

    /**
     * The [readings] as they came, a main and a second per card of [cards], and whether the view is
     * on screen. A Blend is one card.
     */
    @Synchronized
    fun inputs(cards: List<FieldConfig>, readings: List<Reading?>, visible: Boolean) = quietly {
        this.cards = cards
        this.readings = readings
        this.visible = visible
        hid = hid || cards.any(::hides)
        if (recording()) {
            tellInputs()
            val since = now() - stepAt
            if (step != null && since >= STUCK_MS && !stuckTold) {
                stuckTold = true
                log.d { "frame.stuck $who step=$step since=$since" }
            }
        }
    }

    /**
     * The field has a [PRIVATE] value now. Its frames are not counted either: a length of time
     * changes once a minute, and each second once it is under the hour.
     */
    val hides: Boolean
        @Synchronized get() = cards?.any(::hides) == true

    // A frame's way, step by step. The times are read while nothing is recorded too: they cost
    // less than asking.

    /** It waits for the plan lane, which every field and the app's previews share. */
    @Synchronized
    fun waits() = step("lane")

    /** The lane has it: it is planned. */
    @Synchronized
    fun plans() {
        waitMs = took()
        step("plan")
    }

    /** The plan is made, or has failed. */
    @Synchronized
    fun planned() {
        planMs = took()
        step = null
    }

    /**
     * The host paints it. For the first picture of a view the Karoo's answer to `view.header`
     * counts here too ([RideFieldHost]).
     */
    @Synchronized
    fun paints() = step("paint")

    /** The Karoo has it, and answers when it has taken it. */
    @Synchronized
    fun sends() {
        paintMs = took()
        step("send")
    }

    /** The Karoo took it, or the paint or the send threw. */
    @Synchronized
    fun answered(sent: Boolean) {
        sendMs = took()
        step = null
        if (sent) frames += 1
    }

    /**
     * A new frame has gone out. It is written when it looks different from the last one written,
     * with what changed. [cards] are what [content] was made from: after a failed assembly the ones
     * before.
     */
    @Synchronized
    fun drew(
        cards: List<FieldConfig>,
        content: FieldContent,
        style: FieldStyle,
        palette: PaletteSpec,
        safe: Boolean,
        tap: FieldTap?,
        plan: FieldPlan,
    ) = quietly {
        drawn = Drawn(cards, content, style, palette, safe, tap, plan)
        if (recording()) tellDrawn()
    }

    private fun tellDrawn() {
        val drawn = drawn ?: return
        val next = drawn.run {
            // The safe plan has no tap icon, and neither has a card.
            val tapIcon = cards.singleOrNull()?.let(TapMark::of).takeIf { !safe }
            val colours = palette.copy(theme = Theme.LIGHT)
            Frame(hidden(cards, content), style, colours, safe, tap, tapIcon)
        }
        val last = frame
        if (next == last) return
        frame = next
        val cards = drawn.cards
        // One fit per card drawn: the first alone where the row has no room.
        val fits = drawn.plan.cards.map { it.plan.fit }.ifEmpty { listOf(drawn.plan.fit) }
        val hides = cards.any(::hides)
        // How long the name is, and how large the values are, follows the length of their texts.
        val named = fits.joinToString(" | ") { it.name.replace('\n', '/') }.takeIf {
            cards.none { card -> card.main in SWITCHING } && (name == null || !hides && it != name)
        }
        if (named != null) name = named
        log.d {
            buildString {
                append("frame $who why=${why(next, last)} ")
                append(texts(next.content))
                if (hides) {
                    append(" fit=private")
                } else {
                    if (cards.any { it.second != null }) {
                        val seconds = fits.map { it.secondText?.let(::quoted) ?: "none" }
                        append(" drawn=${seconds.joinToString(" | ")}")
                    }
                    append(" fit=${fits.joinToString("|") { "${it.main}/${it.second}" }}")
                }
                if (named != null) append(" name=\"$named\"")
                if (next.safe) append(" safe=true")
                append(" tap=${word(next.tap)}")
                next.tapIcon?.let { append(" ${it.word}=${it.colour}") }
                // Where the field was taken to stand: on a page nothing is said.
                val ground = next.palette.ground
                if (ground != Ground.PAGE || (last?.palette?.ground ?: ground) != ground) {
                    append(" ground=$ground")
                }
                append(" lane=$waitMs plan=$planMs paint=$paintMs send=$sendMs")
            }
        }
    }

    /**
     * [what] failed with [error]. The first of its kind is written with its stack trace, then
     * only every [AGAIN]th: a paint that fails is tried at each change.
     */
    @Synchronized
    fun failed(what: String, error: Throwable) = quietly {
        if (recording()) {
            val count = failures.merge("$what $error", 1, Int::plus) ?: 1
            if (count == 1) {
                log.d { "frame.failed $who at=$what ${error.stackTraceToString()}" }
            } else if (count % AGAIN == 0) {
                log.d { "frame.failed $who at=$what n=$count $error" }
            }
        }
    }

    /** The session has ended. */
    @Synchronized
    fun ended(by: End) = quietly {
        if (recording()) log.d { "view.stop $who by=$by frames=${if (hid) HIDDEN else "$frames"}" }
    }

    /** Whether a recording runs, after a new one has got this session's state. */
    private fun recording(): Boolean {
        val number = log.recording
        if (number == 0) return false
        if (number != told) tellState()
        return true
    }

    private fun tellState() {
        told = log.recording
        shown = null
        said.clear()
        frame = null
        name = null
        failures.clear()
        log.d {
            "view.start $who view=${view.w}x${view.h} grid=${view.gridW}x${view.gridH} " +
                "text=${view.textSizeSp} align=${view.align} cards=${view.boundaries} " +
                "preview=${view.preview} cell=$cell exact=$cellExact"
        }
        tellInputs()
        tellDrawn()
    }

    /** What is new of the last inputs: on or off screen, and each reading. */
    private fun tellInputs() {
        val cards = cards ?: return
        if (visible != shown) {
            shown = visible
            log.d { "view.visible $who $visible" }
        }
        cards.forEachIndexed { i, card ->
            // As the record's keys are named: main and second, then main2 and second2.
            val n = if (i == 0) "" else "${i + 1}"
            reading("main$n", card.main, readings.getOrNull(2 * i))
            reading("second$n", card.second, readings.getOrNull(2 * i + 1))
        }
    }

    private inline fun quietly(block: () -> Unit) {
        try {
            block()
        } catch (_: Throwable) {
            // A line is lost, never a field.
        }
    }

    private fun step(what: String) {
        step = what
        stepAt = now()
        stuckTold = false
    }

    private fun took(): Long = now() - stepAt

    /** Writes [id]'s reading when it is not what the last line of its [role] said. */
    private fun reading(role: String, id: ValueId?, reading: Reading?) {
        val apart = wordApart(id, reading)
        val state = "${id?.value ?: "-"} ${apart ?: state(reading)}"
        if (said.put(role, state) != state) {
            // The raw number once, when a value begins: its unit is the Karoo's word against ours.
            log.d { "reading $who $role=$state${if (apart == null) raw(id, reading) else ""}" }
        }
    }

    companion object {
        /** A step that lasts this long is written while it still lasts. */
        const val STUCK_MS = 2_000L

        /** A failure that comes again is written each so many times. */
        const val AGAIN = 50

        private val numbers = AtomicInteger()

        /**
         * The values that say where the ride was, or what the rider's body can do: all that the
         * sun, a route, a climb or a point of interest gives, the height above the sea, W/kg
         * (the weight, beside the power) and the zones (their limits, beside the value).
         */
        val PRIVATE: Set<ValueId> by lazy {
            val rows = ValueTableGen.rows.filter {
                it.needs == Need.GPS || it.needs == Need.ROUTE || it.format == FormatId.ZONE
            }
            rows.map { it.id }.toSet() + setOf(
                ValueIds.POWER_TO_WEIGHT,
                ValueIds.POWER_TO_WEIGHT_LAP,
                ValueIds.POWER_TO_WEIGHT_LAST_LAP,
                ValueIds.PRESSURE_ELEVATION_CORRECTION,
                ValueIds.MIN_ELEVATION_LAP,
                ValueIds.MAX_ELEVATION_LAP,
                ValueIds.AVERAGE_ELEVATION_LAP,
                ValueIds.CLIMB_NUMBER,
            )
        }

        /** The values that are 0 while their stream is idle. */
        private val REST_AT_ZERO: Set<ValueId> by lazy {
            ValueTableGen.rows.filter { it.restsAtZero }.map { it.id }.toSet()
        }

        /** The values the sun gives. */
        private val SUN: Set<ValueId> by lazy {
            ValueTableGen.rows.filter { it.needs == Need.GPS }.map { it.id }.toSet()
        }

        /**
         * The types of the sun's streams, with the keys of their points. They change what they send
         * at a sunset and at a sunrise, and the time of one says where the ride is.
         */
        val SUN_STREAMS: Map<String, Set<String>> by lazy {
            ValueTableGen.rows.filter { it.id in SUN }
                .mapNotNull { it.source as? SourceDef.Stream }
                .associate { it.typeId to setOf(it.fieldId, DeviceFieldIds.SUN_TYPE) }
        }

        /** The auto-switch values: their name and icon tell the side. */
        private val SWITCHING: Set<ValueId> by lazy {
            ValueTableGen.rows.filter { it.auto }.map { it.id }.toSet()
        }

        /**
         * Whether the field has a private value, and so writes none of its numbers. One beside it
         * would tell of it: two durations share a unit (KE-153), and the frame of a new zone holds
         * the next number back, so the time of that number's line would say when the zone changed
         * (KE-206).
         */
        private fun hides(cfg: FieldConfig): Boolean = cfg.main in PRIVATE || cfg.second in PRIVATE

        /** What stands for a [PRIVATE] value. */
        private const val HIDDEN = "private"

        /**
         * [content] with one word for each number of a field that [hides] one, and without the name
         * and the icon of a value that switches. No data stays what it is, but for a value of the
         * sun.
         */
        private fun hidden(cards: List<FieldConfig>, content: FieldContent): FieldContent {
            val hides = cards.any(::hides)
            return when (content) {
                is FieldContent.Unset -> content
                is FieldContent.Values -> hidden(cards.first(), content, hides)
                is FieldContent.Cards -> content.copy(
                    cards = cards.zip(content.cards) { cfg, card ->
                        card?.let { hidden(cfg, it, hides) }
                    },
                )
            }
        }

        private fun hidden(
            cfg: FieldConfig,
            content: FieldContent.Values,
            hides: Boolean,
        ): FieldContent.Values {
            val switches = cfg.main in SWITCHING
            val second = content.second?.let {
                if (cfg.second in SUN) {
                    Second.Text(HIDDEN, icon = null, live = true)
                } else {
                    hidden(it, hides)
                }
            }
            return content.copy(
                name = if (switches) FieldName(HIDDEN, emptyList()) else content.name,
                icons = if (switches) emptyList() else content.icons,
                main = if (cfg.main in SUN) {
                    MainText.Text(HIDDEN, live = true)
                } else {
                    hidden(content.main, hides)
                },
                second = if (cfg.second in SWITCHING) second?.let(::plain) else second,
                // The texts the name was picked with: no part of what the field shows.
                nameProbe = null,
                bar = null,
            )
        }

        /** [second] without its icon. */
        private fun plain(second: Second): Second = when (second) {
            is Second.Text -> second.copy(icon = null)
            is Second.Zone -> second.copy(icon = null)
            is Second.Missing -> second.copy(icon = null)
            is Second.Held -> Second.Held(plain(second.last))
        }

        private fun hidden(main: MainText, hides: Boolean): MainText =
            if (main is MainText.Text && hides) main.copy(text = HIDDEN) else main

        private fun hidden(second: Second, hides: Boolean): Second = when (second) {
            is Second.Text -> if (hides) second.copy(text = HIDDEN) else second
            is Second.Zone -> Second.Text(HIDDEN, second.icon, second.live)
            is Second.Missing -> second
            is Second.Held -> Second.Held(hidden(second.last, hides))
        }

        /**
         * The word for a [reading] whose state says the wrong thing, written without a raw number.
         * A 0 of a value that rests there can be Doppio's own. An auto-switch value can turn from
         * a live side to a kept one, and the change would tell the moment. So would each change of
         * a value of the sun.
         */
        private fun wordApart(id: ValueId?, reading: Reading?): String? = when {
            reading != null && id in SUN -> HIDDEN
            id in REST_AT_ZERO && reading == Reading.Live(0.0) -> "Zero"
            id in SWITCHING && (reading is Reading.Live || reading is Reading.Held) -> "Number"
            else -> null
        }

        /** [reading] without its number, with its reason. */
        internal fun state(reading: Reading?): String = when (reading) {
            null -> "-"
            is Reading.Live -> "Live"
            is Reading.Held -> "Held(${state(reading.now)})"
            Reading.Searching -> "Searching"
            Reading.NoSensor -> "NoSensor"
            is Reading.NoData -> "NoData(${reading.why})"
            is Reading.Stopped -> "Stopped(${state(reading.now)})"
        }

        private fun raw(id: ValueId?, reading: Reading?): String = when {
            reading !is Reading.Live -> ""
            id in PRIVATE -> " raw=$HIDDEN"
            reading.extra == null -> " raw=${reading.value}"
            else -> " raw=${reading.value} of ${reading.extra}"
        }

        /** What a tap on the field does, in one word: the page it opens, the bell, a capture, or nothing. */
        private fun word(tap: FieldTap?): String = when (tap) {
            is TapTarget -> tap.link.name
            is RingBell -> "BELL volume=${tap.volume}"
            is CaptureTap -> tap.request.run { "$kind seconds=$seconds beep=$beep" }
            null -> "-"
        }

        /** What changed from [last] to [next]. */
        private fun why(next: Frame, last: Frame?): String {
            if (last == null) return "first"
            return listOfNotNull(
                "content".takeIf { next.content != last.content },
                "style".takeIf { next.style != last.style },
                "palette".takeIf { next.palette != last.palette },
                "safe".takeIf { next.safe != last.safe },
                "tap".takeIf { next.tap != last.tap },
                (next.tapIcon ?: last.tapIcon)?.word.takeIf { next.tapIcon != last.tapIcon },
            ).joinToString("+")
        }

        /** The texts of a frame whose private values are [hidden]. */
        private fun texts(content: FieldContent): String = when (content) {
            is FieldContent.Unset -> "unset"
            is FieldContent.Values -> {
                val second = content.second?.let { " second=${text(it)}" }.orEmpty()
                "main=${text(content.main)}$second"
            }
            is FieldContent.Cards ->
                content.cards.joinToString(" | ") { card -> card?.let(::texts) ?: "empty" }
        }

        private fun text(main: MainText): String = when (main) {
            is MainText.Text -> quoted(main.text)
            MainText.Dashes -> "--"
            is MainText.Words -> "words${quoted(main.text)}"
        }

        private fun text(second: Second): String = when (second) {
            is Second.Text -> quoted(second.text)
            is Second.Zone -> HIDDEN
            is Second.Missing -> "--"
            is Second.Held -> "held ${text(second.last)}"
        }

        private fun quoted(text: String): String = if (text == HIDDEN) text else "\"$text\""
    }
}
