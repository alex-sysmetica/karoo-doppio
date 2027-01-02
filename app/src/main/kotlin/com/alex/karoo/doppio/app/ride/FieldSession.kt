package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.DevMark
import com.alex.karoo.doppio.app.FieldTap
import com.alex.karoo.doppio.app.TapTargets
import com.alex.karoo.doppio.app.capture.CaptureState
import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.UnitFamily
import com.alex.karoo.doppio.app.core.field.Align
import com.alex.karoo.doppio.app.core.field.CaptureSigns
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.CellResolver
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.Ground
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.RowSign
import com.alex.karoo.doppio.app.core.field.TapIcon
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ViewInfo
import com.alex.karoo.doppio.app.core.field.WaitingPlan
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.FieldPlace
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.barOf
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.core.model.known
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.core.model.shown
import com.alex.karoo.doppio.app.core.model.withOwn
import com.alex.karoo.doppio.app.core.model.zoneKind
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
import com.alex.karoo.doppio.kit.PairRhythm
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The life of one placed cell: one session per `startView`. No Android type and no SDK type.
 *
 * It resolves the cell of [view], watches the record of [slot], a Blend's or a specialty field's,
 * the style, the app settings, the readings of its values, the profile, the theme, the language and
 * the place, assembles each new snapshot at once and sends a frame through [sink] when its frame
 * key changed, paced by its own [SendRhythm]. Plans run on [SessionDeps.lane]; [sink] paints and
 * sends on its own lane.
 *
 * [deps]' `place` is where the view stands, and the session leaves it when it closes. [now] is the
 * rhythm's clock, one that never steps back. [onClose] runs once, when the session closes, whoever
 * closes it.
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
    private val slot: FieldPlace,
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

    private val rhythm = with(deps.policies.pacing) {
        SendRhythm(minGapMs, idleMs, secondLagMs, idleStepMs)
    }
    private val env = FieldEnv(cardsOff = !view.boundaries, align = view.align)
    private val resolved = CellResolver.resolve(view, CellTableGen)
    private val trace = SessionTrace(
        deps.log, slot, view, resolved.metrics.key, cellExact = resolved.exact, now,
    )

    /** Made on the lane by the first plan. */
    @Volatile private var cell: Cell? = null

    // Written by the collector, read by the send loop.
    @Volatile private var latest: Assembled? = null

    @Volatile private var lastGood: Good? = null

    /** How often the view was seen off screen. A change since the last frame is a hard change. */
    @Volatile private var hidden = 0

    /** The collector's, one per card: the unit its pair of durations is in, kept from the last. */
    private val units = List(Specials.CARDS) { PairUnit() }

    // The send loop's own state.
    private var sent: Assembled? = null
    private var hiddenAtSend = 0
    private var lastFrame: FieldFrame? = null
    private var anySent = false
    private var blankWritten = false
    private var failures = 0
    private var lastAccepted: Long? = null
    private val safeMessages = HashSet<String>()

    /** The record that waits for its first numbers, and since when. */
    private var waiting: Pair<Record, Long>? = null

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
        deps.place.leave()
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
                val spot = deps.place.spot
                    .mapLatest { at ->
                        at.also { if (it.visible) delay(deps.policies.standInAfterMs) }
                    }
                    .first { it.visible }
                waitingFrame(spot.ground)
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            trace.failed("standIn", t)
        }
    }

    /**
     * The Blend's name and shapes in its style as it is now, its own settings over that of all
     * Blends (KE-199). `null`: it has no values to wait for, or one that this build does not know,
     * and will be drawn as unset. Nor has a specialty field shapes: the Karoo's own header stays
     * over it until its first frame (KE-201).
     */
    private fun waitingFrame(ground: Ground): FieldFrame? {
        val slot = slot as? Slot ?: return null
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
                FieldAssembler.palette(look, deps.theme.reread()).copy(ground = ground),
                ColourTableGen, FieldTokensGen,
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
                    var on: Inputs? = null
                    var heard: Inputs? = null
                    var pair = pairRhythm()
                    inputs().collectLatest { inputs ->
                        if (!inputs.visible) hidden++
                        // Before the first wait: a newer input ends this block there.
                        if (heard?.record != inputs.record || inputs.secondIsSilent()) {
                            pair = pairRhythm()
                        }
                        heard?.let { pair.hears(it, inputs) }
                        heard = inputs
                        // Two values that turn together come one after the other, and a frame
                        // between them would stand for a second (KE-210).
                        if (on?.turnsTo(inputs) == true) delay(TURN_MS)
                        // So do a number and its average, each second (KE-239).
                        pair.wait(now()).let { if (it > 0) delay(it) }
                        val inStep = pair.taken()
                        on = inputs
                        // The field's own values: the side of an auto-switch one is not said.
                        trace.inputs(
                            inputs.record.cards, inputs.readings.map { it?.reading },
                            inputs.visible,
                        )
                        latest = assemble(inputs, sample = false).also { it.inStep = inStep }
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

    private fun pairRhythm() = with(deps.policies.pacing) { PairRhythm(pairMs, pairMisses, beatMs) }

    /**
     * Tells which numbers of the field changed from [last] to [next]. Numbers alone: a value that
     * gets its first one or loses its sensor is drawn at once. Beside a second value without a
     * number the main one's still count: the resend goes in step with them.
     */
    private fun PairRhythm.hears(last: Inputs, next: Inputs) {
        val main = 2 * (next.pair ?: return)
        if (next.live(main) == null) return
        fun moved(i: Int) = last.live(i).let { it != null && it != next.live(i) }
        changed(
            now(), main = moved(main), second = next.live(main + 1) != null && moved(main + 1),
        )
    }

    /** Whether the pair has a second value, and that one has no number: nothing waits for it. */
    private fun Inputs.secondIsSilent(): Boolean {
        val second = 2 * (pair ?: return false) + 1
        return readings.getOrNull(second) != null && live(second) == null
    }

    private fun Inputs.live(i: Int) = readings.getOrNull(i)?.reading as? Reading.Live

    /** Step 1: the lines of a cell that is not exact, and of an alignment that is not designed. */
    private fun writeCellLines() {
        val note = resolved.note
        if (note != null || resolved.metrics.key in UNCHECKED) {
            deps.log.w("cell.approx ${note ?: exactNote()}")
            deps.log.count(slot, Counter.CELL_APPROX)
        }
        if (view.align != Align.RIGHT) {
            deps.log.w("view.align ${slot.logged} align=${view.align} drawn=RIGHT")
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

    /** The record of the field. [cards]: those it shows; a Blend is its own one card. */
    private sealed interface Record {
        val cards: List<FieldConfig>

        /** The settings of the style that are the field's own. */
        val style: StylePatch?

        /** The values it shows, a main and a second per card. */
        val values: List<ValueId?> get() = cards.flatMap { listOf(it.main, it.second) }

        data class OfBlend(val cfg: FieldConfig) : Record {
            override val cards = listOf(cfg)
            override val style get() = cfg.style
        }

        data class OfSpecial(val cfg: SpecialConfig) : Record {
            override val cards get() = cfg.shown
            override val style get() = cfg.style
        }
    }

    /**
     * [readings]: a main and a second per card of [record], in order. [pair]: the card whose two
     * values may go out in one frame ([pairOf]).
     */
    private class Inputs(
        val record: Record,
        val ambient: Ambient,
        val readings: List<ShownReading?>,
        val spot: Spot,
        val capture: CaptureState = CaptureState(),
        val pair: Int? = null,
    ) {
        val visible: Boolean get() = spot.visible

        /** The cards with the side each auto-switch value is on: what is drawn as now. */
        val shown: List<FieldConfig> = record.cards.mapIndexed { i, card ->
            card.copy(
                main = readings.getOrNull(2 * i)?.id ?: card.main,
                second = readings.getOrNull(2 * i + 1)?.id ?: card.second,
            )
        }

        /** Whether [next] is the same field with an auto-switch value on another side. */
        fun turnsTo(next: Inputs): Boolean = record == next.record && shown != next.shown
    }

    /**
     * The record, and with each record the reading flows of its values, the style, the app
     * settings, the profile, the theme, the language, the time zone and the clock setting, and the
     * place: whether the view is on screen, and what is behind it. The theme, the zone and the
     * clock setting are triggers only: the assembly reads them again.
     *
     * Where a specialty field has no room for its row, only its first card that pours is drawn,
     * so only that card's values are read. The others would hold up its first frame, and each
     * change of them would send the same picture again and hold back the next number (KE-201). So
     * would a second value in a card without a main one, which stays blank (KE-221).
     */
    private fun inputs(): Flow<Inputs> {
        val ambient = ambient()
        return record().flatMapLatest { record ->
            val drawn = drawnCards(record)
            val pair = pairOf(record, drawn)
            val readings = record.values.mapIndexed { i, id ->
                val card = i / VALUES_PER_CARD
                reading(id.takeIf { card in drawn }, record.cards[card].trimPeaks)
            }
            // Only a field whose tap captures the screen is drawn again for a capture.
            val taps = record.cards.first().tap in TapIds.CAPTURES
            val capture = if (taps) deps.capture else flowOf(CaptureState())
            val place = deps.place.spot
            combine(ambient, combine(readings) { it.toList() }, place, capture) { a, r, spot, c ->
                Inputs(record, a, r, spot, c, pair)
            }
        }
    }

    /**
     * The cards of [record] that are drawn, by their places. A failure must not end the session
     * here, where nothing can stand in: all of them are read, and the assembly fails by itself.
     */
    private fun drawnCards(record: Record): List<Int> {
        val all = record.cards.indices.toList()
        if (record !is Record.OfSpecial) return all
        val poured = try {
            all.filter { record.cards[it].pours(deps.catalogue) }
        } catch (_: Exception) {
            return all
        }
        return if (deps.engine.hasRoomForRow(resolved)) poured else poured.take(1)
    }

    /**
     * The place of the card whose main value waits for its second one ([PairRhythm]), of those that
     * are [drawn]. `null`, none does:
     *
     * - In a row of cards. Their main values come at as many moments of each second and take every
     *   frame there is.
     * - Beside a time. It runs by a clock and not by a sensor, and it would skip a second.
     */
    private fun pairOf(record: Record, drawn: List<Int>): Int? {
        val place = drawn.singleOrNull() ?: return null
        val card = record.cards[place]
        val hasTime = try {
            listOfNotNull(card.main, card.second).any { deps.catalogue.byId(it)?.format in TIMES }
        } catch (_: Exception) {
            true
        }
        return place.takeIf { !hasTime }
    }

    private fun record(): Flow<Record> = when (slot) {
        is Slot -> deps.config.field(slot).map(Record::OfBlend)
        is SpecialSlot -> deps.config.special(slot).map(Record::OfSpecial)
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
    private fun reading(id: ValueId?, trimmed: Boolean): Flow<ShownReading?> =
        if (id == null) flowOf(null) else deps.values.shown(id, trimmed)

    /** What changes the frame hard when it changes. */
    private data class Facts(
        val record: Record,
        val style: StyleSettings,
        val app: AppSettings,
        val profile: ProfileSnapshot?,
        val theme: Theme,
        val system: String,
        val lang: Lang,
        val ground: Ground,
    )

    /**
     * Cell and env are the session's own, so the frame key is these three, whether the assembly
     * failed (then the safe plan draws the same content otherwise), and the tap: a changed On
     * tap sends the field again with its new tap (KE-38). So does its icon ([tapIcon], KE-167),
     * which the page editor's preview shows too, though it takes no tap, and the icon's sign: the
     * dot of a recording blinks by frames of its own (KE-216).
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
    private class Good(val record: Record, val content: FieldContent)

    private class Assembled(
        val key: Key,
        val facts: Facts,
        /** The kind of each reading. */
        val kinds: List<Any?>,
        val visible: Boolean,
        val error: Throwable?,
        /** False while one of its values has not said anything yet, or its zones are not known. */
        val ready: Boolean = true,
        /** The record its content is of: not that of [facts] when the last good one stands in. */
        val of: Record = facts.record,
    ) {
        /** A number of it has just come ([PairRhythm.taken]). */
        var inStep = false

        val content: FieldContent get() = key.content
        val style: FieldStyle get() = key.style
        val palette: PaletteSpec get() = key.palette
    }

    /**
     * One snapshot as content, style and palette. Pure and cheap, so each snapshot is assembled
     * at once. A failed assembly keeps the shape: its content is the last good one, else the
     * field's own name with `--`, and [Assembled.error] says the safe plan must draw it.
     */
    private fun assemble(inputs: Inputs, sample: Boolean): Assembled {
        val a = inputs.ambient
        val theme = deps.theme.reread()
        val lang = LangRule.field(a.app, a.system, deps.locale.zone().id)
        val names = deps.fieldNames(lang)
        val record = inputs.record
        // A specialty field keeps its On tap and its Bell volume in the first card, empty or not.
        val first = record.cards.first()
        // The field's own settings over the style of all Blends (KE-199, KE-209).
        val look = a.style.withOwn(record.style)
        val style = when (record) {
            is Record.OfBlend -> FieldAssembler.style(look, a.app, all = a.style)
            is Record.OfSpecial ->
                FieldAssembler.specialStyle(record.cfg, look, a.app, all = a.style)
        }
        val palette = when (record) {
            is Record.OfBlend -> FieldAssembler.palette(look, theme)
            is Record.OfSpecial ->
                FieldAssembler.specialPalette(record.cfg, look, theme, deps.catalogue)
        }.copy(ground = inputs.spot.ground)
        val facts = Facts(
            record, a.style, a.app, a.profile, theme, a.system, lang, inputs.spot.ground,
        )
        // By what is drawn: the placeholder opens its own page (KE-119).
        fun tapOn(content: FieldContent): FieldTap? = TapTargets.of(
            first, slot, view.preview, unset = content is FieldContent.Unset,
            cell = resolved.metrics.key, direct = inputs.capture.direct, app = a.app,
        )
        return try {
            val readings = inputs.readings.map { beforeProfile(it, a.profile) }
            val ctx = AssembleCtx(
                units = a.profile?.units ?: NO_PROFILE_UNITS,
                zones = a.profile?.zones ?: NO_PROFILE_ZONES,
                names = names,
                fieldStrings = deps.strings(lang),
                catalogue = deps.catalogue,
                app = a.app,
                clock24h = deps.policies.clock24h.on(deps.locale),
                zone = deps.locale.zone(),
                limits = a.profile?.limits,
            )
            val content = contentOf(inputs, readings, ctx, look.zoneLook, sample)
            lastGood = Good(record, content)
            val key = Key(
                content, style, palette, tap = tapOn(content),
                tapIcon = tapIcon(record, inputs.capture.signs),
            )
            val kinds = inputs.shown.flatMap { listOf(it.main, it.second) }
                .zip(readings, ::kind)
            val ready = NOT_YET !in readings &&
                (a.profile != null || !hasZoneBar(inputs, look.zoneLook))
            Assembled(key, facts, kinds, inputs.visible, error = null, ready)
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            val good = lastGood
            val content = good?.content ?: FieldContent.Values(
                name = FieldName(ownName(names), emptyList()),
                icons = emptyList(),
                main = MainText.Dashes,
                second = null,
            )
            val key = Key(content, style, palette, failed = true, tap = tapOn(content))
            Assembled(
                key, facts, listOf(FAILED), inputs.visible, t, of = good?.record ?: record,
            )
        }
    }

    private fun contentOf(
        inputs: Inputs,
        readings: List<Reading?>,
        ctx: AssembleCtx,
        look: ZoneLook,
        sample: Boolean,
    ): FieldContent = when (slot) {
        is Slot -> if (sample) {
            FieldAssembler.sample(slot, inputs.record.cards.single(), ctx, look)
        } else {
            FieldAssembler.content(
                slot, inputs.shown.single(), readings[0], readings[1], ctx, view.preview, units[0],
                look,
            )
        }
        is SpecialSlot -> {
            val config = (inputs.record as Record.OfSpecial).cfg
            if (sample) {
                FieldAssembler.specialSample(
                    slot, config, ctx, sign = RowSign.Look.of(view), look = look,
                )
            } else {
                FieldAssembler.special(
                    slot, config, inputs.shown, readings, ctx, units, view.preview, look,
                )
            }
        }
    }

    /** `BLEND 3`, `SPECIALTY 2`. */
    private fun ownName(names: FieldNames): String = when (slot) {
        is Slot -> names.blend(slot.n)
        is SpecialSlot -> names.special(slot.n)
    }

    private fun tapIcon(record: Record, signs: CaptureSigns): TapIcon? = when (record) {
        is Record.OfBlend -> TapMark.of(record.cfg, signs)
        is Record.OfSpecial -> TapMark.of(record.cfg, signs)
    }

    /**
     * Whether the field draws a zone bar (KE-206): one of a field of one value or of a card with
     * its average as the title, or a zone beside a number under the [look] Zone bar. A card that
     * is not drawn has no reading.
     *
     * The bar's zones are the profile's, so the first frame waits for that as it waits for a
     * number: a bar never comes later than the numbers, nor does it come empty and go for a rider
     * who has no zones.
     */
    private fun hasZoneBar(inputs: Inputs, look: ZoneLook): Boolean {
        val read = inputs.readings.mapNotNull { it?.id }
        val cfg = (inputs.record as? Record.OfSpecial)?.cfg
        if (cfg?.zoneKind != null) return read.isNotEmpty()
        val onACard = cfg != null && cfg.cards.indices
            .any { cfg.barOf(it) != null && inputs.readings.getOrNull(2 * it) != null }
        if (onACard) return true
        return look == ZoneLook.BAR &&
            read.any { deps.catalogue.byId(it)?.source is SourceDef.ZoneStream }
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
            when (val next = rhythm.next(now(), change, a.inStep)) {
                NextSend.Now -> {
                    val sent = if (change == Change.NOTHING) {
                        resend()
                    } else {
                        sendLatest(a, seenHidden, change)
                    }
                    when (sent) {
                        // The rhythm was told of the send: it says when to try again.
                        Sent.SENT, Sent.SAME, Sent.FAILED_AFTER_STAMP -> Unit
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
     * How long [a] still waits for its numbers: a field that is not on the page yet, or whose
     * values were just changed. It keeps what it shows meanwhile. The time runs from the first
     * look at that record, so a value that stays silent holds it up once.
     */
    private fun firstWait(a: Assembled): Long {
        val record = a.facts.record
        if (a.ready || sent?.facts?.record?.values == record.values) {
            waiting = null
            return 0
        }
        val since = waiting?.takeIf { (of, _) -> of == record }?.second
            ?: now().also { waiting = record to it }
        return since + deps.policies.firstWaitMs - now()
    }

    /** What changed since the last frame that went out. */
    private fun changeOf(a: Assembled, seenHidden: Int): Change {
        val last = sent ?: return Change.LOOK
        if (seenHidden != hiddenAtSend) return Change.LOOK
        if (a.key == last.key) return Change.NOTHING
        if (a.facts != last.facts || a.kinds != last.kinds) return Change.LOOK
        // A capture's sign and its next tap never wait for a value to go with (KE-216).
        if (a.key.tapIcon != last.key.tapIcon || a.key.tap != last.key.tap) return Change.LOOK
        return if (mainPart(a.content) != mainPart(last.content)) {
            Change.MAIN_VALUE
        } else {
            Change.SECOND_VALUE
        }
    }

    /**
     * What goes out at once when it changes: all but the second values, and all but the end of the
     * average's line under a zone bar, which moves with one (KE-206).
     */
    private fun mainPart(content: FieldContent): Any = when (content) {
        is FieldContent.Unset -> content
        is FieldContent.Values ->
            content.copy(second = null, bar = content.bar?.copy(average = null))
        is FieldContent.Cards -> content.cards.map { it?.let(::mainPart) }
    }

    /** How a send ended. */
    /**
     * [SAME]: only a second value changed, and nothing of it shows, as a tenth of a zone that moves
     * no px or has no bar beside words (KE-206). The frame would only hold the next number back.
     */
    private enum class Sent { SENT, SAME, FAILED_AFTER_STAMP, NOT_STAMPED }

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
    private suspend fun sendLatest(a: Assembled, seenHidden: Int, change: Change): Sent {
        val frame = frameOf(a) ?: return if (anySent) Sent.NOT_STAMPED else deliver(blank())
        val last = lastFrame
        if (change == Change.SECOND_VALUE && last != null &&
            frame.plan == last.plan && frame.description == last.description
        ) {
            sent = a
            return Sent.SAME
        }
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
        a.of.cards, a.content, a.style, a.palette, frame.safe, a.key.tap, frame.plan,
    )

    // Plans.

    /** The colours change with a setting or the theme, not with the numbers (KE-224). */
    private val palettes = LastMade<PaletteSpec, FieldPalette> {
        FieldPalette.of(it, ColourTableGen, FieldTokensGen)
    }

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
                palette = palettes.of(a.palette),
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
        if (safeMessages.add(message)) deps.log.w("field.safe ${slot.logged} $message")
    }

    /**
     * Failure rule 4: nothing was sent and the safe plan failed too. A plan of the cell's size
     * with no ops, so the cell is empty; it calls neither the engine nor the assembler.
     */
    private fun blank(): FieldFrame {
        if (!blankWritten) {
            blankWritten = true
            deps.log.e("field.blank ${slot.logged}")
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
     * A still frame of the field's samples, or the unset tile, and a new one each time its look
     * changes: the field's record, the style, the app settings, the profile, the theme or the
     * language. No readings and no idle resend, and of the place only what is behind the view. The
     * Karoo keeps a page editor's views while the rider is away in Doppio and stops them when the
     * editor closes (device check KE-106), so the session lives until then: a colour picked
     * meanwhile reaches the field.
     */
    private suspend fun stills() {
        var shown: Key? = null
        combine(record(), ambient(), deps.place.spot) { record, a, spot ->
            Inputs(record, a, record.cards.flatMap { listOf(null, null) }, spot)
        }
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
        /** A main and a second. */
        const val VALUES_PER_CARD = 2

        /** The SDK's own gate, in ms: it drops an update closer than this to the last one. */
        const val SDK_GATE_MS = 900L

        /**
         * How long a side that turned waits for the other values of its field. They turn within a
         * few ms of each other, on threads of their own.
         */
        const val TURN_MS = 50L

        val TIMES = setOf(FormatId.DURATION, FormatId.CLOCK)

        /** How long a still frame waits for a debug log that was just turned on. */
        const val TELL_MS = 1_000L

        /** Cells of the table that no Karoo has shown yet (S2). */
        val UNCHECKED = setOf("236x141", "474x141", "474x188")

        val NOT_YET = Reading.NoData(Why.NOT_YET)
        val NO_PROFILE_UNITS = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)
        val NO_PROFILE_ZONES = ZoneCounts(0, 0)

        /** The reading kind of a failed assembly. */
        val FAILED = Any()

        /** A plan with no ops paints nothing: any palette will do. The stored default's. */
        val BLANK_PALETTE = StyleSettings().let {
            PaletteSpec(
                Theme.LIGHT, it.colour, it.highlight, it.zoneColours, it.zoneTint, it.mainTone,
                it.lastZones,
            )
        }
    }
}

/**
 * The spoken text of a frame. A field of cards says each of them with values, the first one first,
 * and before them the name on its sign where [plan] has one. Of one field it is the name as drawn
 * by [plan], or its full one where the average is the title, its lines joined by a space, then the
 * shown texts as drawn, joined with ", ". For [content] with values: the main text and the second
 * value as the plan fitted it, none where it was dropped. For the unset tile: its hint lines. Data:
 * no new copy.
 */
internal fun spoken(plan: FieldPlan, content: FieldContent): String {
    if (content is FieldContent.Cards) {
        val sign = plan.ops.filterIsInstance<DrawOp.Line>()
            .filter { it.role == ColourRole.SignInk }.map { it.text }
        // Where the row has no room, its first card with values is the field.
        val cards = if (plan.cards.isEmpty()) {
            listOfNotNull(content.first?.let { content.cards[it] }?.let { spoken(plan, it) })
        } else {
            plan.cards.zip(content.cards)
                .mapNotNull { (card, values) -> values?.let { spoken(card.plan, it) } }
        }
        return (sign + cards).joinToString(". ")
    }
    // An average in the place of the name hides it from the eye alone.
    val title = content is FieldContent.Values && content.bar != null && plan.fit.name.isEmpty()
    val drawn = if (title) content.name.full else plan.fit.name
    val name = drawn.split('\n').filter { it.isNotBlank() }
    val shown = when (content) {
        is FieldContent.Values -> listOfNotNull(mainText(content.main), plan.fit.secondText)
        is FieldContent.Unset -> {
            val lines = plan.ops.filterIsInstance<DrawOp.Line>().map { it.text }.toMutableList()
            name.forEach { lines.remove(it) }
            listOf(lines.joinToString(" "))
        }
        is FieldContent.Cards -> emptyList()
    }
    return (listOf(name.joinToString(" ")) + shown).filter { it.isNotEmpty() }.joinToString(", ")
}

/**
 * What the Karoo writes over a field until it has a picture: the display name of [slot]'s data
 * type (`host_blend_<n>`, English in every language) in capitals. In Doppio DEV ([dev]) it is
 * another one (`src/debug/res`).
 */
internal fun hostName(slot: Slot, dev: Boolean = BuildConfig.DEV): String =
    (if (dev) "${DevMark.DEV} " else "") + "BLEND ${slot.n}"

private fun mainText(main: MainText): String = when (main) {
    is MainText.Text -> main.text
    MainText.Dashes -> "--"
    is MainText.Words -> main.text
}
