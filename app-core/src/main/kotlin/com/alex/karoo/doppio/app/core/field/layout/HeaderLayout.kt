package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.CacheKey
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldEnv
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.FitKey
import com.alex.karoo.doppio.app.core.field.InkBox
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.ProbeSet
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondIconPlace
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.field.Side
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.layout.HeaderRules.ABOVE_BOTTOM_REF
import com.alex.karoo.doppio.app.core.field.layout.HeaderRules.FULL_FLOOR
import com.alex.karoo.doppio.app.core.field.layout.HeaderRules.FULL_PITCH
import com.alex.karoo.doppio.app.core.field.layout.HeaderRules.MAIN_TOP_REF
import com.alex.karoo.doppio.app.core.field.layout.HeaderRules.MAIN_TOP_REF_ROOM
import com.alex.karoo.doppio.app.core.field.layout.HeaderRules.SEC_BOTTOM_REF
import com.alex.karoo.doppio.app.core.field.layout.HeaderRules.SEC_TOP_REF
import com.alex.karoo.doppio.app.core.field.layout.HeaderRules.SLASH_CLEAR
import com.alex.karoo.doppio.app.core.math.JsMath
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * A second value at its place on its header line: [text] as it was fitted, whole or without its
 * decimals ([step] 1 or 2; a plan draws the live text of the same shape), [size] in px, its
 * icon's top-left corner ([iconX], [iconY]), the room from [left] to [right], the side it is set
 * against, its [baseline] and the [font] it is drawn in. [valueSize] is the size of the value
 * face whose digits are as tall: the rules count in it.
 */
internal data class HeaderSecond(
    val text: String,
    val size: Int,
    val step: Int,
    val iconX: Int,
    val iconY: Double,
    val left: Int,
    val right: Double,
    val alignRight: Boolean,
    val baseline: Int,
    val font: SecondaryFont,
    val valueSize: Int = size,
)

/**
 * What Header's fit decided.
 *
 * - [main]: the main's size; [alone]: the size it had before it made room for the header.
 * - [second]: `null` where the second value is dropped with its icon ([step] 4).
 * - [stepDown]: by how many Secondary sizes the second value came down.
 * - [lines]: the capitals' tops of the header's two lines.
 * - [full]: a full-width cell. [own]: a half-width cell laid out the full-width way, where the
 *   main makes room. [beside]: the plain half-width fit put the second value beside the main's top.
 * - [above]: the second value's line is above the name; the name's capitals then start at
 *   [labelTop]. [shiftUp]: how far the main icons move up from the first line.
 * - [name] with the [options] it was laid out with.
 */
internal data class HeaderFit(
    val main: Int,
    val alone: Int,
    val second: HeaderSecond?,
    val step: Int,
    val stepDown: Int,
    val lines: List<Int>,
    val full: Boolean,
    val own: Boolean,
    val beside: Boolean,
    val above: Boolean,
    val labelTop: Int?,
    val shiftUp: Double,
    val name: NameLayout,
    val options: HeaderOptions,
)

/**
 * The Header pair: the second value on its own header line, under the name or above it, and the
 * main below the header. The gaps between the header's lines and the main's digits are counted
 * in clear pixel rows, measured on fixed digits ([HeaderRules]), so they do not move as the values
 * tick.
 *
 * A main without a number beside a live second value (Keep second) keeps the pair's header and
 * second value and draws the words where the main goes.
 */
internal object HeaderLayout : FieldLayout, SameSizer {
    private const val NO_NUMBER = "--"

    /** The [FitKey.part] of a fit both lines share ([SecondaryRules.linesAlike]). */
    private const val ALIKE = 1

    /** `FitInfo.step` of a fit whose second value is dropped with its icon. */
    private const val DROPPED = 4

    /** The side of the box an icon's ink is measured in. */
    private const val ICON_UNITS = 38.0

    /** The tallest shape of the icons, the bolt, in [ICON_UNITS]: the fixed place reads it. */
    internal const val TALLEST_SHAPE = 33.84

    /** The least clear px between one row's marks and the other row's ink. */
    private const val MARK_ROW_CLEAR = 1.0

    /**
     * How far, in [ICON_UNITS], an icon's ink reaches below its shape's centre at most (LAP
     * DESCENT's badge) and above it (LAP AVG ELEVATION's bar): the second icon's one place per
     * cell ([SecondIconPlace.FIXED]) keeps the two apart. Measured over the drawings a field can
     * show with Icon marks at the bottom and the lap average bar on, the last-lap drawings left
     * out, as their check is to stand apart (owner, 2026-12-07: "re-measure with setting
     * icon-marks bottom and ignore last lap indicator"; "lap average bar don't move it, leave it
     * as on"). `SecondIconPlaceTest` reads them from the tables.
     */
    internal const val INK_BELOW_SHAPE = 21.5
    internal const val INK_ABOVE_SHAPE = 22.54

    /** The clear px the icons keep from the card's top, and between two rows of ink. */
    private const val TOP_CLEAR = 6
    private const val ROW_CLEAR = 3

    /**
     * The clear px a mark keeps from the card's top and from the other row's ink where only the
     * shapes keep [TOP_CLEAR] and [ROW_CLEAR] ([SecondaryRules.marksKeepClears] off).
     */
    private const val MARK_CLEAR = 0.0

    /** The clear px between the second value's line and a main it reaches down beside. */
    private const val BESIDE_CLEAR = 4
    private const val BESIDE_GAP = 8

    /** How far the second value's place is searched down. */
    private const val SPOT_RANGE = 60

    /** The clear px between words moved under a tall second value and its ink. */
    private const val WORDS_CLEAR = 4

    /** The clear rows the moved words keep from the card's border. */
    private const val BORDER_CLEAR = 2

    /** The name of the Same-for-all probe fields. No shared constant names it. */
    private val SAME_NAME = FieldName("HR", emptyList())

    /**
     * The widest kinds of pair a field shows: a time with a time, a value with a rate that
     * reaches below the line, and a value with a zone chip of seven zones.
     */
    private class SamePair(val main: String, val second: String, val zone: Boolean)

    private val SAME_PAIRS = listOf(
        SamePair("88:88", "88:88", zone = false),
        SamePair("888", "-8%/h", zone = false),
        SamePair("888", "", zone = true),
    )

