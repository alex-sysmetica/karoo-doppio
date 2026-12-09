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
import com.alex.karoo.doppio.app.core.field.IndexedProbeSets
import com.alex.karoo.doppio.app.core.field.InkBox
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongMap
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.ProbeIndex
import com.alex.karoo.doppio.app.core.field.ProbeSet
import com.alex.karoo.doppio.app.core.field.SameProbeSets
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

    /** A packed search state that does not fit its bits ([Fitter]): not kept. */
    private const val NO_KEY = Long.MIN_VALUE

    /** The span of each px number in a packed search state. */
    private const val KEY_SPAN = 4096

    /** The most main icons a probe set has, and one more. */
    private const val MAX_PROBE_ICONS = 4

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
        val key = SameKey(
            metricsId = le.metrics.id,
            cell = cell.m,
            step = step,
            line = style.line,
            side = style.side,
            longNames = style.longNames,
            zoneMeter = style.zoneMeter,
            markPlace = style.markPlace,
            lapAvgBar = style.lapAvgBar,
            font = style.secondaryFont,
            rules = style.secondaryRules,
        )
        return le.cache.of(key) { Fitter(cell, style, le).least(members(le, style), step) }
    }

    /**
     * Every fit of the Same-for-all search of [cell] at [step], to [each] with the index of the
     * probe set and of the kind of pair, each with its own set's icon place: for the tests. The
     * engine reads only the least main ([Fitter.least]).
     *
     * [quick] fits each group of sets whose icons the fit reads alike once ([Members]), and each
     * state the icon rows leave a try in once ([Fitter]). `false` fits every set in full, as the
     * tests hold the quick search to.
     */
    internal fun searchFits(
        cell: Cell,
        style: FieldStyle,
        step: Int,
        le: LayoutEnv,
        quick: Boolean = true,
        each: (set: Int, pair: Int, fit: HeaderFit) -> Unit,
    ) {
        val fitter = Fitter(cell, style, le)
        if (!quick) {
            le.probes.sets.forEachIndexed { i, set ->
                SAME_PAIRS.forEachIndexed { p, pair ->
                    each(i, p, fitter.fitC(probe(set, pair), step, noCap = true))
                }
            }
            return
        }
        val members = members(le, style)
        SAME_PAIRS.indices.forEach { p ->
            val fits = fitter.memberFits(members, p, step)
            members.ofSet.forEachIndexed { i, x -> each(i, p, fits[x]) }
        }
    }

    /** The work one cold search of [cell] does: for the tests. */
    internal fun searchWork(cell: Cell, style: FieldStyle, step: Int, le: LayoutEnv): SearchWork {
        val fitter = Fitter(cell, style, le)
        fitter.least(members(le, style), step)
        return fitter.work
    }

    /**
     * What a search did: the sets' groups it looked at, the heads it worked out, the fits it ran
     * ([Fitter.fitC]) and the tries it fitted in full.
     */
    internal class SearchWork {
        var members = 0
        var heads = 0
        var fits = 0
        var tails = 0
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
        val line: Line,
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
     * The probe sets as the fit reads them: groups of sets ([ofSet]) whose icons ink alike, each
     * with what the fit reads of them ([icons]), how many main icons they have and whether their
     * second value has one. [classes] holds one group per count of icons and second icon: a kind
     * of pair whose state reads no icon fits alike beside every group of one class. Made once per
     * placing of the icons and per [SecondaryRules.marksKeepClears].
     */
    private class Members(
        val icons: List<Icons>,
        val count: IntArray,
        val hasSecond: BooleanArray,
        val ofSet: IntArray,
        val classes: IntArray,
    )

    /** The key of [Members]: the placed probe table, and the one rule that reads other ink. */
    private data class MembersKey(
        override val metricsId: String,
        val probes: SameProbeSets,
        val marksKeepClears: Boolean,
    ) : CacheKey<Members>

    /** The groups of [le]'s probe sets under [style]'s rules, made once. */
    private fun members(le: LayoutEnv, style: FieldStyle): Members {
        val rules = style.secondaryRules
        val key = MembersKey(le.metrics.id, le.probes, rules.marksKeepClears)
        return le.cache.of(key) { membersOf(le, rules) }
    }

    /**
     * [Members] of [le]'s probe sets: each distinct main list and second icon is placed and read
     * once, then each set is only a pair of indices. What the fit reads of a set is exactly what
     * [Fitter.iconsOf] gives for it.
     */
    private fun membersOf(le: LayoutEnv, rules: SecondaryRules): Members {
        val probes = le.probes
        val indexed = probes as? IndexedProbeSets
        val index = indexed?.index ?: ProbeIndex.of(probes.sets)
        val place: (IconId) -> IconId = if (indexed != null) indexed::place else { id -> id }
        val mains = index.mains.map { it.map(place) }
        val seconds = index.seconds.map { it?.let(place) }

        // The distinct inks of the main icons, and of the second icon, by class.
        val mainKinds = ArrayList<MainInks>()
        val mainKindAt = HashMap<Pair<List<InkBox>, List<InkBox>>, Int>()
        fun mainKind(ids: List<IconId>): Int {
            val ink = ids.map { inkOf(it, le) }
            val shape = ids.map { shapeOf(it, le, rules) }
            return mainKindAt.getOrPut(ink to shape) {
                mainKinds += MainInks(ink, shape)
                mainKinds.size - 1
            }
        }
        val secondKinds = ArrayList<Pair<InkBox, InkBox>>()
        val secondKindAt = HashMap<Pair<InkBox, InkBox>, Int>()
        val secondKind = IntArray(seconds.size) { j ->
            val id = seconds[j] ?: IconIds.SPEED
            val kind = inkOf(id, le) to shapeOf(id, le, rules)
            secondKindAt.getOrPut(kind) {
                secondKinds += kind
                secondKinds.size - 1
            }
        }
        // A field without main icons is placed as one with the second value's icon, else speed's.
        val mainKind = IntArray(mains.size) { if (mains[it].isEmpty()) -1 else mainKind(mains[it]) }
        val alone = IntArray(seconds.size) { mainKind(listOf(seconds[it] ?: IconIds.SPEED)) }

        // Each set's group, by its kinds, count and second icon, in a table of every such key.
        val sets = index.setMain.size
        val memberAt = IntArray(mainKinds.size * secondKinds.size * MAX_PROBE_ICONS * 2) { -1 }
        val icons = ArrayList<Icons>()
        val count = IntArray(sets)
        val hasSecond = BooleanArray(sets)
        val ofSet = IntArray(sets)
        for (i in 0 until sets) {
            val mi = index.setMain[i]
            val sj = index.setSecond[i]
            val main = if (mainKind[mi] >= 0) mainKind[mi] else alone[sj]
            val second = secondKind[sj]
            val n = mains[mi].size
            val has = seconds[sj] != null
            require(n < MAX_PROBE_ICONS) { "a probe set of $n main icons" }
            val at = ((main * secondKinds.size + second) * MAX_PROBE_ICONS + n) * 2 +
                if (has) 1 else 0
            var x = memberAt[at]
            if (x < 0) {
                x = icons.size
                val (secInk, secShape) = secondKinds[second]
                icons += Icons(mainKinds[main], secInk, secShape)
                count[x] = n
                hasSecond[x] = has
                memberAt[at] = x
            }
            ofSet[i] = x
        }
        val size = icons.size
        // One group per count of icons and second icon, the first of each.
        val firsts = IntArray(MAX_PROBE_ICONS * 2) { -1 }
        for (x in 0 until size) {
            val c = count[x] * 2 + if (hasSecond[x]) 1 else 0
            if (firsts[c] < 0) firsts[c] = x
        }
        val classes = firsts.filter { it >= 0 }.sorted().toIntArray()
        return Members(icons, count.copyOf(size), hasSecond.copyOf(size), ofSet, classes)
    }

    /** An id's whole ink; an id without a drawing counts as a full box. */
    private fun inkOf(id: IconId, le: LayoutEnv): InkBox =
        le.iconInk.of(id) ?: InkBox(0.0, ICON_UNITS)

    /**
     * Where an icon is placed: its shape's ink, or its whole ink where marks keep the clears
     * ([SecondaryRules.marksKeepClears]).
     */
    private fun shapeOf(id: IconId, le: LayoutEnv, rules: SecondaryRules): InkBox =
        if (rules.marksKeepClears) {
            inkOf(id, le)
        } else {
            le.iconInk.shapeOf(id) ?: InkBox(0.0, ICON_UNITS)
        }

    /**
     * What one try of a fit reads that no icon changes: the main's size before the icon rows
     * move it, the second value's size, font and line before they move it, the icon column, and
     * above the name the second value's descent and where its text runs. The same beside any
     * icons of one field's texts and second-icon presence.
     */
    private class Try(
        val n: Int,
        val full: Boolean,
        val room: Boolean,
        val m0: Int,
        val chip: Boolean,
        val font: SecondaryFont,
        val sdh: Double,
        val sv: Int,
        val s: Int,
        val k: Double,
        val capsTop: Int,
        val dx: Int,
        val iconX: Int,
        val left: Int,
        val baseline0: Int,
        val place: SecondIconPlace,
        val names: Double,
        val fixedApart: Double,
        val descent: Double,
        val sx0: Double,
        val sx1: Double,
    )

    /**
     * What a fit reads of a field's icons: the main icons' whole ink, marks included, and their
     * shapes' ink, where they are placed, and the second icon's. A field without main icons is
     * placed as one with the second value's icon, else speed's.
     */
    private class Icons(
        val main: MainInks,
        val secInk: InkBox,
        val secShape: InkBox,
    ) {
        val mainInk: List<InkBox> get() = main.ink
        val mainShape: List<InkBox> get() = main.shape
        val mTop: Double get() = main.top
        val mBottom: Double get() = main.bottom
        val mTopInk: Double get() = main.topInk
        val mBottomInk: Double get() = main.bottomInk
    }

    /**
     * The main icons' whole ink and shapes' ink, and the extremes a fit reads of them: made once
     * per list of icons, shared by every field or group with that list.
     */
    private class MainInks(val ink: List<InkBox>, val shape: List<InkBox>) {
        val top = shape.minOf { it.top }
        val bottom = shape.maxOf { it.bottom }
        val topInk = ink.minOf { it.top }
        val bottomInk = ink.maxOf { it.bottom }
    }

    /**
     * Where a try's icon rows leave it: the main's size, the second value's line and, above the
     * name, the name's capitals' top; the second row's shift and the main icons' shift up.
     */
    private class Head {
        var m = 0
        var baseline = 0
        var aboveTop = 0
        var shift = 0.0
        var shiftUp = 0.0
    }

    /**
     * Header's fit of fields in one cell and style. For the Same-for-all search, which fits the
     * same few kinds of pair beside thousands of icon sets, it also runs in search mode
     * ([least], [memberFits]): a try's fit from the point where no icon is read any more is kept
     * by the state the head leaves ([memo]), so a group of sets that reaches a state another
     * reached fits at once.
     */
    private class Fitter(
        private val cell: Cell,
        private val style: FieldStyle,
        private val le: LayoutEnv,
    ) {
        /** In search mode: the fits by kind of pair and state, the icon place left out. */
        private var memo: LongMap<HeaderFit>? = null

        /** In search mode: each kind of pair's try, by its sizes ([tryKey]); one step a search. */
        private var tries = LongMap<Try>()

        /** In search mode: the tries [fitOne] has fitted, head and all. */
        private var tryFits = 0

        /** In search mode: the icons of the group being fitted, read instead of [Field]'s. */
        private var pinned: Icons? = null

        /** In search mode: the kind of pair being fitted, an index of [SAME_PAIRS]. */
        private var pairAt = 0

        /** Whether a kept fit gets the icon place of the group that reaches it: for the tests. */
        private var exactPlace = true

        /** What this fitter did in search mode. */
        val work = SearchWork()

        /** The icons of the field fitted last ([iconsOf]), and what the fit reads of them. */
        private var iconsMain: List<IconId>? = null
        private var iconsSecond: IconId? = null
        private var icons: Icons? = null
        private val row = cell.m
        private val box = row.iconBox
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
         * The least main of the widest kinds of pair beside the groups of [members], at Secondary
         * size [step]: the one main size of the cell. A kind of pair whose state reads no icon
         * ([stateReadsIcons]) is fitted beside one group of each class only. A group whose plain
         * try reaches a state another group's plain try reached gets that group's main, where
         * the fit was that one try alone: it read nothing else.
         */
        fun least(members: Members, step: Int): Int {
            memo = LongMap()
            tries = LongMap()
            exactPlace = false
            val plain = LongMap<Int>()
            var least = Int.MAX_VALUE
            SAME_PAIRS.forEachIndexed { p, pair ->
                pairAt = p
                val all = stateReadsIcons(pair.zone)
                val n = if (all) members.icons.size else members.classes.size
                for (k in 0 until n) {
                    val x = if (all) k else members.classes[k]
                    work.members++
                    val f = template(pair, members.count[x], members.hasSecond[x])
                    val ic = members.icons[x]
                    pinned = ic
                    work.heads++
                    head(tryAt(f, step, true, step, false), ic, scratch)
                    val h = scratch
                    val key = stateKey(f, step, own = false, h.m, h.baseline, h.aboveTop)
                    val kept = if (key == NO_KEY) null else plain[key]
                    val main = kept ?: run {
                        val calls = tryFits
                        val fit = fitC(f, step, noCap = true)
                        work.fits++
                        // Only where the fit was the plain try alone does its state decide it.
                        if (key != NO_KEY && tryFits - calls == 1) plain[key] = fit.main
                        fit.main
                    }
                    least = min(least, main)
                }
            }
            pinned = null
            memo = null
            return least
        }

        /**
         * The fit of kind of pair [p] beside each group of [members] at Secondary size [step],
         * each with its own group's icon place: for the tests.
         */
        fun memberFits(members: Members, p: Int, step: Int): List<HeaderFit> {
            memo = LongMap()
            tries = LongMap()
            exactPlace = true
            pairAt = p
            val pair = SAME_PAIRS[p]
            val fits = members.icons.indices.map { x ->
                pinned = members.icons[x]
                fitC(template(pair, members.count[x], members.hasSecond[x]), step, noCap = true)
            }
            pinned = null
            memo = null
            return fits
        }

        /**
         * Whether a try's state reads the icons beside a second value with a chip or not
         * ([chip]): above the name the icon rows place the name, and below it a chip's icon may
         * lower its line. Below the name a second value without a chip keeps its line, and the
         * main its size, whatever the icon rows do: only the second icon's place and the main
         * icons' shift differ, and the fit only reports them. It is the head's own condition.
         */
        private fun stateReadsIcons(chip: Boolean): Boolean = above || chip

        /** The fields of each kind of pair, by count of main icons and second icon. */
        private val templates = arrayOfNulls<Field>(SAME_PAIRS.size * MAX_PROBE_ICONS * 2)

        /**
         * A field of kind of pair [pair] beside [count] main icons and a second icon or not: in
         * search mode the fit reads its texts and its counts, and the icons of the group.
         */
        private fun template(pair: SamePair, count: Int, hasSecond: Boolean): Field {
            val at = (pairAt * MAX_PROBE_ICONS + count) * 2 + if (hasSecond) 1 else 0
            return templates[at] ?: run {
                val icons = List(count) { IconIds.SPEED }
                probe(ProbeSet(icons, if (hasSecond) IconIds.SPEED else null), pair)
            }.also { templates[at] = it }
        }

        /** The try of [f] at these sizes; in search mode kept per kind of pair. */
        private fun tryAt(f: Field, step: Int, noCap: Boolean, sStep: Int, own: Boolean): Try {
            if (memo == null) return tryOf(f, step, noCap, sStep, own)
            val key = tryKey(f, sStep, own)
            return tries[key] ?: tryOf(f, step, noCap, sStep, own).also { tries[key] = it }
        }

        /** A try's key in search mode, where the step and the cap stay the same. */
        private fun tryKey(f: Field, sStep: Int, own: Boolean): Long =
            (((pairAt * 2L + (if (f.secondIcon != null) 1 else 0)) * 64 + (sStep + 32)) * 2) +
                if (own) 1 else 0

        /**
         * A try's state in search mode, packed: the kind of pair, the counts, the try's sizes,
         * and where the head left the main, the second value's line and the name. [NO_KEY] where
         * a number would not fit its bits: that try is not kept.
         */
        private fun stateKey(f: Field, sStep: Int, own: Boolean, m: Int, b: Int, top: Int): Long {
            val n = f.icons.size
            val s = sStep + 32
            val bl = b + KEY_SPAN / 2
            val t = if (above) top + 1 else 0
            if (n !in 0 until 4 || s !in 0 until 64 || m !in 0 until KEY_SPAN) return NO_KEY
            if (bl !in 0 until KEY_SPAN || t !in 0 until KEY_SPAN) return NO_KEY
            var key = pairAt.toLong()
            key = key * 4 + n
            key = key * 2 + (if (f.secondIcon != null) 1 else 0)
            key = key * 64 + s
            key = key * 2 + (if (own) 1 else 0)
            key = key * KEY_SPAN + m
            key = key * KEY_SPAN + bl
            key = key * KEY_SPAN + t
            return key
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

        /** The head's answer for the try asked last: reused, read at once. */
        private val scratch = Head()

        /** The try of [f] at [step], its second value at [sStep]: see [Try]. */
        fun tryOf(f: Field, step: Int, noCap: Boolean, sStep: Int, own: Boolean): Try {
            val n = row.valueSize
            val full = row.labelLines < 2
            val room = full || own
            val cap = if (style.mainSize == MainSize.SAME && !noCap) {
                sameC(cell, style, step, le)
            } else {
                n
            }
            val share = JsMath.floor(n * rules.mainShare(step))
            val m0 = minOf(ValueRun.aloneSize(cell, f.main, le), share, cap)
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
            val k = box / ICON_UNITS
            // The second value's line, its icon in the main icons' column.
            val capsTop = if (above) lines[0] else lines[1]
            val dx = iconDx(cell, style, le)
            val iconX = row.iconLeft + dx
            val left = if (f.secondIcon != null) {
                iconX + box + rules.iconGap(le.tokens)
            } else {
                row.iconLeft
            }
            // Above, the second value's ink bottom below its line, and where its text runs.
            var descent = 0.0
            var sx0 = 0.0
            var sx1 = 0.0
            if (above) {
                val txt0 = f.second ?: NO_NUMBER
                if (!chip) {
                    descent = le.metrics.text(ValueRun.face(font), s.toDouble(), txt0).descent
                }
                val sw = (if (chip) chipEm(checkNotNull(f.zone)) else em(txt0, font)) * s
                val rightA = style.side == Side.RIGHT
                sx0 = if (rightA) cell.inkRight - sw else left.toDouble()
                sx1 = if (rightA) cell.inkRight.toDouble() else left + sw
            }
            return Try(
                n = n,
                full = full,
                room = room,
                m0 = m0,
                chip = chip,
                font = font,
                sdh = sdh,
                sv = sv,
                s = s,
                k = k,
                capsTop = capsTop,
                dx = dx,
                iconX = iconX,
                left = left,
                baseline0 = JsMath.round(capsTop + s * sdh),
                place = if (above) SecondIconPlace.RULES else rules.secondIconPlace,
                // The main icons' centre on the name.
                names = lines[0] + row.caps / 2.0 + row.iconDy,
                // One place per cell, clear of every pair: 3 px between the tallest shapes and
                // 1 px between the marks that reach furthest, each shape centred.
                fixedApart = max(
                    ROW_CLEAR + TALLEST_SHAPE * k,
                    MARK_ROW_CLEAR + (INK_BELOW_SHAPE + INK_ABOVE_SHAPE) * k,
                ),
                descent = descent,
                sx0 = sx0,
                sx1 = sx1,
            )
        }

        /**
         * Where the icon rows leave try [t] beside icons [ic], into [h]: the main's size, the
         * second value's line, above the name the name's capitals' top, and the second row's and
         * the main icons' shifts. It reads the icons; nothing after it does but their place.
         */
        fun head(t: Try, ic: Icons, h: Head) {
            val k = t.k
            val mTop = ic.mTop
            val mBottom = ic.mBottom
            val mTopInk = ic.mTopInk
            val mBottomInk = ic.mBottomInk
            val secInk = ic.secInk
            val secShape = ic.secShape
            var m = t.m0

            // Both icon rows keep the main icons' size: the first keeps 6 px from the card's
            // top, and where the rows come closer than 3 px they move apart. The shapes keep
            // these clears; a mark only stays in the card and off the other row's ink.
            var shift = 0.0
            var shiftUp = 0.0
            if (!above) {
                val y1 = mainY(lines[0])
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
                if (!t.chip || rules.chipIconOnRow) shift = max(shift, rules.secondIconDrop)
            }

            var baseline = t.baseline0
            var iconY = iconYAt(t, ic, shift, shiftUp, baseline)
            if (above) {
                val by = max(
                    TOP_CLEAR - (iconY + secShape.top * k),
                    MARK_CLEAR - (iconY + secInk.top * k),
                )
                if (by > 0) {
                    baseline += JsMath.ceil(by)
                    iconY = iconYAt(t, ic, shift, shiftUp, baseline)
                }
            } else if (t.chip) {
                val mainIconsY = mainY(lines[0]) - shiftUp
                val shapes = mainIconsY + mBottom * k + ROW_CLEAR - (iconY + secShape.top * k)
                val marks = if (rules.marksMoveRows) {
                    mainIconsY + mBottomInk * k + MARK_CLEAR - (iconY + secInk.top * k)
                } else {
                    Double.NEGATIVE_INFINITY
                }
                val by = max(shapes, marks)
                if (by > 0) {
                    baseline += JsMath.ceil(by)
                    iconY = iconYAt(t, ic, shift, shiftUp, baseline)
                }
            }
            // A lowered chip that would reach the main's digits: the main gives up a few px.
            if (!t.room && !above && t.chip && baseline + BESIDE_CLEAR > cell.baseline - m * dh) {
                val least = JsMath.floor(t.n * rules.leastShare)
                m = max(least, min(m, JsMath.floor((cell.baseline - baseline - BESIDE_CLEAR) / dh)))
            }

            // Above: where the name's capitals start, as far as the icon rows need.
            var aboveTop = 0
            if (above) {
                // The name under the second value, with the gap two header lines have, and 3 px
                // of clear ink between the icon rows; spaced from the second value's ink.
                val secBottom = if (t.chip) baseline.toDouble() else baseline + max(0.0, t.descent)
                var lt = max(lines[1], JsMath.ceil(secBottom) + (lines[1] - lines[0] - row.caps))
                val clear = mainY(lt) + mTop * k - (iconY + secShape.bottom * k)
                val clearInk = mainY(lt) + mTopInk * k - (iconY + secInk.bottom * k)
                val apart = max(ROW_CLEAR - clear, markApart(MARK_CLEAR - clearInk))
                if (apart > 0) lt += JsMath.ceil(apart)
                // The second value's text runs over the later main icons: 3 px clear there too.
                for (i in ic.mainShape.indices) {
                    val bx = row.iconLeft + i * (box + rules.iconPairGap) + t.dx
                    if (bx < t.sx1 && bx + box > t.sx0) {
                        val c2 = mainY(lt) + ic.mainShape[i].top * k - secBottom
                        val c2Ink = mainY(lt) + ic.mainInk[i].top * k - secBottom
                        val apart = max(ROW_CLEAR - c2, markApart(MARK_CLEAR - c2Ink))
                        if (apart > 0) lt += JsMath.ceil(apart)
                    }
                }
                aboveTop = lt
            }
            h.m = m
            h.baseline = baseline
            h.aboveTop = aboveTop
            h.shift = shift
            h.shiftUp = shiftUp
        }

        /**
         * The second icon's top for try [t] beside icons [ic] with the second value's line at
         * [baseline], the rows shifted by [shift] and the main icons up by [shiftUp].
         */
        fun iconYAt(t: Try, ic: Icons, shift: Double, shiftUp: Double, baseline: Int): Double {
            val k = t.k
            val s = t.s
            val sdh = t.sdh
            val secShape = ic.secShape
            return if (t.place == SecondIconPlace.FIXED) {
                t.names + t.fixedApart - (secShape.top + secShape.bottom) / 2 * k
            } else if (t.place == SecondIconPlace.ON_VALUE) {
                // On the digits' centre, lowered only as far as the rows need.
                val centre = baseline - (s * sdh) / 2
                val y = centre - (secShape.top + secShape.bottom) / 2 * k
                val mainY = t.names - box / 2.0 - shiftUp
                val shapes = mainY + ic.mBottom * k + ROW_CLEAR - (y + secShape.top * k)
                val marks = mainY + ic.mBottomInk * k + MARK_ROW_CLEAR - (y + ic.secInk.top * k)
                y + max(0.0, max(shapes, marks))
            } else if (t.chip && !rules.chipIconOnRow) {
                baseline - (s * sdh) / 2 - (k * (secShape.top + secShape.bottom)) / 2
            } else {
                val centre = shift + (t.baseline0 - t.capsTop - row.caps) / 2.0
                NameLines.iconTop(cell, t.capsTop.toDouble(), centre) + (baseline - t.baseline0)
            }
        }

        /** The top of a main icon's box on the label line whose capitals start at [l]. */
        private fun mainY(l: Int): Double = l + row.caps / 2.0 + row.iconDy - box / 2.0

        /**
         * One try: the main at its share of the native size at [step], the second value at
         * Secondary size [sStep]. [own]: the main makes room for the header in a half-width cell.
         * In the narrow face the second value's digits are as tall as the value face's would be.
         */
        fun fitOne(f: Field, step: Int, noCap: Boolean, sStep: Int, own: Boolean): HeaderFit {
            val t = tryAt(f, step, noCap, sStep, own)
            val ic = pinned ?: iconsOf(f)
            if (memo != null) {
                work.heads++
                tryFits++
            }
            head(t, ic, scratch)
            var m = scratch.m
            var baseline = scratch.baseline
            val aboveTop = if (above) scratch.aboveTop else null
            val shift = scratch.shift
            val shiftUp = scratch.shiftUp
            val m0 = t.m0
            val full = t.full
            val room = t.room
            val chip = t.chip
            val font = t.font
            val sdh = t.sdh
            val sv = t.sv
            val s = t.s
            val iconX = t.iconX
            val left = t.left
            var labelTop: Int? = null
            fun secIconY(): Double = iconYAt(t, ic, shift, shiftUp, baseline)
            var iconY = secIconY()

            // From here on the fit reads no icon: only how many main icons there are and whether
            // the second value has one. The second icon's place and the main icons' shift up are
            // reported, never read. A search keeps what follows per state ([memo]).
            val key = if (memo == null) NO_KEY else {
                stateKey(f, sStep, own, m, baseline, scratch.aboveTop)
            }
            if (key != NO_KEY) memo?.get(key)?.let { hit ->
                if (!exactPlace) return hit
                // The kept fit with this group's icon place.
                val second = hit.second ?: return hit.copy(shiftUp = shiftUp)
                baseline = second.baseline
                return hit.copy(shiftUp = shiftUp, second = second.copy(iconY = secIconY()))
            }
            if (memo != null) work.tails++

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
                        ).also { keep(key, it) }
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
            ).also { keep(key, it) }
        }

        /** What the fit reads of [f]'s icons, kept for the next ask: see [Icons]. */
        fun iconsOf(f: Field): Icons {
            val kept = icons
            if (kept != null && iconsMain === f.icons && iconsSecond == f.secondIcon) return kept
            val second = f.secondIcon ?: IconIds.SPEED
            return Icons(
                main = MainInks(
                    ink = mainInks(f.icons, f.secondIcon, ::ink),
                    shape = mainInks(f.icons, f.secondIcon, ::shape),
                ),
                secInk = ink(second),
                secShape = shape(second),
            ).also {
                icons = it
                iconsMain = f.icons
                iconsSecond = f.secondIcon
            }
        }

        /** Keeps [fit] by its state [key] in search mode. */
        private fun keep(key: Long, fit: HeaderFit) {
            if (key != NO_KEY) memo?.set(key, fit)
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

        private fun ink(id: IconId): InkBox = inkOf(id, le)

        private fun shape(id: IconId): InkBox = shapeOf(id, le, rules)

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
