package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.BoldStroke
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.FitKey
import com.alex.karoo.doppio.app.core.field.ICON_UNITS
import com.alex.karoo.doppio.app.core.field.InkBox
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.field.ZoneBar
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
 * icon's top-left corner ([iconX], [iconY]), the room from [left] to [right], set against
 * [right] (Header's second value always stands on the right, KE-99, KE-114), its [baseline] and
 * the [font] it is drawn in. [valueSize] is the size of the value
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
 * A main without a number beside a second value (Keep second) keeps the pair's header and second
 * value, "--" without a number too, and draws the words where the main goes.
 */
internal object HeaderLayout : FieldLayout {
    private const val NO_NUMBER = "--"

    /**
     * The [FitKey.part] of a fit both lines share ([SecondaryRules.linesAlike]), and what is added
     * for a field with a bar of its own: its average is kept where a plain pair's is dropped.
     */
    private const val ALIKE = 1
    private const val OWN_BAR = 2

    /** `FitInfo.step` of a fit whose second value is dropped with its icon. */
    private const val DROPPED = 4

    /** The tallest shape of the icons, the bolt, in [ICON_UNITS]: the fixed place reads it. */
    internal const val TALLEST_SHAPE = 33.84

    /** The least clear px between one row's marks and the other row's ink. */
    private const val MARK_ROW_CLEAR = 1.0

    /** The clear px the icons keep from the card's top, and between two rows of ink. */
    private const val TOP_CLEAR = 6
    internal const val ROW_CLEAR = 3

    /**
     * The clear px a mark keeps from the card's top: the icons are placed by their shapes
     * ([IconInk.shapeOf]), which keep [TOP_CLEAR] and [ROW_CLEAR], and a mark only stays in the
     * card. No mark moves a row.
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

    /** The narrowest main, so the largest. */
    private const val ONE_DIGIT = "0"

    override fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan {
        if (AverageTitleLayout.has(spec)) return AverageTitleLayout.plan(spec, le)
        val values = spec.content
        val second = (values as? FieldContent.Values)?.second
        require(values is FieldContent.Values && second != null) {
            "HeaderLayout plans a pair, not $values"
        }
        val main = values.main
        val fitText = if (main is MainText.Text) main.text else values.nameProbe?.main ?: NO_NUMBER
        val field = Field.of(values, fitText, spec.style)
        val fit = fitted(spec, values, field, le)
        val cell = spec.cell

        val mainOps = when (main) {
            is MainText.Words -> {
                // Keep second: where the words leave the cell, the field falls back to Native.
                val stroke = if (field.zone == null) secondStroke(spec.style, fit) else 0.0
                val baseline = wordsBaseline(cell, main.text, fit, le, stroke)
                    ?: return EmptyLayout.plan(spec, le)
                listOf(EmptyLayout.wordsOp(main.text, cell, le, baseline))
            }
            is MainText.Text, MainText.Dashes -> ValueRun.place(
                text = if (main is MainText.Text) main.text else NO_NUMBER,
                size = fit.main,
                anchor = Anchor.RIGHT,
                x = cell.valueRight,
                baseline = cell.baseline.toDouble(),
                role = BarPlace.mainRole(values, spec.style),
                le = le,
                bold = RunBold.main(spec.style, fit.main),
            )
        }
        // A main with more digits can be smaller, and the line under the name then stands lower. A
        // zone bar, the second value's or the field's own, stands where it does under the largest
        // main, one digit (KE-206).
        val line = if (field.bar == null && values.bar == null || fit.second == null) {
            fit.second
        } else {
            val rules = spec.style.secondaryRules.ofOneDigit
            val one = spec.copy(style = spec.style.copy(secondaryRules = rules))
            fitted(one, values, Field.of(values, ONE_DIGIT, one.style), le).second
        }
        val placed = line?.let { inRidersFont(it, field, second, spec.style, le) }
        val shown = placed?.let { shown(field, second, it) }
        val bar = values.bar?.takeIf { placed != null }
        val nameOver = fit.name.lines.first().takeUnless { fit.above }
        val header = headerOps(cell, values, fit, spec.style, le)
        val ops = header + mainOps +
            placed?.let {
                val text = checkNotNull(shown)
                val icon = header.filterIsInstance<DrawOp.Icon>().firstOrNull()
                secondOps(cell, spec.style, field, second, it, text, nameOver, icon, le)
            }.orEmpty() +
            bar?.let {
                val box = BarPlace.onLine(cell, checkNotNull(placed), spec.style, nameOver, le)
                BarDrawing.ops(box, it, spec.style, le)
            }.orEmpty()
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
                sameSize = null,
                cellExact = cell.exact,
                secondBaseline = placed?.baseline?.toDouble(),
                labelTop = fit.labelTop?.toDouble(),
                iconY = placed?.iconY,
            ),
            headerBandPx = 0,
        )
    }

    /**
     * How far Header's icon column moves, to the whole px, so that the icons' ink starts at the
     * cell's right inset, as Baseline's does ([SecondaryRules.baselineInkAtInset]); the second
     * value after its icon moves with it.
     */
    internal fun iconDx(cell: Cell, le: LayoutEnv): Int {
        val ink = cell.m.iconLeft + le.tokens.proposal.iconInkLeft * cell.m.iconBox / ICON_UNITS
        return JsMath.round(cell.m.rightInset - ink)
    }

    /** Where icon [i] of [icons] stands in Header's icon rows ([NameLines.iconX]). */
    internal fun iconX(
        cell: Cell,
        icons: List<IconId>,
        i: Int,
        style: FieldStyle,
        le: LayoutEnv,
    ): Double {
        val dx = iconDx(cell, le).toDouble()
        return NameLines.iconX(cell, icons, i, style.secondaryRules.iconPairGap, dx, le)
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
        val y = NameLines.iconY(cell, capsTop, shift)
        val icons = values.icons.mapIndexed { i, id ->
            val x = iconX(cell, values.icons, i, style, le)
            DrawOp.Icon(id, x, y, cell.m.iconBox.toDouble(), role)
        }
        // Header plans pairs only: the name is a pair's.
        return icons + fit.name.lines.map { it.op(ColourRole.Name) }
    }

    /**
     * The second value's icon and value. A held one keeps the place of its last value and draws
     * "--"; a missing one is "--", never a chip. A zone bar stays for both, every part empty
     * ([BarPlace.ofZone]), clear of [nameOver], the name where that is over it, and with no icon
     * of its own beside it clear of [mainIcon] too. Its icon is the second value's colour unless
     * the value is not live.
     */
    private fun secondOps(
        cell: Cell,
        style: FieldStyle,
        field: Field,
        second: Second,
        placed: HeaderSecond,
        text: String,
        nameOver: NameLine?,
        mainIcon: DrawOp.Icon?,
        le: LayoutEnv,
    ): List<DrawOp> {
        val role = when (second) {
            is Second.Text -> if (second.live) ColourRole.Secondary else ColourRole.IdleIcon
            is Second.Zone -> if (second.live) ColourRole.Secondary else ColourRole.IdleIcon
            is Second.Missing, is Second.Held -> ColourRole.Secondary
        }
        val icon = field.secondIcon?.takeUnless { field.hidesIcon(style) }?.let {
            val box = cell.m.iconBox.toDouble()
            DrawOp.Icon(it, placed.iconX.toDouble(), placed.iconY, box, role)
        }
        val anchor = Anchor.INK_RIGHT
        val x = placed.right
        val baseline = placed.baseline.toDouble()
        val zone = field.zone
        val value = if (field.bar != null) {
            val line = BarPlace.atEnd(placed, style, nameOver, le)
            val over = mainIcon?.takeIf { field.hidesIcon(style) }
            // Under the bar the main icons stand by their boxes, over it by their shapes.
            val box = over?.let { line.clearOf(it, le, byShape = nameOver != null) } ?: line
            BarDrawing.ops(box, field.bar, style, le)
        } else if (zone != null && text != NO_NUMBER) {
            val chip = ChipGeometry.of(zone, placed.size, le)
            ZoneChip.ops(zone, chip, chip.at(anchor, x, baseline))
        } else {
            ValueRun.place(
                text, placed.size, anchor, x, baseline, ColourRole.Secondary, le,
                bold = RunBold.second(style, placed.size), font = placed.font,
            )
        }
        return listOfNotNull(icon) + value
    }

    /**
     * The second value's text as drawn: the live text, whole or without its decimals as the fit
     * says, or "--" where it has no number. A fit is kept per shape of the text, so it holds no
     * text.
     */
    private fun shown(field: Field, second: Second, placed: HeaderSecond): String {
        if (second is Second.Held || second is Second.Missing) return NO_NUMBER
        val live = field.second ?: NO_NUMBER
        return if (placed.step == 1) live else ValueRun.least(live)
    }

    /**
     * [placed] in the rider's font for a missing zone. It is fitted as its chip, which has no
     * font, yet it draws the "--" that every missing second value has: in the narrow face at the
     * size whose digits are as tall as the chip's text, as [Fitter.fitOne] sets them (KE-155).
     */
    private fun inRidersFont(
        placed: HeaderSecond,
        field: Field,
        second: Second,
        style: FieldStyle,
        le: LayoutEnv,
    ): HeaderSecond {
        val chip = second is Second.Missing && field.zone != null && field.bar == null
        if (!chip || style.secondaryFont != SecondaryFont.NARROW) return placed
        val type = le.tokens.type
        val size = placed.valueSize * type.number.digitHeight / type.label.capsRatio
        return placed.copy(size = JsMath.round(size), font = SecondaryFont.NARROW)
    }

    /** The outline of Bold second value at the size [fit] draws the second value, or 0.0. */
    private fun secondStroke(style: FieldStyle, fit: HeaderFit): Double =
        fit.second?.let { BoldStroke.stroke(style.secondBold, it.size) } ?: 0.0

    /**
     * Where the words of a main without a number sit beside a second value: as all words do,
     * but 4 px under the header where a tall second value reaches their ink. `null` where they
     * would then come closer than 2 px to the border: the field falls back to Native. A second
     * value below the name drawn with an outline [stroke] px wide reaches half of it lower.
     * Internal, not private, for the hand test of Keep second: no recorded case moves the words.
     */
    internal fun wordsBaseline(
        cell: Cell,
        text: String,
        fit: HeaderFit,
        le: LayoutEnv,
        stroke: Double = 0.0,
    ): Double? {
        val placed = fit.second
        val line = if (placed != null && !fit.above) placed.baseline + stroke / 2 else 0.0
        val name = if (fit.above) checkNotNull(fit.labelTop) + cell.m.caps else 0
        val head = max(line, name.toDouble())
        val box = le.metrics.text(Face.LABEL, EmptyLayout.wordsSize(text, cell, le), text)
        val native = EmptyLayout.baseline(cell, le)
        if (native - box.ascent >= head + WORDS_CLEAR) return native.toDouble()
        val baseline = JsMath.ceil(head + WORDS_CLEAR + box.ascent)
        val floor = cell.m.h - le.tokens.page.borderWidth - BORDER_CLEAR
        return if (baseline + box.descent > floor) null else baseline.toDouble()
    }

    // The fit.

    /**
     * What a fit reads of a field. [second] `null`: none, fitted as "--". [zone] is set where the
     * second value is fitted as a chip. [bar]: the zone is drawn as this bar, which takes the
     * whole line whatever its word is; the text is then the chip's without its tenth. [ownBar]:
     * the field has a bar of its own beside the second value ([FieldContent.Values.bar]).
     */
    private class Field(
        val name: FieldName,
        val icons: List<IconId>,
        val main: String,
        val second: String?,
        val secondIcon: IconId?,
        val zone: Second.Zone?,
        val bar: ZoneBar? = null,
        val ownBar: Boolean = false,
    ) {
        /** Its share of the [FitKey.part]. */
        val part: Int get() = if (ownBar) OWN_BAR else 0

        /**
         * Whether the icon of the second value is left out ([FieldStyle.secondIcon]): beside a bar
         * in place of that value. Its lines stand as with the icon, so a card without it is level
         * with the next one: only the bar is wider.
         */
        fun hidesIcon(style: FieldStyle): Boolean =
            !style.secondIcon && bar != null

        companion object {
            /** The field of [values] in [style], its second value as [fitSecond] has it. */
            fun of(values: FieldContent.Values, main: String, style: FieldStyle): Field {
                val bar = BarPlace.ofZone(values.second, style)
                fun of(text: String?, icon: IconId?, zone: Second.Zone?) =
                    Field(
                        values.name, values.icons, main, text, icon, zone, bar,
                        ownBar = values.bar != null,
                    )
                return when (val second = fitSecond(values)) {
                    is Second.Text -> of(second.text, second.icon, null)
                    is Second.Zone -> {
                        val zone = if (bar == null) second else second.copy(tenth = null)
                        of(ChipGeometry.text(zone), zone.icon, zone)
                    }
                    is Second.Missing, is Second.Held, null -> of(null, null, null)
                }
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
        if (wrap) return fittedOn(spec, values, field, le)
        // Both lines are fitted on the second value's shape, every digit a 0, whose round bottom
        // reaches lowest: above the name the fit reads how far the text reaches below its line,
        // and the main, the name and the icons then hold their places while the value ticks. What
        // is drawn is the live text, at the size and on the line the fit gave ([shown]). An
        // average beside a bar of its own counts as three digits, so the bar keeps its place.
        val second = field.second
        val shaped = if (second != null && field.zone == null) {
            val shape =
                FitKey.shapeOf(if (values.bar != null) BarPlace.averageShape(second) else second)
            Field(
                field.name, field.icons, field.main, shape, field.secondIcon, zone = null,
                ownBar = field.ownBar,
            )
        } else {
            field
        }
        if (alike) {
            val key = FitKey.of<HeaderFit>(
                le, this, spec, values, shaped.main, shaped.second ?: NO_NUMBER,
                shaped.secondIcon, shaped.zone, part = ALIKE + shaped.part,
            )
            return le.cache.of(key) { alike(spec, values, shaped, le) }
        }
        return fittedOn(spec, values, shaped, le)
    }

    /**
     * [f] in [spec] alike in both lines ([SecondaryRules.linesAlike]): each line's own fit gives
     * its step down and main; the second value takes the larger step down, the main the smaller
     * size at that step, and the field's own line is fitted at both ([Fitter.fitAt]), so the
     * second value finds its place against the main it is drawn with. Where a line drops the
     * second value the mains are shared alone.
     *
     * Where a line keeps a "/" only under the least step ([keptUnder]), each line keeps its own
     * fit (KE-207): the other one has room for a larger second value. So it is with the average
     * beside a bar of the field's own (KE-223).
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
        if (fits.values.any { keptUnder(it, style) }) return own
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

    /**
     * How many sizes a second value comes down from the rider's own to
     * [SecondaryRules.leastStep]: none where the rider's own is that size or a smaller one.
     */
    private fun leastDown(style: FieldStyle): Int =
        style.secondarySize - min(style.secondarySize, style.secondaryRules.leastStep)

    /** Whether [fit] keeps its second value at a size under the least step of [style]. */
    private fun keptUnder(fit: HeaderFit, style: FieldStyle): Boolean =
        fit.second != null && fit.stepDown > leastDown(style)

    /** The fit of [field] in [spec]'s own style alone, kept per [FitKey]. */
    private fun fittedOn(
        spec: FieldSpec,
        values: FieldContent.Values,
        field: Field,
        le: LayoutEnv,
    ): HeaderFit {
        val key = FitKey.of<HeaderFit>(
            le, this, spec, values, field.main, field.second ?: NO_NUMBER, field.secondIcon,
            field.zone, part = field.part,
        )
        return le.cache.of(key) {
            Fitter(spec.cell, spec.style, le).fitC(field, spec.style.secondarySize)
        }
    }

    /** Header's fit of fields in one cell and style. */
    private class Fitter(
        private val cell: Cell,
        private val style: FieldStyle,
        private val le: LayoutEnv,
    ) {
        /** The icons [inks] belong to: a fit tries one field at several sizes. */
        private var inksIcons: List<IconId>? = null
        private var inksSecond: IconId? = null
        private var inks: Pair<List<InkBox>, List<InkBox>> = emptyList<InkBox>() to emptyList()
        private val row = cell.m
        private val dh = le.tokens.type.number.digitHeight
        private val rules = style.secondaryRules
        private val above = style.line == Line.ABOVE && style.longNames != LongNames.WRAP
        private val mode = NameMode.of(style.longNames)
        private val half = row.labelLines >= 2

        /** How far the legends of [f]'s main icons reach past their boxes, in px (KE-141). */
        private fun legendsOf(f: Field): Double =
            NameLines.legendsPx(cell, f.icons, f.icons.size, le)

        /**
         * [f]'s name in [mode], on the first line or at [capsTop]. Where even its last short form
         * is wider than its room it gets smaller text, as in Baseline: at full size it would run
         * over the main icons (KE-155). Not in [NameMode.WRAP], which has two lines for it.
         */
        private fun nameOptions(
            mode: NameMode,
            f: Field,
            topLine: Boolean = false,
            capsTop: Double? = null,
        ) = HeaderOptions(
            mode, rules.iconPairGap, topLine, capsTop,
            noOverflow = mode != NameMode.WRAP, legends = legendsOf(f),
        )

        /** Whether [f]'s second value has a glyph that reaches below its line. No chip has one. */
        private fun reachesUnder(f: Field): Boolean =
            f.zone == null &&
                f.second.orEmpty().any { ValueRun.descends(it, le, style.secondaryFont) }

        /** The capitals' tops of the header's two lines. Full width has no second name line. */
        private val lines: List<Int> = row.capsTop2
            ?: listOf(row.capsTop1, row.capsTop1 + JsMath.round(row.labelSize * FULL_PITCH))

        /**
         * The fit at Secondary size [step] of the style's rules. Half-width cells keep the plain
         * fit unless it puts the second value beside the main's top; there, and at full width,
         * the main makes room for the header, never under [FULL_FLOOR] times the second value,
         * which first steps down a size at a time, never below [SecondaryRules.leastStep] or the
         * rider's own step under it, then loses its decimals, then drops with its icon. A text
         * that reaches under its line, one with a "/", takes room from the main that no other
         * does: it comes down to the smallest size there is before it is dropped (KE-207). So
         * does the average beside a bar of the field's own: a name with a tail, a Q or an Ę, takes
         * such room too, and the bar would go with the average (KE-223).
         */
        fun fitC(f: Field, step: Int): HeaderFit {
            val plain = fitOne(f, step, step, own = false)
            // Above the name the plain fit drops what has no room, or the tenth of a temperature; a
            // card tries smaller ones first.
            val whole = plain.second?.text?.let { it != f.second && it.endsWith('°') } == true
            val lost = (plain.second == null || whole) && rules.leastStep < 0
            if (half && !plain.beside && !lost) return plain
            val r = if (half) fitOne(f, step, step, own = true) else plain
            val txt = f.second ?: NO_NUMBER
            // The tries, from the rider's own size down to the least, or that size alone below it,
            // and from there to the smallest.
            val last = leastDown(style)
            val smallest = max(last, step - SecondaryRules.SMALLEST)
            val tries = arrayOfNulls<HeaderFit>(smallest + 1)
            tries[0] = r
            fun at(i: Int): HeaderFit =
                tries[i] ?: fitOne(f, step, step - i, half).also { tries[i] = it }
            fun ok(q: HeaderFit): Boolean {
                val s = q.second ?: return false
                return q.main >= FULL_FLOOR * s.valueSize
            }
            fun first(downs: IntRange): Int =
                downs.firstOrNull { ok(at(it)) && at(it).second?.text == txt }
                    ?: downs.firstOrNull { ok(at(it)) } ?: -1
            var i = first(0..last)
            if (i < 0 && (f.ownBar || reachesUnder(f))) i = first(last + 1..smallest)
            val noTenth = i < 0 || at(i).second?.text != txt
            if (whole && !plain.beside && noTenth) return plain
            if (i > 0) return at(i).copy(stepDown = i)
            if (i == 0) return r
            // Dropped: the name on the first line, the main as it would be without the second.
            val options = nameOptions(mode, f, topLine = true)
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
                name = nameIn(f, options),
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
            val plain = fitOne(f, step, step - down, own = false, most = most)
            if (half && !plain.beside) return plain.copy(stepDown = down)
            if (!half) return plain.copy(stepDown = down)
            return fitOne(f, step, step - down, own = true, most = most).copy(stepDown = down)
        }

        /**
         * One try: the main at its share of the native size at [step], the second value at
         * Secondary size [sStep] on the style's line. [own]: the main makes room for the header in
         * a half-width cell. [most]: the most the main may take.
         */
        private fun fitOne(
            f: Field,
            step: Int,
            sStep: Int,
            own: Boolean,
            most: Int = Int.MAX_VALUE,
        ): HeaderFit {
            val t = Try(f, step, sStep, own, most)
            return if (above) aboveName(t) else belowName(t)
        }

        /** The sizes and the ink of one try ([fitOne]), the same on both lines. */
        private inner class Try(
            val f: Field,
            step: Int,
            sStep: Int,
            val own: Boolean,
            most: Int,
        ) {
            val full = row.labelLines < 2

            /** Whether the main makes room for the header. */
            val room = full || own

            /**
             * The main before it makes room for the header. Alone, its outline reaches half of
             * itself past its advance box's left edge.
             */
            val main = minOf(
                ValueRun.aloneSize(cell, f.main, le) { mainStroke(it) / 2 },
                JsMath.floor(row.valueSize * rules.mainShare(step)),
                min(most, row.valueSize),
            )

            /** The second value's text, and the chip it is drawn in, if any. */
            val text = f.second ?: NO_NUMBER
            val chip = f.zone

            /**
             * In the narrow face the second value's digits are as tall as the value face's would
             * be: [digits] is their height in em of its own [size], [valueSize] the size of the
             * value face that is as tall.
             */
            private val narrow = style.secondaryFont == SecondaryFont.NARROW && chip == null
            val font = if (narrow) SecondaryFont.NARROW else SecondaryFont.VALUE
            val digits = if (narrow) le.tokens.type.label.capsRatio else dh
            val valueSize = rules.second(
                sStep, s0 = JsMath.round(row.caps / dh), sMax = JsMath.round(0.5 * row.valueSize),
            )
            val size = if (narrow) JsMath.round(valueSize * dh / digits) else valueSize

            /**
             * Bold second value's outline at the drawn size: its ink reaches half of it further on
             * every side. A chip is no glyph and has none.
             */
            val stroke = if (chip != null) 0.0 else BoldStroke.stroke(style.secondBold, size)

            private val inks = inksOf(f.icons, f.secondIcon)

            /** The shape of each main icon, which it is placed by, and all of them as one. */
            val shapes = inks.second
            val mainShape = hull(shapes)

            /** The main icons' whole ink, marks included. */
            val mainInk = hull(inks.first)
            val secondInk = ink(f.secondIcon ?: IconIds.SPEED)
            val secondShape = shape(f.secondIcon ?: IconIds.SPEED)

            /** The second value's icon stands in the main icons' column. */
            val iconX = row.iconLeft + iconDx(cell, le)

            /**
             * Where the second value's room starts. A Header drawing's legend reaches past the
             * box: the text keeps clear of it. Where the icon is left out the bar starts at the
             * cell's inset, under the main icons.
             */
            val left = if (f.hidesIcon(style)) {
                row.rightInset - BarPlace.AFTER_ICON
            } else if (f.secondIcon != null) {
                val legend = NameLines.legendPx(f.secondIcon, row.iconBox.toDouble(), le)
                iconX + row.iconBox + JsMath.ceil(legend) + rules.iconGap(le.tokens)
            } else {
                row.iconLeft
            }

            /** The width of the second value drawn as [text], in px, without its outline. */
            fun width(text: String = this.text): Double = when {
                f.bar != null ->
                    min(rules.barMost, cell.inkRight - left - BarPlace.AFTER_ICON).toDouble()
                chip != null -> ChipGeometry.em(chip, le) * size
                else -> ValueRun.em(text, le, font = font) * size
            }

            /** Whether the second value, ending at [right], stands over a main of [m] px. */
            fun overMain(m: Int, right: Double): Boolean {
                val w = width()
                return right - w + w > cell.valueRight - ValueRun.em(f.main, le) * m -
                    mainStroke(m) / 2
            }

            /** Whether the second value on baseline [b] reaches down beside a main of [m] px. */
            fun beside(m: Int, b: Int): Boolean =
                !room && b + stroke / 2 + BESIDE_CLEAR > mainInkTop(m)

            /**
             * Where the second value on baseline [b] ends: at the cell's ink edge, 8 px before a
             * main of [m] px it reaches down beside, each value's outline counted. Where the main
             * makes room it always reaches the edge.
             */
            fun right(m: Int, b: Int): Double {
                val edge = cell.inkRight.toDouble()
                if (!beside(m, b)) return edge
                val mainLeft =
                    cell.valueRight - ValueRun.em(f.main, le) * m - mainStroke(m) / 2
                return min(edge, mainLeft - BESIDE_GAP)
            }

            // The second value's ink rows on baseline [b], ending at [right].

            /** The first row of its digits, or of its chip. */
            fun firstRow(b: Int, right: Double): Int = if (chip != null) {
                JsMath.round(b - size * digits)
            } else {
                rows(SEC_TOP_REF, b, right, flat = false).first
            }

            /** The last row of its digits, measured on [ref], or of its chip. */
            fun lastRow(ref: Char, b: Int, right: Double): Int =
                if (chip != null) b - 1 else rows(ref, b, right, flat = true).last

            /** The last row of its glyphs that reach below the line, `null` without one. */
            fun lowestRow(b: Int, right: Double): Int? =
                if (chip != null) null else below.maxOfOrNull { rows(it, b, right, false).last }

            /** Its glyphs that reach below the line, found the first time they are asked for. */
            private val below by lazy(LazyThreadSafetyMode.NONE) {
                text.filter { ValueRun.descends(it, le, font) }.toList().distinct()
            }

            /** The rows of [ref] in its place, in its grey, with Bold second value's outline. */
            private fun rows(ref: Char, b: Int, right: Double, flat: Boolean): InkRows =
                HeaderProbes.value(
                    ref.toString(), size, b.toDouble(), Anchor.INK_RIGHT, right, grey = true, flat,
                    le, RunBold.second(style, size), font,
                )
        }

        /**
         * [t] with the second value on the header's second line, under the name: the clear gap
         * from the name's ink to its ink equals the gap from its digits to the main.
         */
        private fun belowName(t: Try): HeaderFit {
            val box = row.iconBox
            val k = box / ICON_UNITS
            // The main icons' shapes, marks left out, are centred on the name, as far as the
            // card's top allows.
            val names = lines[0] + row.caps / 2.0 + row.iconDy
            val boxTop = names - box / 2.0
            val shiftUp = min(
                ((t.mainShape.top + t.mainShape.bottom) / 2 - ICON_UNITS / 2) * k,
                min(
                    boxTop + t.mainShape.top * k - TOP_CLEAR,
                    boxTop + t.mainInk.top * k - MARK_CLEAR,
                ),
            )
            val mainIconY = boxTop - shiftUp
            val iconY = secondIconY(t, names)

            // A chip keeps clear of the main icons as its icon does.
            var start = JsMath.round(lines[1] + t.size * t.digits)
            if (t.chip != null) {
                val apart = mainIconY + t.mainShape.bottom * k + ROW_CLEAR -
                    (iconY + t.secondShape.top * k)
                if (apart > 0) start += JsMath.ceil(apart)
            }
            // A lowered chip that would reach the main's digits: the main gives up a few px.
            var m = t.main
            if (!t.room && t.chip != null && start + BESIDE_CLEAR > mainInkTop(m)) {
                val least = JsMath.floor(row.valueSize * rules.leastShare)
                m = max(least, min(m, mainUnder((start + BESIDE_CLEAR).toDouble())))
            }

            // The second value never shares the name's line: a wrapped name goes on one line.
            var options = nameOptions(mode, t.f, topLine = true)
            var name = nameIn(t.f, options)
            if (name.lines.size > 1) {
                options = nameOptions(NameMode.BEST_FIT, t.f, topLine = true)
                name = nameIn(t.f, options)
            }
            val nameLast = HeaderProbes.line(name.lines[0], le).last
            if (t.room) {
                // The main just small enough that its gap to the second value is the name's gap
                // to it; a glyph below the line over the main keeps SLASH_CLEAR rows above it.
                val edge = cell.inkRight.toDouble()
                val gap = t.firstRow(start, edge) - nameLast - 1
                val last = t.lastRow(SEC_BOTTOM_REF, start, edge)
                val lowest = t.lowestRow(start, edge)
                m = mainFor(m, t.own) { r, mm ->
                    r - last - 1 >= gap &&
                        (lowest == null || !t.overMain(mm, edge) || r - lowest - 1 >= SLASH_CLEAR)
                }
            }
            // Where the lines stay together: its digits centred on its icon, clear of the main.
            val centred = JsMath.round(secondCentre(names) + t.size * t.digits / 2)
            val level = if (rules.linesTogether) max(start, centred) else null
            if (level != null) m = min(m, mainUnder(level + BESIDE_CLEAR + t.stroke / 2))
            return placed(
                t, m, spots(t, m, start, nameLast, level), iconY, labelTop = null, shiftUp, name,
                options,
            )
        }

        /**
         * The baselines to try for [t] under a name whose ink ends on row [nameLast], from [start]
         * down: [level], or evenly between the name and a main of [m] px, then as low as stays
         * clear above that main, then [start] itself.
         */
        private fun spots(
            t: Try,
            m: Int,
            start: Int,
            nameLast: Int,
            level: Int?,
        ): List<Int> {
            val mainFirst = mainFirstRow(m, t.own)
            val right = t.right(m, start)
            var spot = level ?: evenSpot(start) { b ->
                val up = t.firstRow(b, right) - nameLast - 1
                up to (mainFirst - t.lastRow(SEC_BOTTOM_REF, b, right) - 1)
            }
            if (t.room && t.overMain(m, right)) {
                while (spot > start) {
                    val lowest = t.lowestRow(spot, right) ?: break
                    if (mainFirst - lowest - 1 >= SLASH_CLEAR) break
                    spot--
                }
            }
            val clear = JsMath.floor(mainInkTop(m) - BESIDE_CLEAR - t.stroke / 2)
            return listOf(spot, max(start, min(spot, clear)), start).distinct()
        }

        /**
         * Below the name: the top of the second value's icon, the main icons centred on [names].
         * One place per cell, whatever the value, clear of every pair: 3 px between the tallest
         * shapes and 1 px between the marks that reach furthest, each shape centred. Header's
         * marks stand beside the shape (KE-141): they reach less, so the shapes win.
         */
        private fun secondIconY(t: Try, names: Double): Double {
            val k = row.iconBox / ICON_UNITS
            return secondCentre(names) - (t.secondShape.top + t.secondShape.bottom) / 2 * k
        }

        /** The centre of the second value's icon under main icons centred on [names]. */
        private fun secondCentre(names: Double): Double {
            val k = row.iconBox / ICON_UNITS
            return names + max(ROW_CLEAR + TALLEST_SHAPE * k, MARK_ROW_CLEAR + le.headerReach * k)
        }

        /**
         * [t] with the second value on the header's first line and the name under it, halfway
         * between the second value's ink and the main's digits.
         */
        private fun aboveName(t: Try): HeaderFit {
            val k = row.iconBox / ICON_UNITS
            // The second value's icon is centred on its digits, and both come down until the icon
            // is clear of the card's top.
            val first = JsMath.round(lines[0] + t.size * t.digits)
            val onRow = NameLines.iconY(
                cell, lines[0].toDouble(), shift = (first - lines[0] - row.caps) / 2.0,
            )
            val low = max(
                TOP_CLEAR - (onRow + highest(t.secondShape.top) * k),
                MARK_CLEAR - (onRow + t.secondInk.top * k),
            )
            val baseline = if (low > 0) first + JsMath.ceil(low) else first
            val iconY = onRow + (baseline - first)

            val least = nameTop(t, baseline, iconY)
            var m = t.main
            if (!t.full) m = min(m, mainUnder((least + row.caps + TOP_CLEAR).toDouble()))
            fun options(capsTop: Int) = nameOptions(mode, t.f, capsTop = capsTop.toDouble())
            val name = HeaderProbes.line(nameIn(t.f, options(least)).lines[0], le)
            val last = t.lastRow(ABOVE_BOTTOM_REF, baseline, cell.inkRight.toDouble())
            if (t.full) {
                m = mainFor(m, own = false) { r, _ ->
                    r - name.last - 1 >= name.first - last - 1
                }
            }
            val mainFirst = mainFirstRow(m, own = false)
            val top = if (rules.linesTogether) {
                least
            } else {
                evenSpot(least) { l ->
                    (name.first + l - least - last - 1) to (mainFirst - (name.last + l - least) - 1)
                }
            }
            val options = options(top)
            return placed(
                t, m, listOf(baseline), iconY, labelTop = top, shiftUp = 0.0,
                nameIn(t.f, options), options,
            )
        }

        /**
         * The [top] of an icon's shape in its box, in units, or the tallest shape's where the
         * lines stay together: so no icon moves the lines of its card off those of the next one.
         */
        private fun highest(top: Double): Double =
            if (rules.linesTogether) min(top, (ICON_UNITS - TALLEST_SHAPE) / 2) else top

        /**
         * Above the name: the first place of the name's capitals under a second value on
         * [baseline] with its icon at [iconY]. It leaves the gap two header lines have under the
         * second value's ink, and 3 clear px between the icon rows, and between the second value's
         * text and the main icons it runs over.
         */
        private fun nameTop(t: Try, baseline: Int, iconY: Double): Int {
            val k = row.iconBox / ICON_UNITS
            // A chip ends on its line. Where the lines stay together every second value takes the
            // room of the row's lowest foot, so no name is off the next card's.
            val bottom = if (t.chip != null && !rules.linesTogether) {
                baseline.toDouble()
            } else {
                val size = if (t.chip != null) t.valueSize else t.size
                val text = if (rules.linesTogether) rules.foot else t.text
                val descent =
                    le.metrics.text(ValueRun.face(t.font), size.toDouble(), text).descent
                baseline + max(0.0, descent) + BoldStroke.stroke(style.secondBold, size) / 2
            }
            var top = max(lines[1], JsMath.ceil(bottom) + (lines[1] - lines[0] - row.caps))
            fun lower(clear: Double) {
                if (ROW_CLEAR - clear > 0) top += JsMath.ceil(ROW_CLEAR - clear)
            }
            fun mainY(): Double = NameLines.iconY(cell, top.toDouble())
            val mainTop = highest(t.mainShape.top)
            val secondBottom = ICON_UNITS - highest(ICON_UNITS - t.secondShape.bottom)
            lower(mainY() + mainTop * k - (iconY + secondBottom * k))
            // Where its icon is left out a bar is over the main icons, whichever they are: the name
            // stays where it is with the icon, as on the next card, and the bar gets lower for it
            // ([BarBox.clearOf]).
            if (t.f.hidesIcon(style)) return top
            val left = cell.inkRight - t.width()
            t.shapes.forEachIndexed { i, shape ->
                val x = iconX(cell, t.f.icons, i, style, le)
                val box = row.iconBox.toDouble()
                val wide = box + NameLines.legendPx(t.f.icons.getOrNull(i), box, le)
                if (x < cell.inkRight && x + wide > left) lower(mainY() + shape.top * k - bottom)
            }
            return top
        }

        /**
         * The fit of [t] with a main of [m] px: the second value whole on the first of the
         * baselines [spots] with room for it, then without its decimals, else dropped with its
         * icon.
         */
        private fun placed(
            t: Try,
            m: Int,
            spots: List<Int>,
            iconY: Double,
            labelTop: Int?,
            shiftUp: Double,
            name: NameLayout,
            options: HeaderOptions,
        ): HeaderFit {
            fun fit(second: HeaderSecond?, beside: Boolean) = HeaderFit(
                main = m,
                alone = t.main,
                second = second,
                step = second?.step ?: DROPPED,
                stepDown = 0,
                lines = lines,
                full = t.full,
                own = t.own,
                beside = beside && !above,
                above = above,
                labelTop = labelTop,
                shiftUp = shiftUp,
                name = name,
                options = options,
            )
            for (text in listOf(t.text, ValueRun.least(t.text))) {
                for (b in spots) {
                    val right = t.right(m, b)
                    if (t.width(text) + t.stroke > right - t.left) continue
                    val second = HeaderSecond(
                        text = text,
                        size = t.size,
                        step = if (text == t.text) 1 else 2,
                        iconX = t.iconX,
                        iconY = iconY,
                        left = t.left,
                        right = right,
                        baseline = b,
                        font = t.font,
                        valueSize = t.valueSize,
                    )
                    return fit(second, t.beside(m, b))
                }
            }
            return fit(second = null, beside = !t.room)
        }

        /** The name of [f] beside its main icons. */
        private fun nameIn(f: Field, options: HeaderOptions): NameLayout =
            NameLines.layout(cell, f.name, f.icons.size, options, le)

        /** The outline of Bold main value for a main of [m] px. */
        private fun mainStroke(m: Int): Double = BoldStroke.stroke(style.mainBold, m)

        /** The top of the main's digits at [m] px, half its outline above their height. */
        private fun mainInkTop(m: Int): Double = cell.baseline - m * dh - mainStroke(m) / 2

        /**
         * The largest main whose digits' top, the outline included, stays at or below [y]. The
         * size from their height alone, less a px at a time while the outline reaches above.
         */
        private fun mainUnder(y: Double): Int {
            var m = JsMath.floor((cell.baseline - y) / dh)
            while (m > 1 && mainStroke(m) > 0.0 && mainInkTop(m) < y) m--
            return m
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

        /** A field without icons is placed as one with the second value's icon, else speed's. */
        private fun mainInks(
            icons: List<IconId>,
            secondIcon: IconId?,
            of: (IconId) -> InkBox,
        ): List<InkBox> = icons.ifEmpty { listOf(secondIcon ?: IconIds.SPEED) }.map(of)

        /** From the highest top to the lowest bottom of [inks]. */
        private fun hull(inks: List<InkBox>) =
            InkBox(top = inks.minOf { it.top }, bottom = inks.maxOf { it.bottom })

        /** An id without a drawing counts as a full box. */
        private fun ink(id: IconId): InkBox = le.iconInk.of(id) ?: InkBox(0.0, ICON_UNITS)

        /** The ink an icon is placed by: its shape's, marks left out. */
        private fun shape(id: IconId): InkBox =
            le.iconInk.shapeOf(id) ?: InkBox(0.0, ICON_UNITS)

        /**
         * The main's first ink row at [m] px, on the cell's baseline and right edge, with the
         * outline of Bold main value.
         */
        private fun mainFirstRow(m: Int, own: Boolean): Int {
            val ref = if (row.labelLines < 2 || own) MAIN_TOP_REF_ROOM else MAIN_TOP_REF
            val x = cell.valueRight
            val b = cell.baseline.toDouble()
            val bold = RunBold.main(style, m)
            return HeaderProbes.value(
                ref.toString(), m, b, Anchor.RIGHT, x, grey = false, flat = false, le, bold,
            ).first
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