    override fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan {
        val values = spec.content
        val second = (values as? FieldContent.Values)?.second
        require(values is FieldContent.Values && second != null) {
            "HeaderLayout plans a pair, not $values"
        }
        val main = values.main
        val fitText = if (main is MainText.Text) main.text else values.nameProbe?.main ?: NO_NUMBER
        val field = Field.of(values.name, values.icons, fitText, second)
        val fit = fitted(spec, values, field, le)
        val cell = spec.cell

        val mainOps = when (main) {
            is MainText.Words -> {
                // Keep second: where the words leave the cell, the field falls back to Native.
                val baseline = wordsBaseline(cell, main.text, fit, le)
                    ?: return EmptyLayout.plan(spec, le)
                listOf(EmptyLayout.wordsOp(main.text, cell, le, baseline))
            }
            is MainText.Text, MainText.Dashes -> ValueRun.place(
                text = if (main is MainText.Text) main.text else NO_NUMBER,
                size = fit.main,
                anchor = Anchor.RIGHT,
                x = cell.valueRight,
                baseline = cell.baseline.toDouble(),
                role = ColourRole.Text,
                le = le,
            )
        }
        val placed = fit.second
        val shown = placed?.let { shown(field, second, it) }
        val ops = headerOps(cell, values, fit, spec.style, le) + mainOps +
            placed?.let { secondOps(cell, spec.style, field, second, it, checkNotNull(shown), le) }
                .orEmpty()
        return FieldPlan(
            w = cell.m.w,
            h = cell.m.h,
            ops = ops,
            fit = FitInfo(
                main = fit.main,
                second = placed?.size ?: 0,
                secondText = shown,
                step = fit.step,
                stepDown = fit.stepDown,
                name = fit.name.text,
                nameSize = fit.name.size,
                sameSize = same(cell, spec.style, le),
                cellExact = cell.exact,
                secondBaseline = placed?.baseline?.toDouble(),
                labelTop = fit.labelTop?.toDouble(),
                iconY = placed?.iconY,
            ),
            headerBandPx = 0,
        )
    }

    override fun sameMain(cell: Cell, style: FieldStyle, env: FieldEnv, le: LayoutEnv): Int =
        sameC(cell, style, style.secondarySize, le)

    /** The Same-for-all size that caps a fit in [style], `null` where each field has its own. */
    private fun same(cell: Cell, style: FieldStyle, le: LayoutEnv): Int? = when (style.mainSize) {
        MainSize.SAME -> sameC(cell, style, style.secondarySize, le)
        MainSize.PER_FIELD -> null
    }

    /**
     * How far Header's icon column moves, to the whole px, so that the icons' ink starts at the
     * cell's right inset ([SecondaryRules.headerInkAtInset]), as Baseline's does; 0 without the
     * rule.
     */
    private fun iconDx(cell: Cell, style: FieldStyle, le: LayoutEnv): Int {
        if (!style.secondaryRules.headerInkAtInset) return 0
        val ink = cell.m.iconLeft + le.tokens.proposal.iconInkLeft * cell.m.iconBox / ICON_UNITS
        return JsMath.round(cell.m.rightInset - ink)
    }

    // The plan's ops.

    /** The main icons on the name's line, or on the line under the second value, then the name. */
    private fun headerOps(
        cell: Cell,
        values: FieldContent.Values,
        fit: HeaderFit,
        style: FieldStyle,
        le: LayoutEnv,
    ): List<DrawOp> {
        val main = values.main
        val role =
            if (main is MainText.Text && !main.live) ColourRole.IdleIcon else ColourRole.MainIcon
        val capsTop = (if (fit.above) checkNotNull(fit.labelTop) else fit.lines[0]).toDouble()
        val shift = if (fit.above) 0.0 else -fit.shiftUp
        val icons = values.icons.mapIndexed { i, id ->
            val box = NameLines.iconBox(cell, i, capsTop, shift, style.secondaryRules.iconPairGap)
            DrawOp.Icon(id, box.x + iconDx(cell, style, le), box.y, box.size, role)
        }
        // Header plans pairs only: the name is a pair's.
        return icons + fit.name.lines.map { it.op(ColourRole.Name) }
    }

    /**
     * The second value's icon and value. A held one keeps the place of its last value and draws
     * "--"; a missing one is "--", never a chip. Its icon is the second value's colour unless the
     * value is not live.
     */
    private fun secondOps(
        cell: Cell,
        style: FieldStyle,
        field: Field,
        second: Second,
        placed: HeaderSecond,
        text: String,
        le: LayoutEnv,
    ): List<DrawOp> {
        val role = when (second) {
            is Second.Text -> if (second.live) ColourRole.Secondary else ColourRole.IdleIcon
            is Second.Zone -> if (second.live) ColourRole.Secondary else ColourRole.IdleIcon
            is Second.Missing, is Second.Held -> ColourRole.Secondary
        }
        val icon = field.secondIcon?.let {
            val box = cell.m.iconBox.toDouble()
            DrawOp.Icon(it, placed.iconX.toDouble(), placed.iconY, box, role)
        }
        val anchor = if (placed.alignRight) Anchor.INK_RIGHT else Anchor.INK_LEFT
        val x = if (placed.alignRight) placed.right else placed.left.toDouble()
        val baseline = placed.baseline.toDouble()
        val zone = field.zone
        val value = if (zone != null && text != NO_NUMBER) {
            val chip = ChipGeometry.of(zone, placed.size, style.zoneMeter, le)
            ZoneChip.ops(zone, chip, chip.at(anchor, x, baseline))
        } else {
            val role = ColourRole.Secondary
            ValueRun.place(text, placed.size, anchor, x, baseline, role, le, font = placed.font)
        }
        return listOfNotNull(icon) + value
    }

    /**
     * The second value's text as drawn: the live text, whole or without its decimals as the fit
     * says, or "--" where it is held. A fit is kept per shape of the text, so it holds no text.
     */
    private fun shown(field: Field, second: Second, placed: HeaderSecond): String {
        if (second is Second.Held) return NO_NUMBER
        val live = field.second ?: NO_NUMBER
        return if (placed.step == 1) live else ValueRun.shorten(live)
    }

