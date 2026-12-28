package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.FieldTap
import com.alex.karoo.doppio.app.TapTargets
import com.alex.karoo.doppio.app.core.catalogue.UnitFamily
import com.alex.karoo.doppio.app.core.field.Align
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.CellResolver
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.TapIcon
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ViewInfo
import com.alex.karoo.doppio.app.core.field.WaitingPlan
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.core.model.known
import com.alex.karoo.doppio.app.core.model.withOwn
import com.alex.karoo.doppio.app.core.values.AssembleCtx
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.core.values.PairUnit
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.Why
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import com.alex.karoo.doppio.app.values.ShownReading
import com.alex.karoo.doppio.kit.Change
import com.alex.karoo.doppio.kit.NextSend
import com.alex.karoo.doppio.kit.SendRhythm
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The life of one placed cell: one session per `startView`. No Android type and no SDK type.
 *
 * It resolves the cell of [view], watches the Blend's record of [slot], the style, the app
 * settings, the two readings, the profile, the theme, the language and the page, assembles each
 * new snapshot at once and sends a frame through [sink] when its frame key changed, paced by its
 * own [SendRhythm]. Plans run on [SessionDeps.lane]; [sink] paints and sends on its own lane.
 *
 * [deps]' `page` is already bound to the session's data type id. [now] is the rhythm's clock,
 * one that never steps back. [onClose] runs once, when the session closes, whoever closes it.
 *
 * A first frame that is late has a stand-in: the Karoo's own name of the field and grey shapes
 * ([WaitingPlan]).
 *
 * A field never blanks: a failed assembly or plan falls back to the safe plan, a failed paint or
 * send keeps the last good frame, and only when nothing was sent yet and the safe plan fails too
 * does one transparent frame go out.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FieldSession(
    private val slot: Slot,
    private val view: ViewInfo,
    private val sink: FrameSink,
    private val deps: SessionDeps,
    private val now: () -> Long,
    private val onClose: (FieldSession) -> Unit,
) {
    private val closed = AtomicBoolean(false)

    @Volatile private var job: Job? = null

    /** The stand-in's: apart from [job], so it does not queue behind what makes that one late. */
    @Volatile private var standIn: Job? = null

    private val rhythm = with(deps.policies.pacing) { SendRhythm(minGapMs, idleMs, secondLagMs) }
    private val env = FieldEnv(cardsOff = !view.boundaries, align = view.align)
    private val resolved = CellResolver.resolve(view, CellTableGen)
    private val trace = SessionTrace(
        deps.log, slot.n, view, resolved.metrics.key, cellExact = resolved.exact, now,
    )

    /** Made on the lane by the first plan. */
    @Volatile private var cell: Cell? = null

    // Written by the collector, read by the send loop.
    @Volatile private var latest: Assembled? = null

    @Volatile private var lastGood: Good? = null

    /** How often the view was seen off screen. A change since the last frame is a hard change. */
    @Volatile private var hidden = 0

    /** The collector's: the unit a pair of durations is in, from one snapshot to the next. */
    private val unit = PairUnit()

    // The send loop's own state.
    private var sent: Assembled? = null
    private var hiddenAtSend = 0
    private var lastFrame: FieldFrame? = null
    private var anySent = false
    private var blankWritten = false
    private var failures = 0
    private var lastAccepted: Long? = null
    private val safeMessages = HashSet<String>()

    /** The Blend that waits for its first numbers, and since when. */
    private var waiting: Pair<FieldConfig, Long>? = null

    /** Starts the session in [scope]. A failure that nothing caught is logged, never thrown. */
    fun start(scope: CoroutineScope) {
        if (closed.get()) return
        // It goes over to the sink's lane at once: neither the caller nor the scope's threads,
        // which every field that opens now keeps busy, have a part in it.
        standIn = scope.launch(uncaught(deps.log), CoroutineStart.UNDISPATCHED) { standIn() }
        val started = scope.launch(uncaught(deps.log)) { run() }
        job = started
        // A scope that has ended never runs the job: the session closes, at once or when the
        // job ends without having closed it.
        started.invokeOnCompletion { close(End.JOB) }
        if (closed.get() || started.isCancelled) {
            started.cancel()
            standIn?.cancel()
            close(End.JOB)
        }
    }

    /**
     * Stops the loop and the collection. Safe twice, from any thread. [by]: who ends it, for the
     * debug log.
     */
    fun close(by: End = End.KAROO) {
        if (!closed.compareAndSet(false, true)) return
        trace.ended(by)
        job?.cancel()
        standIn?.cancel()
        onClose(this)
    }

    /**
     * A ride field that is on screen for `standInAfterMs` with no frame shows its name and grey
     * shapes until its first one comes (KE-198). A field on another page shows none: the Karoo
     * starts the fields of all pages at once, and their shapes would be in the way of the page on
     * screen. Until the Karoo has told which page is open, each field counts as on screen, as for
     * its frames ([RidePolicies.drawWhenPageUnknown]).
     *
     * Not a frame: neither the rhythm nor the SDK's gate counts it, and [deliver] cancels it. A
     * failure costs the stand-in and nothing else.
     */
    private suspend fun standIn() {
        if (view.preview) return
        try {
            sink.standIn(trace::stoodIn) {
                deps.page.visible(BOUND_TYPE_ID, view)
                    .mapLatest { on -> on.also { if (on) delay(deps.policies.standInAfterMs) } }
                    .first { it }
                waitingFrame()
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            trace.failed("standIn", t)
        }
    }

    /**
     * The Blend's name and shapes in its style as it is now, its own settings over that of all
     * Blends (KE-199). `null`: it has no values to wait for,
     * or one that this build does not know, and will be drawn as unset.
     */
    private fun waitingFrame(): FieldFrame? {
        val cfg = deps.config.field(slot).value
        if (cfg.isEmpty || !cfg.known(deps.catalogue)) return null
        val all = deps.config.style.value
        val look = all.withOwn(cfg.style)
        return FieldFrame(
            plan = WaitingPlan.of(
                resolved.metrics,
                FieldAssembler.style(look, deps.config.app.value, all = all),
                second = cfg.second != null,
                name = hostName(slot),
                metrics = deps.standInMetrics(),
                tokens = FieldTokensGen,
            ),
            palette = FieldPalette.of(
                FieldAssembler.palette(look, deps.theme.reread()), ColourTableGen, FieldTokensGen,
            ),
            description = "",
        )
    }

    private suspend fun run() {
        trace.still()
        writeCellLines()
        if (view.preview && deps.policies.preview == Preview.STILL) {
            stills()
            return
        }
        try {
            coroutineScope {
                val updates = Channel<Unit>(Channel.CONFLATED)
                launch {
                    inputs().collect { inputs ->
                        if (!inputs.visible) hidden++
                        // The Blend's own values: the side of an auto-switch one is not said.
                        trace.inputs(
                            inputs.cfg, inputs.main?.reading, inputs.second?.reading,
                            inputs.visible,
                        )
                        latest = assemble(inputs, sample = false)
                        updates.trySend(Unit)
                    }
                }
                loop(updates)
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            // An input flow failed: the cell keeps its last frame and the registry lets go.
            deps.log.e("ride.uncaught", t)
            close(End.INPUT)
        }
    }

    /** Step 1: the lines of a cell that is not exact, and of an alignment that is not designed. */
    private fun writeCellLines() {
        val note = resolved.note
        if (note != null || resolved.metrics.key in UNCHECKED) {
            deps.log.w("cell.approx ${note ?: exactNote()}")
            deps.log.count(slot, Counter.CELL_APPROX)
        }
        if (view.align != Align.RIGHT) {
            deps.log.w("view.align slot=${slot.n} align=${view.align} drawn=RIGHT")
        }
    }

    /** The note of an exact cell, in the form of `CellResolver`'s. */
    private fun exactNote(): String =
        "view=${view.w}x${view.h} grid=${view.gridW}x${view.gridH} " +
            "text=${view.textSizeSp} key=${resolved.metrics.key}"

    // Inputs and assembly.

    private class Ambient(
        val style: StyleSettings,
        val app: AppSettings,
        val profile: ProfileSnapshot?,
        val system: String,
    )

    private class Inputs(
        val cfg: FieldConfig,
        val ambient: Ambient,
        val main: ShownReading?,
        val second: ShownReading?,
        val visible: Boolean,
    ) {
        /** [cfg] with the side each auto-switch value is on: what the field is drawn as now. */
        val shown: FieldConfig =
            cfg.copy(main = main?.id ?: cfg.main, second = second?.id ?: cfg.second)
    }

    /**
     * The record, and with each record its two reading flows, the style, the app settings, the
     * profile, the theme, the language, the time zone and the clock setting, and the page. The
     * theme, the zone and the clock setting are triggers only: the assembly reads them again.
     */
    private fun inputs(): Flow<Inputs> {
        val ambient = ambient()
        val visible = deps.page.visible(BOUND_TYPE_ID, view)
        return deps.config.field(slot).flatMapLatest { cfg ->
            combine(ambient, reading(cfg.main), reading(cfg.second), visible) { a, m, s, v ->
                Inputs(cfg, a, m, s, v)
            }
        }
    }

    /** The style, the app settings, the profile, the language, and the triggers. */
    private fun ambient(): Flow<Ambient> = combine(
        deps.config.style,
        deps.config.app,
        deps.link.profile,
        deps.locale.system,
        combine(deps.theme.theme, deps.locale.timeChanges) { _, _ -> },
    ) { style, app, profile, system, _ -> Ambient(style, app, profile, system) }

    /** A value that is not configured has no flow: the assembler gets `null`. */
    private fun reading(id: ValueId?): Flow<ShownReading?> =
        if (id == null) flowOf(null) else deps.values.shown(id)

    /** What changes the frame hard when it changes. */
    private data class Facts(
        val cfg: FieldConfig,
        val style: StyleSettings,
        val app: AppSettings,
        val profile: ProfileSnapshot?,
        val theme: Theme,
        val system: String,
        val lang: Lang,
    )

    /**
     * Cell and env are the session's own, so the frame key is these three, whether the assembly
     * failed (then the safe plan draws the same content otherwise), and the tap: a changed On
     * tap sends the field again with its new tap (KE-38). So does its icon ([tapIcon], KE-167),
     * which the page editor's preview shows too, though it takes no tap.
     */
    private data class Key(
        val content: FieldContent,
        val style: FieldStyle,
        val palette: PaletteSpec,
        val failed: Boolean = false,
        val tap: FieldTap? = null,
        val tapIcon: TapIcon? = null,
    )

    /** The last content whose assembly did not fail, and the record it was made from. */
    private class Good(val cfg: FieldConfig, val content: FieldContent)

    private class Assembled(
        val key: Key,
        val facts: Facts,
        val mainKind: Any?,
        val secondKind: Any?,
        val visible: Boolean,
        val error: Throwable?,
        /** False while one of its values has not said anything yet. */
        val ready: Boolean = true,
        /** The record its content is of: not that of [facts] when the last good one stands in. */
        val of: FieldConfig = facts.cfg,
    ) {
        val content: FieldContent get() = key.content
        val style: FieldStyle get() = key.style
        val palette: PaletteSpec get() = key.palette
    }

    /**
     * One snapshot as content, style and palette. Pure and cheap, so each snapshot is assembled
     * at once. A failed assembly keeps the shape: its content is the last good one, else
     * `BLEND n` with `--`, and [Assembled.error] says the safe plan must draw it.
     */
    private fun assemble(inputs: Inputs, sample: Boolean): Assembled {
        val a = inputs.ambient
        val theme = deps.theme.reread()
        val lang = LangRule.field(a.app, a.system, deps.locale.zone().id)
        val names = deps.fieldNames(lang)
        // The Blend's own settings over the style of all Blends (KE-199).
        val look = a.style.withOwn(inputs.cfg.style)
        val style = FieldAssembler.style(look, a.app, all = a.style, detail = inputs.cfg.zoneDetail)
        val palette = FieldAssembler.palette(look, theme)
        val facts = Facts(inputs.cfg, a.style, a.app, a.profile, theme, a.system, lang)
        // By what is drawn: the placeholder opens its Blend (KE-119).
        fun tapOn(content: FieldContent): FieldTap? = TapTargets.of(
            inputs.cfg, slot, view.preview, unset = content is FieldContent.Unset,
            cell = resolved.metrics.key,
        )
        return try {
            val main = beforeProfile(inputs.main, a.profile)
            val second = beforeProfile(inputs.second, a.profile)
            val ctx = AssembleCtx(
                units = a.profile?.units ?: NO_PROFILE_UNITS,
                zones = a.profile?.zones ?: NO_PROFILE_ZONES,
                names = names,
                fieldStrings = deps.strings(lang),
                catalogue = deps.catalogue,
                app = a.app,
                clock24h = deps.policies.clock24h.on(deps.locale),
                zone = deps.locale.zone(),
            )
            val content = if (sample) {
                FieldAssembler.sample(slot, inputs.cfg, ctx)
            } else {
                FieldAssembler.content(slot, inputs.shown, main, second, ctx, view.preview, unit)
            }
            lastGood = Good(inputs.cfg, content)
            val key = Key(
                content, style, palette, tap = tapOn(content), tapIcon = TapMark.of(inputs.cfg),
            )
            Assembled(
                key, facts, kind(inputs.shown.main, main), kind(inputs.shown.second, second),
                inputs.visible, error = null, ready = main != NOT_YET && second != NOT_YET,
            )
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            val good = lastGood
            val content = good?.content ?: FieldContent.Values(
                name = FieldName(names.blend(slot.n), emptyList()),
                icons = emptyList(),
                main = MainText.Dashes,
                second = null,
            )
            val key = Key(content, style, palette, failed = true, tap = tapOn(content))
            Assembled(key, facts, FAILED, FAILED, inputs.visible, t, of = good?.cfg ?: inputs.cfg)
        }
    }

    /**
     * Before the Karoo has sent the profile, a value with a unit has no number yet: its units are
     * not known.
     */
    private fun beforeProfile(shown: ShownReading?, profile: ProfileSnapshot?): Reading? {
        val reading = shown?.reading
        if (profile != null || shown == null) return reading
        val unit = deps.catalogue.byId(shown.id)?.unit ?: return reading
        return if (unit == UnitFamily.NONE) reading else NOT_YET
    }

    /** An auto-switch value that turns to its other side is another kind too. */
    private fun kind(id: ValueId?, reading: Reading?): Any? = reading?.let { id to it::class }

    // The send loop.

    private suspend fun loop(updates: ReceiveChannel<Unit>) {
        while (!closed.get()) {
            val a = latest
            if (a == null || !a.visible) {
                waiting = null
                updates.receive()
                continue
            }
            val wait = firstWait(a)
            if (wait > 0) {
                withTimeoutOrNull(wait) { updates.receive() }
                continue
            }
            val seenHidden = hidden
            val change = changeOf(a, seenHidden)
            when (val next = rhythm.next(now(), change)) {
                NextSend.Now -> {
                    val sent = if (change == Change.NOTHING) resend() else sendLatest(a, seenHidden)
                    when (sent) {
                        // The rhythm was told of the send: it says when to try again.
                        Sent.SENT, Sent.FAILED_AFTER_STAMP -> Unit
                        // Nothing reached the SDK's gate: wait for a change or the idle mark.
                        Sent.NOT_STAMPED -> withTimeoutOrNull(deps.policies.pacing.idleMs) {
                            updates.receive()
                        }
                        null -> updates.receive()
                    }
                }
                is NextSend.After -> withTimeoutOrNull(next.ms) { updates.receive() }
                NextSend.OnChange -> updates.receive()
            }
        }
    }

    /**
     * How long [a] still waits for its numbers: a Blend that is not on the field yet, or whose
     * values were just changed. The field keeps what it shows meanwhile. The time runs from the
     * first look at that Blend, so a value that stays silent holds it up once.
     */
    private fun firstWait(a: Assembled): Long {
        val cfg = a.facts.cfg
        val shown = sent?.facts?.cfg
        if (a.ready || shown != null && shown.main == cfg.main && shown.second == cfg.second) {
            waiting = null
            return 0
        }
        val since = waiting?.takeIf { (of, _) -> of == cfg }?.second
            ?: now().also { waiting = cfg to it }
        return since + deps.policies.firstWaitMs - now()
    }

    /** What changed since the last frame that went out. */
    private fun changeOf(a: Assembled, seenHidden: Int): Change {
        val last = sent ?: return Change.LOOK
        if (seenHidden != hiddenAtSend) return Change.LOOK
        if (a.key == last.key) return Change.NOTHING
        val kinds = a.mainKind != last.mainKind || a.secondKind != last.secondKind
        if (a.facts != last.facts || kinds) return Change.LOOK
        return if (mainPart(a.content) != mainPart(last.content)) {
            Change.MAIN_VALUE
        } else {
            Change.SECOND_VALUE
        }
    }

    private fun mainPart(content: FieldContent): Any = when (content) {
        is FieldContent.Unset -> content
        is FieldContent.Values -> content.copy(second = null)
    }

    /** How a send ended. */
    private enum class Sent { SENT, FAILED_AFTER_STAMP, NOT_STAMPED }

    /** The idle resend: the last frame again, nothing planned. `null`: there is none. */
    private suspend fun resend(): Sent? {
        val frame = lastFrame ?: return null
        return deliver(frame).also { trace.still() }
    }

    /**
     * Plans [a], the latest content, and sends it. When the plan and the safe plan fail, the last
     * good frame stays; with none sent yet, one transparent frame goes out. The session tries
     * again at the next change: a blank is never what it settles on.
     */
    private suspend fun sendLatest(a: Assembled, seenHidden: Int): Sent {
        val frame = frameOf(a) ?: return if (anySent) Sent.NOT_STAMPED else deliver(blank())
        return deliver(frame).also {
            if (it == Sent.SENT) {
                sent = a
                hiddenAtSend = seenHidden
                drew(a, frame)
            }
        }
    }

    /**
     * Sends [frame] through the sink. A throw before the stamp is a paint failure: nothing went
     * out. A throw after it is a send failure: counted, and after `maxSendFailures` in a row the
     * session ends.
     */
    private suspend fun deliver(frame: FieldFrame): Sent {
        var stamped = false
        // The sink's lane is the frame's from here on.
        standIn?.cancel()
        trace.paints()
        try {
            sink.send(frame) {
                stamped = true
                trace.sends()
                stamp()
            }
            trace.answered(sent = true)
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            trace.answered(sent = false)
            trace.failed(if (stamped) "send" else "paint", t)
            if (stamped) {
                deps.log.count(slot, Counter.SEND_FAILED)
                failures++
                if (failures >= deps.policies.maxSendFailures) close(End.SEND_FAILURES)
                return Sent.FAILED_AFTER_STAMP
            }
            return Sent.NOT_STAMPED
        }
        failures = 0
        anySent = true
        lastFrame = frame
        if (!trace.hides) deps.log.count(slot, Counter.FRAME)
        return Sent.SENT
    }

    /**
     * Right before the binder call, as the SDK stamps its own gate. `TOO_SOON` by the SDK's rule:
     * less than its gate since the last stamp that was not itself too soon.
     */
    private fun stamp() {
        val t = now()
        rhythm.sent(t)
        val last = lastAccepted
        if (last != null && t - last < SDK_GATE_MS) {
            deps.log.count(slot, Counter.TOO_SOON)
        } else {
            lastAccepted = t
        }
    }

    /** [frame], drawn from [a], went out: the debug log gets it when it looks different. */
    private fun drew(a: Assembled, frame: FieldFrame) = trace.drew(
        a.of, a.content, a.style, a.palette, frame.safe, a.key.tap, frame.plan,
    )

    // Plans.

    private class Planned(val plan: FieldPlan, val safeBecause: Throwable?)

    /**
     * The frame of [a]: planned on the lane, the palette and the spoken text here. `null` when
     * the plan and the safe plan both failed.
     */
    private suspend fun frameOf(a: Assembled): FieldFrame? {
        trace.waits()
        val planned = withContext(deps.lane) {
            trace.plans()
            plan(a).also { trace.planned() }
        } ?: return null
        planned.safeBecause?.let { safeDrew(it, if (a.error != null) "assembly" else "plan") }
        return try {
            FieldFrame(
                plan = planned.plan,
                palette = FieldPalette.of(a.palette, ColourTableGen, FieldTokensGen),
                description = spoken(planned.plan, a.content),
                tap = a.key.tap,
                safe = planned.safeBecause != null,
            )
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            trace.failed("palette", t)
            null
        }
    }

    /** On the lane: the plan, else the safe plan of the same content. */
    private fun plan(a: Assembled): Planned? {
        val cell = cell ?: try {
            deps.engine.cell(resolved).also { cell = it }
        } catch (t: Throwable) {
            trace.failed("cell", t)
            return null
        }
        var failure = a.error
        if (failure == null) {
            try {
                val spec = FieldSpec(cell, a.content, a.style, env, a.key.tapIcon)
                return Planned(deps.engine.plan(spec), null)
            } catch (t: Throwable) {
                failure = t
            }
        }
        return try {
            Planned(deps.engine.safePlan(FieldSpec(cell, a.content, a.style, env)), failure)
        } catch (t: Throwable) {
            trace.failed("safePlan", t)
            null
        }
    }

    /** Failure rule 1: one line per distinct message. [failed]: what did, for the debug log. */
    private fun safeDrew(t: Throwable, failed: String) {
        deps.log.count(slot, Counter.SAFE_PLAN)
        trace.failed(failed, t)
        val message = t.toString()
        if (safeMessages.add(message)) deps.log.w("field.safe slot=${slot.n} $message")
    }

    /**
     * Failure rule 4: nothing was sent and the safe plan failed too. A plan of the cell's size
     * with no ops, so the cell is empty; it calls neither the engine nor the assembler.
     */
    private fun blank(): FieldFrame {
        if (!blankWritten) {
            blankWritten = true
            deps.log.e("field.blank slot=${slot.n}")
            deps.log.count(slot, Counter.BLANK)
        }
        return FieldFrame(
            plan = FieldPlan(view.w, view.h, emptyList(), FitInfo.NONE, headerBandPx = 0),
            palette = FieldPalette.of(BLANK_PALETTE, ColourTableGen, FieldTokensGen),
            description = "",
        )
    }

    // The preview.

    /**
     * A still frame of the Blend's samples, or the unset tile, and a new one each time its look
     * changes: the Blend's record, the style, the app settings, the profile, the theme or the
     * language. No readings, no page, no idle resend. The Karoo keeps a page editor's views
     * while the rider is away in Doppio and stops them when the editor closes (device check
     * KE-106), so the session lives until then: a colour picked meanwhile reaches the field.
     */
    private suspend fun stills() {
        var shown: Key? = null
        deps.config.field(slot)
            .combine(ambient()) { cfg, a -> Inputs(cfg, a, null, null, visible = true) }
            .collectLatest { inputs ->
                val a = assemble(inputs, sample = true)
                if (a.key == shown) {
                    // The switch of the debug log changes the settings and nothing here. No resend
                    // comes that would tell a new recording what stands: tell it once it runs.
                    delay(TELL_MS)
                    trace.still()
                    return@collectLatest
                }
                // The SDK drops a view closer than its gate to the last one: wait the gap out.
                // A change meanwhile cancels the wait, so a run of picks sends only the last.
                val next = rhythm.next(now(), Change.LOOK)
                if (next is NextSend.After) delay(next.ms)
                withContext(NonCancellable) {
                    val frame = frameOf(a)
                    // A blank stands in only once and marks nothing shown: the same look tries
                    // its plan again at its next emission.
                    if (frame == null) {
                        if (!anySent) deliver(blank())
                    } else if (deliver(frame) == Sent.SENT) {
                        shown = a.key
                        drew(a, frame)
                    }
                }
            }
    }

    private companion object {
        /** `BlendDataType` binds the page source to the data type id: it ignores this one. */
        const val BOUND_TYPE_ID = ""

        /** The SDK's own gate, in ms: it drops an update closer than this to the last one. */
        const val SDK_GATE_MS = 900L

        /** How long a still frame waits for a debug log that was just turned on. */
        const val TELL_MS = 1_000L

        /** Cells of the table that no Karoo has shown yet (S2). */
        val UNCHECKED = setOf("236x141", "474x125", "474x141", "474x167", "474x188")

        val NOT_YET = Reading.NoData(Why.NOT_YET)
        val NO_PROFILE_UNITS = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)
        val NO_PROFILE_ZONES = ZoneCounts(0, 0)

        /** The reading kind of a failed assembly. */
        val FAILED = Any()

        /** A plan with no ops paints nothing: any palette will do. The stored default's. */
        val BLANK_PALETTE = StyleSettings().let {
            PaletteSpec(
                Theme.LIGHT, it.colour, it.highlight, it.zoneColours, it.zoneTint, it.mainTone,
            )
        }
    }
}

/**
 * The spoken text of a frame: the name as drawn by [plan], its lines joined by a space, then the
 * shown texts as drawn, joined with ", ". For [content] with values: the main text and the second
 * value as the plan fitted it, none where it was dropped. For the unset tile: its hint lines.
 * Data: no new copy.
 */
internal fun spoken(plan: FieldPlan, content: FieldContent): String {
    val name = plan.fit.name.split('\n').filter { it.isNotBlank() }
    val shown = when (content) {
        is FieldContent.Values -> listOfNotNull(mainText(content.main), plan.fit.secondText)
        is FieldContent.Unset -> {
            val lines = plan.ops.filterIsInstance<DrawOp.Line>().map { it.text }.toMutableList()
            name.forEach { lines.remove(it) }
            listOf(lines.joinToString(" "))
        }
    }
    return (listOf(name.joinToString(" ")) + shown).filter { it.isNotEmpty() }.joinToString(", ")
}

/**
 * What the Karoo writes over a field until it has a picture: the display name of [slot]'s data
 * type (`host_blend_<n>`, English in every language) in capitals.
 */
internal fun hostName(slot: Slot): String = "BLEND ${slot.n}"

private fun mainText(main: MainText): String = when (main) {
    is MainText.Text -> main.text
    MainText.Dashes -> "--"
    is MainText.Words -> main.text
}