    /**
     * Where the words of a main without a number sit beside a live second value: as all words do,
     * but 4 px under the header where a tall second value reaches their ink. `null` where they
     * would then come closer than 2 px to the border: the field falls back to Native.
     * Internal, not private, for the hand test of Keep second: no recorded case moves the words.
     */
    internal fun wordsBaseline(cell: Cell, text: String, fit: HeaderFit, le: LayoutEnv): Double? {
        val placed = fit.second
        val line = if (placed != null && !fit.above) placed.baseline else 0
        val name = if (fit.above) checkNotNull(fit.labelTop) + cell.m.caps else 0
        val head = max(line, name)
        val box = le.metrics.text(Face.LABEL, EmptyLayout.wordsSize(le), text)
        val native = EmptyLayout.baseline(cell, le)
        if (native - box.ascent >= head + WORDS_CLEAR) return native.toDouble()
        val baseline = JsMath.ceil(head + WORDS_CLEAR + box.ascent)
        val floor = cell.m.h - le.tokens.page.borderWidth - BORDER_CLEAR
        return if (baseline + box.descent > floor) null else baseline.toDouble()
    }

    // The fit.

    /**
     * What a fit reads of a field. [second] `null`: none, fitted as "--". [zone] is set where the
     * second value is a chip.
     */
    private class Field(
        val name: FieldName,
        val icons: List<IconId>,
        val main: String,
        val second: String?,
        val secondIcon: IconId?,
        val zone: Second.Zone?,
    ) {
        companion object {
            /** A held second value is fitted as its last value. */
            fun of(name: FieldName, icons: List<IconId>, main: String, second: Second): Field =
                when (second) {
                    is Second.Text -> Field(name, icons, main, second.text, second.icon, null)
                    is Second.Zone ->
                        Field(name, icons, main, ChipGeometry.text(second), second.icon, second)
                    is Second.Missing -> Field(name, icons, main, null, second.icon, null)
                    is Second.Held -> of(name, icons, main, second.last)
                }
        }
    }

    private fun fitted(
        spec: FieldSpec,
        values: FieldContent.Values,
        field: Field,
        le: LayoutEnv,
    ): HeaderFit {
        val style = spec.style
        val rules = style.secondaryRules
        val wrap = style.longNames == LongNames.WRAP
        // Under Wrap both lines already sit below the name.
        val alike = rules.linesAlike && !wrap
        val ruled = rules.oneMainSize && style.mainSize == MainSize.PER_FIELD && !wrap
        if (!alike && !ruled) return fittedOn(spec, values, field, le)
        // Both lines are fitted on the second value's shape, every digit a 0, whose round bottom
        // reaches lowest: above the name the fit reads how far the text reaches below its line,
        // and the main then holds its size and place while the value ticks. What is drawn is the
        // live text, at the size and on the line the fit gave ([shown]).
        val second = field.second
        val shaped = if (second != null && field.zone == null) {
            val shape = FitKey.shapeOf(second)
            Field(field.name, field.icons, field.main, shape, field.secondIcon, zone = null)
        } else {
            field
        }
        if (alike) {
            val key = FitKey.of<HeaderFit>(
                le, this, spec, values, shaped.main, shaped.second ?: NO_NUMBER,
                shaped.secondIcon, shaped.zone, part = ALIKE,
            )
            return le.cache.of(key) { alike(spec, values, shaped, le) }
        }
        // One value, one main size in every Header preset ([SecondaryRules.oneMainSize]): the
        // smaller of the mains the field gets with its second value below and above the name.
        // A smaller main on the same baseline and right edge only leaves more room, so nothing
        // else of the fit moves.
        val own = fittedOn(spec, values, shaped, le)
        val least = Line.entries.minOf { line ->
            fittedOn(spec.copy(style = style.copy(line = line)), values, shaped, le).main
        }
        return if (least < own.main) own.copy(main = least) else own
    }

    /**
     * [f] in [spec] alike in both lines ([SecondaryRules.linesAlike]): each line's own fit gives
     * its step down and main; the second value takes the larger step down, the main the smaller
     * size at that step, and the field's own line is fitted at both ([Fitter.fitAt]), so the
     * second value finds its place against the main it is drawn with. Where a line drops the
     * second value the mains are shared alone.
     */
    private fun alike(
        spec: FieldSpec,
        values: FieldContent.Values,
        f: Field,
        le: LayoutEnv,
    ): HeaderFit {
        val style = spec.style
        fun styleOf(line: Line) = style.copy(line = line)
        val fits = Line.entries.associateWith {
            fittedOn(spec.copy(style = styleOf(it)), values, f, le)
        }
        val own = fits.getValue(style.line)
        if (fits.values.any { it.second == null }) {
            val least = fits.values.minOf { it.main }
            return if (least < own.main) own.copy(main = least) else own
        }
        val down = fits.values.maxOf { it.stepDown }
        val fitters = Line.entries.associateWith { Fitter(spec.cell, styleOf(it), le) }
        val main = Line.entries.minOf { line ->
            val fit = fits.getValue(line)
            if (fit.stepDown == down) fit.main else fitters.getValue(line).fitAt(f, down).main
        }
        val shared = Line.entries.associateWith { fitters.getValue(it).fitAt(f, down, main) }
        // A line whose room holds less than the shared main takes the other down with it: a
        // smaller main keeps its baseline and right edge.
        val least = shared.values.minOf { it.main }
        val mine = shared.getValue(style.line)
        return if (least < mine.main) mine.copy(main = least) else mine
    }

    /** The fit of [field] in [spec]'s own style alone, kept per [FitKey]. */
    private fun fittedOn(
        spec: FieldSpec,
        values: FieldContent.Values,
        field: Field,
        le: LayoutEnv,
    ): HeaderFit {
        val key = FitKey.of<HeaderFit>(
            le, this, spec, values, field.main, field.second ?: NO_NUMBER, field.secondIcon,
            field.zone,
        )
        return le.cache.of(key) {
            Fitter(spec.cell, spec.style, le).fitC(field, spec.style.secondarySize, false)
        }
    }

    /**
     * The one main size of [cell] at Header [step] under Main size Same for all: the smallest
     * main the widest kinds of pair get beside any icons a field can have. It reads no field of
     * the rider's. Kept per cell and per setting that changes the fit, also the two that change
     * the icons' drawings.
     */
    private fun sameC(cell: Cell, style: FieldStyle, step: Int, le: LayoutEnv): Int {
        // Alike in both lines ([SecondaryRules.linesAlike]): the smaller size of both searches.
        val alike = style.secondaryRules.linesAlike && style.longNames != LongNames.WRAP
        val key = SameKey(
            metricsId = le.metrics.id,
            cell = cell.m,
            step = step,
            line = if (alike) null else style.line,
            side = style.side,
            longNames = style.longNames,
            zoneMeter = style.zoneMeter,
            markPlace = style.markPlace,
            lapAvgBar = style.lapAvgBar,
            font = style.secondaryFont,
            rules = style.secondaryRules,
        )
        return le.cache.of(key) {
            var least = Int.MAX_VALUE
            for (line in if (alike) Line.entries else listOf(style.line)) {
                searchFits(cell, style.copy(line = line), step, le) { _, _, fit ->
                    least = min(least, fit.main)
                }
            }
            least
        }
    }

    /**
     * The fits of the Same-for-all search of [cell] at [step], to [each] with the index of the
     * probe set and of the kind of pair: the widest kinds of pair beside the probe sets.
     *
     * [quick] keeps each try's tail ([Fitter]), and fits a kind of pair that no icon moves
     * ([Fitter.iconFree]) beside one set per count of icons only: the others would fit alike but
     * for the icon place, which the search does not read. `false` fits every set in full, as a
     * test checks the quick search against.
     */
    internal fun searchFits(
        cell: Cell,
        style: FieldStyle,
        step: Int,
        le: LayoutEnv,
        quick: Boolean = true,
        each: (set: Int, pair: Int, fit: HeaderFit) -> Unit,
    ) {
        val fitter = Fitter(cell, style, le, keepTails = quick)
        // Two sets whose icons ink alike fit alike: each is fitted once.
        val seen = HashSet<List<Any?>>()
        // The counts of icons fitted so far beside each kind of pair that no icon moves.
        val counts = HashSet<Triple<Int, Int, Boolean>>()
        le.probes.sets.forEachIndexed { i, set ->
            if (!seen.add(fitter.inkSignature(set))) return@forEachIndexed
            SAME_PAIRS.forEachIndexed { p, pair ->
                val count = Triple(p, set.mainIcons.size, set.secondIcon != null)
                val skip = quick && fitter.iconFree(pair.zone) && !counts.add(count)
                if (!skip) each(i, p, fitter.fitC(probe(set, pair), step, noCap = true))
            }
        }
    }

    private fun probe(set: ProbeSet, pair: SamePair): Field {
        if (!pair.zone) {
            return Field(SAME_NAME, set.mainIcons, pair.main, pair.second, set.secondIcon, null)
        }
        val zone = Second.Zone(
            n = 7,
            of = 7,
            kind = ZoneKind.POWER,
            word = NameRules.SAME_PROBE_ZONE_WORD,
            icon = set.secondIcon,
            live = true,
        )
        return Field(
            SAME_NAME, set.mainIcons, pair.main, ChipGeometry.text(zone), set.secondIcon, zone,
        )
    }

    private data class SameKey(
        override val metricsId: String,
        val cell: CellMetrics,
        val step: Int,
        /** `null`: the size both lines share ([SecondaryRules.linesAlike]). */
        val line: Line?,
        val side: Side,
        val longNames: LongNames,
        val zoneMeter: Boolean,
        val markPlace: MarkPlace,
        val lapAvgBar: Boolean,
        val font: SecondaryFont,
        val rules: SecondaryRules,
    ) : CacheKey<Int>

    /** Where a value is set: by its ink's left or right edge at [x]. */
    private class Place(val anchor: Anchor, val x: Double)

    /**
     * All that one try of a fit reads once its icons are placed: the field's texts, how many main
     * icons it has and whether its second value has one, the try's sizes, and where the icon rows
     * left the main's size, the second value's line and, above, the name ([aboveTop]).
     */
    private data class Tail(
        val name: FieldName,
        val main: String,
        val second: String?,
        val zone: Second.Zone?,
        val icons: Int,
        val secondIcon: Boolean,
        val step: Int,
        val noCap: Boolean,
        val sStep: Int,
        val own: Boolean,
        val m: Int,
        val baseline: Int,
        val aboveTop: Int?,
    )

    /**
     * Header's fit of fields in one cell and style. [keepTails]: for the Same-for-all search,
     * which fits the same few kinds of pair beside thousands of icon sets. It keeps each try's fit
     * from the point where no icon is read any more ([tails]), so a set that reaches a state
     * another set reached fits at once, with its own icon place.
     */
    private class Fitter(
        private val cell: Cell,
        private val style: FieldStyle,
        private val le: LayoutEnv,
        keepTails: Boolean = false,
    ) {
        /** The search's fits by the state they started from, the icon place left out. */
        private val tails: HashMap<Tail, HeaderFit>? = if (keepTails) HashMap() else null

        /**
         * The icons [inks] belong to: a fit tries one field at several sizes, and the search
         * fits each probe set's icons beside three kinds of pair.
         */
        private var inksIcons: List<IconId>? = null
        private var inksSecond: IconId? = null
        private var inks: Pair<List<InkBox>, List<InkBox>> = emptyList<InkBox>() to emptyList()
        private val row = cell.m
        private val dh = le.tokens.type.number.digitHeight
        private val rules = style.secondaryRules
        private val above = style.line == Line.ABOVE && style.longNames != LongNames.WRAP
        private val alignRight = style.longNames != LongNames.WRAP && style.side == Side.RIGHT
        private val mode = NameMode.of(style.longNames)
        private val half = row.labelLines >= 2

        /** The capitals' tops of the header's two lines. Full width has no second name line. */
        private val lines: List<Int> = row.capsTop2
            ?: listOf(row.capsTop1, row.capsTop1 + JsMath.round(row.labelSize * FULL_PITCH))

        /**
         * Whether a try beside a second value with a chip or not ([chip]) is placed by no icon:
         * below the name, a second value without a chip keeps its line, and the main its size,
         * whatever the icon rows do; only the second icon's place and the main icons' shift
         * differ, and the fit only reports them. So the fit is the same beside any icons of one
         * count, with or without a second icon. `HeaderSameSearchTest` holds it to the full
         * search: a rule that moves that line by an icon must change this too.
         */
        fun iconFree(chip: Boolean): Boolean = !above && !chip

        /** What of a probe set's icons the fit reads. */
        fun inkSignature(set: ProbeSet): List<Any?> {
            val secondInk = set.secondIcon?.let(::ink)
            val secondShape = set.secondIcon?.let(::shape)
            val (mainInk, mainShape) = inksOf(set.mainIcons, set.secondIcon)
            return listOf(mainInk, set.secondIcon != null, secondInk, mainShape, secondShape)
        }

        /**
         * The fit at Secondary size [step] of the style's rules. Half-width cells keep the plain
         * fit unless it puts the second value beside the main's top; there, and at full width,
         * the main makes room for the header, never under [FULL_FLOOR] times the second value,
         * which first steps down a size at a time, never below 0 or the rider's own minus step,
         * then loses its decimals, then drops with its icon.
         */
        fun fitC(f: Field, step: Int, noCap: Boolean): HeaderFit {
            val plain = fitOne(f, step, noCap, step, own = false)
            if (half && !plain.beside) return plain
            val r = if (half) fitOne(f, step, noCap, step, own = true) else plain
            val txt = f.second ?: NO_NUMBER
            // The tries, from the rider's own size down to 0, or that size alone below 0.
            val last = step - min(step, 0)
            val tries = arrayOfNulls<HeaderFit>(last + 1)
            tries[0] = r
            fun at(i: Int): HeaderFit =
                tries[i] ?: fitOne(f, step, noCap, step - i, half).also { tries[i] = it }
            fun ok(q: HeaderFit): Boolean {
                val s = q.second ?: return false
                return q.main >= FULL_FLOOR * s.valueSize
            }
            fun first(test: (HeaderFit) -> Boolean): Int =
                (0..last).firstOrNull { test(at(it)) } ?: -1
            var i = first { ok(it) && it.second?.text == txt }
            if (i < 0) i = first(::ok)
            if (i > 0) return at(i).copy(stepDown = i)
            if (i == 0) return r
            // Dropped: the name on the first line, the main as it would be without the second.
            val options = HeaderOptions(mode, rules.iconPairGap, topLine = true)
            return HeaderFit(
                main = r.alone,
                alone = r.alone,
                second = null,
                step = DROPPED,
                stepDown = 0,
                lines = r.lines,
                full = !half,
                own = half,
                beside = false,
                above = false,
                labelTop = null,
                shiftUp = 0.0,
                name = NameLines.layout(cell, f.name, f.icons.size, options, le),
                options = options,
            )
        }

        /**
         * The fit at the style's Secondary size less [down], its main at most [most], made as
         * [fitC] makes its tries: a half-width cell keeps the plain fit unless it puts the second
         * value beside the main's top ([SecondaryRules.linesAlike]).
         */
        fun fitAt(f: Field, down: Int, most: Int = Int.MAX_VALUE): HeaderFit {
            val step = style.secondarySize
            val plain = fitOne(f, step, false, step - down, own = false, most = most)
            if (half && !plain.beside) return plain.copy(stepDown = down)
            if (!half) return plain.copy(stepDown = down)
            return fitOne(f, step, false, step - down, own = true, most = most).copy(stepDown = down)
        }

        /**
         * One try: the main at its share of the native size at [step], the second value at
         * Secondary size [sStep]. [own]: the main makes room for the header in a half-width cell.
         * [most]: the most the main may take.
         * In the narrow face the second value's digits are as tall as the value face's would be.
         */
        fun fitOne(
            f: Field,
            step: Int,
            noCap: Boolean,
            sStep: Int,
            own: Boolean,
            most: Int = Int.MAX_VALUE,
        ): HeaderFit {
            val n = row.valueSize
            val full = row.labelLines < 2
            val room = full || own
            val cap = min(
                most,
                if (style.mainSize == MainSize.SAME && !noCap) sameC(cell, style, step, le) else n,
            )
            val share = JsMath.floor(n * rules.mainShare(step))
            var m = minOf(ValueRun.aloneSize(cell, f.main, le), share, cap)
            val m0 = m
            val s0 = JsMath.round(row.caps / dh)
            val sMax = JsMath.round(0.5 * n)
            val chip = f.zone != null && f.second != null
            val narrow = style.secondaryFont == SecondaryFont.NARROW && !chip
            val font = if (narrow) SecondaryFont.NARROW else SecondaryFont.VALUE
            val capsRatio = le.tokens.type.label.capsRatio
            // The second value's digit height in em of its own size.
            val sdh = if (narrow) capsRatio else dh
            val sv = rules.second(sStep, s0, sMax)
            val s = if (narrow) JsMath.round(sv * dh / sdh) else sv
            val box = row.iconBox
            val k = box / ICON_UNITS
            // Whole ink, marks included, and the shapes' ink, where the icons are placed.
            val (mainInk, mainShape) = inksOf(f.icons, f.secondIcon)
            val secInk = ink(f.secondIcon ?: IconIds.SPEED)
            val secShape = shape(f.secondIcon ?: IconIds.SPEED)
            val mTop = mainShape.minOf { it.top }
            val mBottom = mainShape.maxOf { it.bottom }
            val mTopInk = mainInk.minOf { it.top }
            val mBottomInk = mainInk.maxOf { it.bottom }

            // Both icon rows keep the main icons' size: the first keeps 6 px from the card's
            // top, and where the rows come closer than 3 px they move apart. The shapes keep
            // these clears; a mark only stays in the card and off the other row's ink.
            var shift = 0.0
            var shiftUp = 0.0
            var labelTop: Int? = null
            if (!above) {
                val y1 = lines[0] + row.caps / 2.0 + row.iconDy - box / 2.0
                val base = max(
                    max(0.0, TOP_CLEAR - (y1 + mTop * k)),
                    MARK_CLEAR - (y1 + mTopInk * k),
                )
                val gap = lines[1] - lines[0] + (secShape.top - mBottom) * k
                val gapInk = lines[1] - lines[0] + (secInk.top - mBottomInk) * k
                val need = max(0.0, ROW_CLEAR - gap)
                // The rider's rule keeps the main icons centred on the name: the second row alone
                // moves down. The mock's moves the rows apart half each, as far as the card's top
                // allows.
                val apart = if (rules.mainIconsStay) {
                    0.0
                } else {
                    val up = min(
                        y1 + base + mTop * k - TOP_CLEAR,
                        y1 + base + mTopInk * k - MARK_CLEAR,
                    )
                    min(need / 2, max(0.0, up))
                }
                shiftUp = apart - base
                // The main icons' shapes, marks left out, centred on the name, as far as the
                // card's top allows; the recorded rules keep the mock's place.
                if (rules.secondIconPlace != SecondIconPlace.RULES) {
                    val want = ((mTop + mBottom) / 2 - ICON_UNITS / 2) * k
                    val room = min(y1 + mTop * k - TOP_CLEAR, y1 + mTopInk * k - MARK_CLEAR)
                    shiftUp = min(want, room)
                }
                shift = need - (shiftUp + base) + base
                // A mark never moves the main icons up: what its ink still needs moves the
                // second row down, where marks move rows at all.
                if (rules.marksMoveRows) shift += max(0.0, MARK_CLEAR - (gapInk + need))
                // The second value's icon beside text sits at least the rules' drop lower, in
                // every cell alike.
                if (!chip || rules.chipIconOnRow) shift = max(shift, rules.secondIconDrop)
            }

            // The second value's line, its icon in the main icons' column.
            val capsTop = if (above) lines[0] else lines[1]
            val iconX = row.iconLeft + iconDx(cell, style, le)
            val left = if (f.secondIcon != null) {
                iconX + box + rules.iconGap(le.tokens)
            } else {
                row.iconLeft
            }
            var baseline = JsMath.round(capsTop + s * sdh)
            val baseline0 = baseline
            val place = if (above) SecondIconPlace.RULES else rules.secondIconPlace
            // The main icons' centre on the name.
            val names = lines[0] + row.caps / 2.0 + row.iconDy
            fun secIconY(): Double = if (place == SecondIconPlace.FIXED) {
                // One place per cell, clear of every pair: 3 px between the tallest shapes and
                // 1 px between the marks that reach furthest, each shape centred.
                val apart = max(
                    ROW_CLEAR + TALLEST_SHAPE * k,
                    MARK_ROW_CLEAR + (INK_BELOW_SHAPE + INK_ABOVE_SHAPE) * k,
                )
                names + apart - (secShape.top + secShape.bottom) / 2 * k
            } else if (place == SecondIconPlace.ON_VALUE) {
                // On the digits' centre, lowered only as far as the rows need.
                val centre = baseline - (s * sdh) / 2
                val y = centre - (secShape.top + secShape.bottom) / 2 * k
                val mainY = names - box / 2.0 - shiftUp
                val shapes = mainY + mBottom * k + ROW_CLEAR - (y + secShape.top * k)
                val marks = mainY + mBottomInk * k + MARK_ROW_CLEAR - (y + secInk.top * k)
                y + max(0.0, max(shapes, marks))
            } else if (chip && !rules.chipIconOnRow) {
                baseline - (s * sdh) / 2 - (k * (secShape.top + secShape.bottom)) / 2
            } else {
                val centre = shift + (baseline0 - capsTop - row.caps) / 2.0
                NameLines.iconBox(cell, 0, capsTop.toDouble(), centre).y + (baseline - baseline0)
            }
            var iconY = secIconY()
            fun lower(by: Double) {
                if (by > 0) {
                    baseline += JsMath.ceil(by)
                    iconY = secIconY()
                }
            }
            if (above) {
                lower(
                    max(
                        TOP_CLEAR - (iconY + secShape.top * k),
                        MARK_CLEAR - (iconY + secInk.top * k),
                    ),
                )
            } else if (chip) {
                val mainIconsY = lines[0] + row.caps / 2.0 + row.iconDy - box / 2.0 - shiftUp
                val shapes = mainIconsY + mBottom * k + ROW_CLEAR - (iconY + secShape.top * k)
                val marks = if (rules.marksMoveRows) {
                    mainIconsY + mBottomInk * k + MARK_CLEAR - (iconY + secInk.top * k)
                } else {
                    Double.NEGATIVE_INFINITY
                }
                lower(max(shapes, marks))
            }
            // A lowered chip that would reach the main's digits: the main gives up a few px.
            if (!room && !above && chip && baseline + BESIDE_CLEAR > cell.baseline - m * dh) {
                val least = JsMath.floor(n * rules.leastShare)
                m = max(least, min(m, JsMath.floor((cell.baseline - baseline - BESIDE_CLEAR) / dh)))
            }

            // Above: where the name's capitals start, as far as the icon rows need.
            var aboveTop: Int? = null
            if (above) {
                // The name under the second value, with the gap two header lines have, and 3 px
                // of clear ink between the icon rows; spaced from the second value's ink.
                val txt0 = f.second ?: NO_NUMBER
                val secBottom = if (chip) {
                    baseline.toDouble()
                } else {
                    val descent = le.metrics.text(ValueRun.face(font), s.toDouble(), txt0).descent
                    baseline + max(0.0, descent)
                }
                var lt = max(lines[1], JsMath.ceil(secBottom) + (lines[1] - lines[0] - row.caps))
                fun mainY(l: Int): Double = l + row.caps / 2.0 + row.iconDy - box / 2.0
                val clear = mainY(lt) + mTop * k - (iconY + secShape.bottom * k)
                val clearInk = mainY(lt) + mTopInk * k - (iconY + secInk.bottom * k)
                val apart = max(ROW_CLEAR - clear, markApart(MARK_CLEAR - clearInk))
                if (apart > 0) lt += JsMath.ceil(apart)
                // The second value's text runs over the later main icons: 3 px clear there too.
                val sw = (if (chip) chipEm(checkNotNull(f.zone)) else em(txt0, font)) * s
                val rightA = style.side == Side.RIGHT
                val sx0 = if (rightA) cell.inkRight - sw else left.toDouble()
                val sx1 = if (rightA) cell.inkRight.toDouble() else left + sw
                mainShape.forEachIndexed { i, shape ->
                    val bx = row.iconLeft + i * (box + rules.iconPairGap) + iconDx(cell, style, le)
                    if (bx < sx1 && bx + box > sx0) {
                        val c2 = mainY(lt) + shape.top * k - secBottom
                        val c2Ink = mainY(lt) + mainInk[i].top * k - secBottom
                        val apart = max(ROW_CLEAR - c2, markApart(MARK_CLEAR - c2Ink))
                        if (apart > 0) lt += JsMath.ceil(apart)
                    }
                }
                aboveTop = lt
            }

            // From here on the fit reads no icon: only how many main icons there are and whether
            // the second value has one. The second icon's place and the main icons' shift up are
            // reported, never read. A search keeps what follows per state ([Tail]).
            val tail = tails?.let {
                // A chip's icon is the second icon: only its words and its zones are read.
                val zone = f.zone?.copy(icon = null)
                Tail(
                    f.name, f.main, f.second, zone, f.icons.size, f.secondIcon != null, step,
                    noCap, sStep, own, m, baseline, aboveTop,
                )
            }
            tail?.let { tails?.get(it) }?.let { hit ->
                // The kept fit with this set's icon place.
                val second = hit.second ?: return hit.copy(shiftUp = shiftUp)
                baseline = second.baseline
                return hit.copy(shiftUp = shiftUp, second = second.copy(iconY = secIconY()))
            }

            if (above) {
                var lt = checkNotNull(aboveTop)
                val rightA = style.side == Side.RIGHT
                if (!full) {
                    m = min(m, JsMath.floor((cell.baseline - (lt + row.caps + TOP_CLEAR)) / dh))
                }
                // The name halfway between the second value's ink and the main's digits.
                val nameAt = HeaderOptions(mode, rules.iconPairGap, capsTop = lt.toDouble())
                val nameLine = NameLines.layout(cell, f.name, f.icons.size, nameAt, le).lines[0]
                val nr = HeaderProbes.line(nameLine, le)
                val sAt = if (rightA) {
                    Place(Anchor.INK_RIGHT, cell.inkRight.toDouble())
                } else {
                    Place(Anchor.INK_LEFT, left.toDouble())
                }
                val sLast = if (chip) {
                    baseline - 1
                } else {
                    secondRows(ABOVE_BOTTOM_REF.toString(), s, baseline, sAt, true, font).last
                }
                if (full) {
                    m = mainFor(m, own = false) { r, _ -> r - nr.last - 1 >= nr.first - sLast - 1 }
                }
                val mainFirst = mainFirstRow(m, own = false)
                val l0 = lt
                lt = evenSpot(lt) { l ->
                    (nr.first + l - l0 - sLast - 1) to (mainFirst - (nr.last + l - l0) - 1)
                }
                labelTop = lt
            }

            var ho = if (above) {
                HeaderOptions(mode, rules.iconPairGap, capsTop = checkNotNull(labelTop).toDouble())
            } else {
                HeaderOptions(mode, rules.iconPairGap, topLine = true)
            }
            var hl = NameLines.layout(cell, f.name, f.icons.size, ho, le)
            // The second value never shares the name's line: a wrapped name goes on one line.
            if (hl.lines.size > 1) {
                ho = HeaderOptions(NameMode.BEST_FIT, rules.iconPairGap, topLine = true)
                hl = NameLines.layout(cell, f.name, f.icons.size, ho, le)
            }
            val set0 = baseline
            fun secTop(b: Int, at: Place): Int = if (chip) {
                JsMath.round(b - s * sdh)
            } else {
                secondRows(SEC_TOP_REF.toString(), s, b, at, flat = false, font).first
            }
            fun secLast(b: Int, at: Place): Int = if (chip) {
                b - 1
            } else {
                secondRows(SEC_BOTTOM_REF.toString(), s, b, at, flat = true, font).last
            }
            val sTxt = f.second ?: NO_NUMBER
            // The glyphs that reach below the line, found the first time they are asked for.
            val down by lazy(LazyThreadSafetyMode.NONE) {
                sTxt.filter { ValueRun.descends(it, le, font) }.toList().distinct()
            }
            fun descLast(b: Int, at: Place): Int? {
                if (chip) return null
                return down.maxOfOrNull { secondRows(it.toString(), s, b, at, false, font).last }
            }
            fun overMain(mm: Int, at: Place): Boolean {
                val w = (if (chip) chipEm(checkNotNull(f.zone)) else em(sTxt, font)) * s
                val x0 = if (at.anchor == Anchor.INK_RIGHT) at.x - w else at.x
                return x0 + w > cell.valueRight - ValueRun.em(f.main, le) * mm
            }
            if (room && !above) {
                // The main just small enough that its gap to the second value is the name's gap
                // to it; a glyph below the line over the main keeps SLASH_CLEAR rows above it.
                val at = if (alignRight) {
                    Place(Anchor.INK_RIGHT, cell.inkRight.toDouble())
                } else {
                    Place(Anchor.INK_LEFT, left.toDouble())
                }
                val nLast = HeaderProbes.line(hl.lines[0], le).last
                val g = secTop(set0, at) - nLast - 1
                val sLast = secLast(set0, at)
                val dLast = descLast(set0, at)
                m = mainFor(m, own) { r, mm ->
                    r - sLast - 1 >= g &&
                        (dLast == null || !overMain(mm, at) || r - dLast - 1 >= SLASH_CLEAR)
                }
            }
            val mainTop = cell.baseline - m * dh
            val mainLeft = cell.valueRight - ValueRun.em(f.main, le) * m
            // The line ends at the cell's ink edge, 8 px before the main where it reaches down
            // beside it. Where the main makes room it always reaches the edge.
            fun rightOf(): Double {
                var r = cell.inkRight.toDouble()
                if (!room && baseline + BESIDE_CLEAR > mainTop) r = min(r, mainLeft - BESIDE_GAP)
                return r
            }
            val txt = f.second ?: NO_NUMBER
            fun width(t: String): Double =
                (if (f.zone != null && t != NO_NUMBER) chipEm(f.zone) else em(t, font)) * s
            fun placeAt(b: Int) {
                baseline = b
                iconY = secIconY()
            }
            // Below name: the clear gap from the name's ink to the second value's equals the gap
            // from its digits to the main. Each call reads the baseline the previous try left.
            fun spots(): List<Int> {
                if (above) return listOf(set0)
                val nLast = HeaderProbes.line(hl.lines[0], le).last
                val mainFirst = mainFirstRow(m, own)
                val at = if (alignRight) {
                    Place(Anchor.INK_RIGHT, rightOf())
                } else {
                    Place(Anchor.INK_LEFT, left.toDouble())
                }
                var even = evenSpot(set0) { b ->
                    (secTop(b, at) - nLast - 1) to (mainFirst - secLast(b, at) - 1)
                }
                if (room && overMain(m, at)) {
                    while (even > set0) {
                        val d = descLast(even, at) ?: break
                        if (mainFirst - d - 1 >= SLASH_CLEAR) break
                        even--
                    }
                }
                val clearOfMain = max(set0, min(even, JsMath.floor(mainTop - BESIDE_CLEAR)))
                return listOf(even, clearOfMain, set0).distinct()
            }
            // The full text at any place first, then without decimals.
            for (t in listOf(txt, ValueRun.shorten(txt))) {
                for (b in spots()) {
                    placeAt(b)
                    val right = rightOf()
                    val beside = !room && !above && baseline + BESIDE_CLEAR > mainTop
                    if (width(t) <= right - left) {
                        return HeaderFit(
                            main = m,
                            alone = m0,
                            second = HeaderSecond(
                                text = t,
                                size = s,
                                step = if (t == txt) 1 else 2,
                                iconX = iconX,
                                iconY = iconY,
                                left = left,
                                right = right,
                                alignRight = alignRight,
                                baseline = baseline,
                                font = font,
                                valueSize = sv,
                            ),
                            step = if (t == txt) 1 else 2,
                            stepDown = 0,
                            lines = lines,
                            full = full,
                            own = own,
                            beside = beside,
                            above = above,
                            labelTop = labelTop,
                            shiftUp = shiftUp,
                            name = hl,
                            options = ho,
                        ).also { keep(tail, it) }
                    }
                }
            }
            // The second value and its icon go together.
            return HeaderFit(
                main = m,
                alone = m0,
                second = null,
                step = DROPPED,
                stepDown = 0,
                lines = lines,
                full = full,
                own = own,
                beside = !room && !above,
                above = above,
                labelTop = labelTop,
                shiftUp = shiftUp,
                name = hl,
                options = ho,
            ).also { keep(tail, it) }
        }

        /** The main icons' whole ink and shapes' ink of [icons], kept for the next ask. */
        private fun inksOf(
            icons: List<IconId>,
            secondIcon: IconId?,
        ): Pair<List<InkBox>, List<InkBox>> {
            if (inksIcons !== icons || inksSecond != secondIcon) {
                inks = mainInks(icons, secondIcon, ::ink) to mainInks(icons, secondIcon, ::shape)
                inksIcons = icons
                inksSecond = secondIcon
            }
            return inks
        }

        /** Keeps [fit] for [tail] where the search keeps tails. */
        private fun keep(tail: Tail?, fit: HeaderFit) {
            if (tail != null) tails?.put(tail, fit)
        }

        /** A field without icons is placed as one with the second value's icon, else speed's. */
        private fun mainInks(
            icons: List<IconId>,
            secondIcon: IconId?,
            of: (IconId) -> InkBox,
        ): List<InkBox> = icons.ifEmpty { listOf(secondIcon ?: IconIds.SPEED) }.map(of)

        /** What a mark needs between the rows, where marks move rows ([SecondaryRules]). */
        private fun markApart(need: Double): Double =
            if (rules.marksMoveRows) need else Double.NEGATIVE_INFINITY

        /** An id without a drawing counts as a full box. */
        private fun ink(id: IconId): InkBox = le.iconInk.of(id) ?: InkBox(0.0, ICON_UNITS)

        /**
         * Where an icon is placed: its shape's ink, or its whole ink where marks keep the clears
         * ([SecondaryRules.marksKeepClears]).
         */
        private fun shape(id: IconId): InkBox = if (rules.marksKeepClears) {
            ink(id)
        } else {
            le.iconInk.shapeOf(id) ?: InkBox(0.0, ICON_UNITS)
        }

        private fun chipEm(zone: Second.Zone): Double =
            ChipGeometry.em(zone, style.zoneMeter, le)

        /** The width of the second value's [text] in em of its size, in its [font]. */
        private fun em(text: String, font: SecondaryFont): Double =
            ValueRun.em(text, le, font = font)

        /** The rows of the second value's reference [text] at its place, in its grey. */
        private fun secondRows(
            text: String,
            s: Int,
            b: Int,
            at: Place,
            flat: Boolean,
            font: SecondaryFont,
        ): InkRows =
            HeaderProbes.value(text, s, b.toDouble(), at.anchor, at.x, grey = true, flat, le, font)

        /** The main's first ink row at [m] px, on the cell's baseline and right edge. */
        private fun mainFirstRow(m: Int, own: Boolean): Int {
            val ref = if (row.labelLines < 2 || own) MAIN_TOP_REF_ROOM else MAIN_TOP_REF
            val x = cell.valueRight
            val b = cell.baseline.toDouble()
            return HeaderProbes.value(ref.toString(), m, b, Anchor.RIGHT, x, false, false, le).first
        }

        /**
         * The largest main, [m] or smaller, whose first ink row passes [ok], which a smaller main
         * only passes more easily; never under 1 px.
         */
        private fun mainFor(m: Int, own: Boolean, ok: (row: Int, size: Int) -> Boolean): Int {
            fun pass(mm: Int) = ok(mainFirstRow(mm, own), mm)
            if (pass(m)) return m
            var lo = 1
            var hi = m
            while (hi - lo > 1) {
                val mid = (lo + hi) shr 1
                if (pass(mid)) lo = mid else hi = mid
            }
            return lo
        }

        /**
         * The whole-px place from [lo] down where the two clear gaps [gaps] gives, above and
         * below, come closest to equal: the first such place.
         */
        private inline fun evenSpot(lo: Int, gaps: (Int) -> Pair<Int, Int>): Int {
            var best = lo
            var bd = Int.MAX_VALUE
            for (p in lo..lo + SPOT_RANGE) {
                val (up, down) = gaps(p)
                val d = abs(up - down)
                if (d < bd) {
                    bd = d
                    best = p
                }
                if (down < up) break
            }
            return best
        }
    }
}
