package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.BoldStroke
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.FitKey
import com.alex.karoo.doppio.app.core.field.ICON_UNITS
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneBar
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneSpot
import com.alex.karoo.doppio.app.core.field.iconDrop
import com.alex.karoo.doppio.app.core.field.isMain
import com.alex.karoo.doppio.app.core.math.JsMath
import kotlin.math.max
import kotlin.math.min

/**
 * Where a zone bar stands and how large it is (KE-206).
 *
 * Neither changes with the numbers. The bar keeps clear of the widest text the main value can have
 * ([FieldContent.Values.widest]) from the start, so it is the same beside 88 and 1084 watts, beside
 * "No Sensor", and without a zone. The main value is as large as without the bar: the bar takes the
 * room that is left, and never asks for more.
 *
 * One bar does change, and only over 1000 watts: that of Power at half width in Baseline, for a
 * rider who is seldom there ([FieldStyle.over1000]). It is as long as the bar of heart rate, and
 * gives the fourth digit its room when it comes.
 *
 * - A zone as the second value of a Blend or of a card: in place of its chip, on the line of the
 *   main value in Baseline ([beside]), on the whole line of the second value in Header ([atEnd]).
 * - A value with its average and its zones ([FieldContent.Values.bar]): in Baseline between the
 *   icons and the average ([underIcons]), in Header between the average and its icon ([onLine]).
 *
 * No bar covers the name over it (KE-224): under a second line of the name, or a letter that
 * reaches down, as an Ę does, its top goes down and its foot stays where it can.
 */
internal object BarPlace {
    /** Baseline: the widest a bar gets. Header's is [SecondaryRules.barMost]. */
    private const val MOST_W = 200.0

    /** [beside]: a chip may be as high as half the main, a bar as high would look like a block. */
    private const val BESIDE_MOST_H = 40.0

    /**
     * [beside], full width: how wide words in the main's place may be, so that the bar stays beside
     * them too. The widest of all languages is the Ukrainian "Без маршруту". They have one size in
     * every cell. At half width they need its room, and there it goes.
     */
    const val WORDS_W: Int = 220

    /** [beside]: the clear px between the bar and those words, at least. */
    const val WORDS_CLEAR: Int = 3

    /** [underIcons]: the bar's height in a cell of half and of full width, where there is room. */
    private const val UNDER_H_HALF = 24.0
    private const val UNDER_H_FULL = 28.0

    /** A lower bar has no room for the number of a zone, [BarGeometry]. */
    internal const val LOW = 14.0

    /**
     * The clear px above and under it together: beside a number, and the least anywhere, beside
     * words and where the bar would be lower than [LOW].
     */
    private const val UNDER_AIR = 14.0
    private const val UNDER_LEAST_AIR = 6.0

    /** A cell so low that the bar would have fewer px than this shows none. */
    private const val LEAST_H = 8.0

    /** [underIcons], full width: the clear px between the bar and the widest main, at least. */
    private const val UNDER_CLEAR_FULL = 24.0

    /** [underIcons]: the clear px over the average and its line, where the bar gives way. */
    private const val UNDER_TIGHT_AIR = 3.0

    /** The clear px under the second line of a name, and under the tail of a letter. */
    private const val NAME_CLEAR = 3
    private const val TAIL_CLEAR = 1

    /** Header: the clear px from where the second value's room starts to the bar. */
    const val AFTER_ICON: Int = 2

    /** [onLine]: the clear px between the bar and the average, half and full width. */
    private const val LINE_CLEAR_HALF = 12.0
    private const val LINE_CLEAR_FULL = 24.0

    /** [onLine]: how much lower than the average's digits the bar is, and its most. */
    private const val LINE_LESS = 5.0
    private const val LINE_MOST_H = 28.0

    /** The average is a number of this many digits, or counts as one ([sizeSecond]). */
    private const val AVERAGE = "000"

    /** The widest watts under 1000. */
    private const val UNDER_1000 = "000"

    /**
     * The [FitKey.part] of a bar's box, apart from Baseline's fit of the same texts. One that is
     * under a second name line has the end of that line and where it starts for it, below 0: a tap
     * icon can wrap a name, and the key does not hold it.
     */
    private const val PART = 1

    /** What [FitKey] keeps: `null`, no bar, is an answer too. */
    private class Kept(val box: BarBox?)

    /**
     * What a bar in place of the chip of [second] shows, `null` where it is a chip or "--": without
     * [FieldStyle.zoneBar], for a value that is no zone, and for a rider who has no such zones. A
     * zone without a number keeps its bar, every part empty.
     */
    fun ofZone(second: Second?, style: FieldStyle): ZoneBar? {
        if (!style.zoneBar) return null
        fun empty(zone: Second?): ZoneBar? =
            (zone as? Second.Zone)?.let { ZoneBar(it.kind, it.of, now = null, average = null) }
        return when (second) {
            is Second.Zone ->
                empty(second)?.copy(now = ZoneSpot(second.n, second.tenth ?: WHOLE_ZONE))
            is Second.Missing -> empty(second.chip?.takeIf { second.zones })
            is Second.Held -> empty(second.last)
            is Second.Text, null -> null
        }
    }

    private const val WHOLE_ZONE = 10

    /**
     * What the main value is drawn in: with [FieldStyle.zoneMain] the colour of the field's zone,
     * that of its bar or its chip, also where the cell has no room for either; else the text colour
     * (KE-228). So it is without a number, and while the zone is not known.
     */
    fun mainRole(values: FieldContent.Values, style: FieldStyle): ColourRole {
        if (!style.zoneMain || values.main !is MainText.Text) return ColourRole.Text
        val bar = values.bar
        val zone = values.second as? Second.Zone
        val (n, of, kind) = when {
            bar != null -> Triple(bar.now?.n, bar.of, bar.kind)
            zone != null -> Triple(zone.n, zone.of, zone.kind)
            else -> return ColourRole.Text
        }
        if (n == null || of < 1) return ColourRole.Text
        return ColourRole.ZoneMain(n.coerceIn(1, of), of, kind)
    }

    /** [op] in [role] where it is of the main value's number, as it is where it is not. */
    fun withMain(op: DrawOp, role: ColourRole): DrawOp =
        if (op is DrawOp.Glyph && op.role.isMain) {
            op.copy(role = role)
        } else if (op is DrawOp.Box && op.role.isMain) {
            op.copy(role = role)
        } else if (op is DrawOp.Poly && op.role.isMain) {
            op.copy(role = role)
        } else {
            op
        }

    /**
     * Baseline, in place of a zone's chip: it ends as far before the widest main as a second value
     * does, at full width before any words in its place too, on the same line, and is as high as
     * the chip. [main]: the text the main is fitted with. `null` where it leaves the second value
     * no room.
     */
    fun beside(
        spec: FieldSpec,
        values: FieldContent.Values,
        main: String,
        le: LayoutEnv,
    ): BarBox? {
        fun box(text: String): BarBox? = kept(spec, values, text, le) {
            val second = sizeSecond(values, spec.style)
            val fit = BaselineLayout.fit(spec.cell, text, second, spec.style, spec.env, le)
            if (fit.second == 0) return@kept null
            val gap = spec.style.secondaryRules.baselineGap(fit.main, le.tokens)
            val beforeMain = mainLeft(spec, text, fit.main, le) - gap
            val beforeWords = if (isFull(spec.cell)) {
                spec.cell.valueRight - WORDS_W - WORDS_CLEAR
            } else {
                beforeMain
            }
            val r = JsMath.floor(min(beforeMain, beforeWords)).toDouble()
            val chip = fit.second * le.tokens.type.number.digitHeight
            val b = spec.cell.baseline.toDouble()
            BarBox(
                l = max(spec.cell.m.rightInset.toDouble(), r - MOST_W),
                t = b - JsMath.round(min(chip, BESIDE_MOST_H)),
                r = r,
                b = b,
                asHeartRate = spec.style.zonesAlike || !isFull(spec.cell),
            )
        }
        // Where the widest text leaves the second value no room, the widest that does places the
        // bar for all that are no wider, never the text there is now. One that is has no bar, and
        // no chip would have the room either.
        val most = widest(values, main, le)
        return (0..max(0, most.length - main.length)).firstNotNullOfOrNull { box(most.drop(it)) }
    }

    /**
     * Baseline, beside a value and its average: from the icons' ink to before the widest main, in
     * the middle between the icons and the average. Words in the main's place stand higher than a
     * number, and so does the average beside them: where they would come close, the bar stands a
     * little higher for it from the start. The room of the line under it is kept without an average
     * too. `null` in a cell too low for a bar. [name]: as the field shows it.
     */
    fun underIcons(
        spec: FieldSpec,
        values: FieldContent.Values,
        main: String,
        name: NameLayout,
        le: LayoutEnv,
    ): BarBox? {
        val text = widestUnder(spec, values, main, le)
        val second = name.lines.drop(1).lastOrNull()
        val nameEnd = second?.let { endOf(it, le) } ?: 0
        val nameLeft = second?.inkLeft?.let(JsMath::floor) ?: 0
        val part = if (second == null) PART else -(nameEnd * spec.cell.m.w + nameLeft)
        return kept(spec, values, text, le, part) {
            val cell = spec.cell
            val style = spec.style
            val full = isFull(cell)
            val l = cell.m.rightInset.toDouble()

            /** Where the bar ends before a main [text]. */
            fun end(text: String): Double {
                val fit =
                    BaselineLayout.fit(cell, text, sizeSecond(values, style), style, spec.env, le)
                val gap = style.secondaryRules.baselineGap(fit.main, le.tokens)
                val clear = if (full) max(UNDER_CLEAR_FULL, gap) else gap
                return min(l + MOST_W, mainLeft(spec, text, fit.main, le) - clear)
            }
            val r = end(text)

            val foot = if (style.averageBar) BarDrawing.FOOT else 0.0
            val top = iconsEnd(spec, values, le)
            val average = BaselineLayout.secondReach(cell, style, le, digitsOnly = true)
            val words = le.metrics.text(Face.LABEL, EmptyLayout.wordsSize(le), "h").ascent
            val line = min(cell.baseline, EmptyLayout.baseline(cell, le))
            val besideNumber = cell.baseline - average - top - foot
            val besideWords = line - max(words, average) - top - foot
            val most = min(
                if (full) UNDER_H_FULL else UNDER_H_HALF,
                besideWords - UNDER_LEAST_AIR,
            )
            val airy = min(most, besideNumber - UNDER_AIR)
            val h = JsMath.floor(if (airy >= LOW) airy else min(LOW, most))
            if (h < LEAST_H) return@kept null
            val t = min(
                JsMath.round(top + (besideNumber - h) / 2),
                JsMath.floor(top + besideWords - UNDER_LEAST_AIR / 2 - h),
            ).toDouble()
            val mostB = top + min(besideNumber - UNDER_TIGHT_AIR, besideWords - UNDER_TIGHT_AIR)
            // Over 1000 watts the small bar of Power is shorter, and stands where it did.
            val far = if (seldomOver1000(spec, values)) max(r, end(UNDER_1000)) else r
            val air = if (nameLeft < far) NAME_CLEAR else 0
            val alike = style.zonesAlike || !full
            BarBox(l, t, JsMath.floor(r).toDouble(), t + h, asHeartRate = alike)
                .underLine(nameEnd, air, JsMath.floor(mostB).toDouble())
        }
    }

    /** The last px row of the ink of a name's [line]. */
    private fun endOf(line: NameLine, le: LayoutEnv): Int =
        JsMath.ceil(line.baseline + le.metrics.text(Face.LABEL, line.size, line.text).descent)

    /**
     * This bar under a second name line that ends at [nameEnd]. It goes down for it, to [mostB] at
     * most, and gets lower after that, with [air] over it as far as there is room. It keeps the
     * height a number needs ([LOW]): the feet of a few letters matter less than the zone. A line
     * that stands beside the bar needs no [air]: only the picture must not be cut inside the bar
     * where the field gets lower ([FieldPlan.headerBandPx]).
     */
    private fun BarBox.underLine(nameEnd: Int, air: Int, mostB: Double): BarBox {
        if (nameEnd <= t) return this
        val top = max(t, min((nameEnd + air).toDouble(), mostB - min(h, LOW)))
        return copy(t = top, b = max(b, min(top + h, mostB)))
    }

    /** This bar on the line under a [name] with a letter that reaches down into it. */
    private fun BarBox.underTail(name: NameLine?, le: LayoutEnv): BarBox {
        val end = name?.takeIf { it.inkLeft < r }?.let { endOf(it, le) } ?: return this
        if (end <= t) return this
        return copy(t = max(t, min((end + TAIL_CLEAR).toDouble(), b - LOW)))
    }

    /**
     * Header, in place of a zone's chip: the whole line after the icon, as high as the chip.
     * [name]: the line of the name right over it, `null` where that is under it.
     */
    fun atEnd(
        placed: HeaderSecond,
        style: FieldStyle,
        name: NameLine?,
        le: LayoutEnv,
    ): BarBox {
        val h = JsMath.round(placed.size * le.tokens.type.number.digitHeight)
        val most = style.secondaryRules.barMost
        val start = (placed.left + AFTER_ICON).toDouble()
        // Beside its icon it ends where a second value does, without one it starts at the inset.
        val l = if (style.secondIcon) max(start, placed.right - most) else start
        val r = if (style.secondIcon) placed.right else min(placed.right, l + most)
        val b = placed.baseline.toDouble()
        return BarBox(l, b - h, r, b, style.zonesAlike).underTail(name, le)
    }

    /**
     * Header, on the line of the average: from its icon to before an average of three digits, a
     * little lower than those digits, the bar and the line under it on their middle. [name] as in
     * [atEnd].
     */
    fun onLine(
        cell: Cell,
        placed: HeaderSecond,
        style: FieldStyle,
        name: NameLine?,
        le: LayoutEnv,
    ): BarBox {
        val l = (placed.left + AFTER_ICON).toDouble()
        val average = ValueRun.em(AVERAGE, le, font = placed.font) * placed.size +
            BoldStroke.stroke(style.secondBold, placed.size)
        val clear = if (isFull(cell)) LINE_CLEAR_FULL else LINE_CLEAR_HALF
        val r = min(l + style.secondaryRules.barMost, cell.inkRight - average - clear)
        val digits = placed.valueSize * le.tokens.type.number.digitHeight
        val h = JsMath.round(digits - LINE_LESS).toDouble().coerceIn(LOW, LINE_MOST_H)
        val foot = if (style.averageBar) BarDrawing.FOOT else 0.0
        val t = JsMath.round(placed.baseline - digits / 2 - (h + foot) / 2).toDouble()
        return BarBox(l, t, JsMath.floor(r).toDouble(), t + h, style.zonesAlike)
            .underTail(name, le)
    }

    /**
     * The second value the sizes of a pair are made with: [fitSecond], but for a bar.
     *
     * - A zone drawn as a bar counts as the English chip without a tenth. The main is as large
     *   beside a bar as beside that chip, in every language.
     * - An average beside a bar of its own counts as three digits. The main then has one size
     *   whatever the average is, and never reaches the bar.
     */
    fun sizeSecond(values: FieldContent.Values, style: FieldStyle): Second? {
        val second = fitSecond(values)
        return when {
            second is Second.Zone && style.zoneBar ->
                second.copy(word = NameRules.SAME_PROBE_ZONE_WORD, tenth = null)
            second is Second.Text && values.bar != null ->
                second.copy(text = averageShape(second.text))
            else -> second
        }
    }

    /** [text], an average beside a bar, as it is fitted: no shorter than three digits. */
    fun averageShape(text: String): String = if (text.length < AVERAGE.length) AVERAGE else text

    /** The widest text the main of [values] can have, or [main] where that is wider still. */
    private fun widest(values: FieldContent.Values, main: String, le: LayoutEnv): String {
        val most = values.widest ?: main
        return if (ValueRun.em(main, le) > ValueRun.em(most, le)) main else most
    }

    /**
     * [widest] for [underIcons]. At half width a fourth digit of the watts costs the bar a third of
     * its length, so without [FieldStyle.over1000] it has room only while it is there.
     */
    private fun widestUnder(
        spec: FieldSpec,
        values: FieldContent.Values,
        main: String,
        le: LayoutEnv,
    ): String {
        val short = seldomOver1000(spec, values) &&
            ValueRun.em(main, le) <= ValueRun.em(UNDER_1000, le)
        return if (short) UNDER_1000 else widest(values, main, le)
    }

    /** The one bar that has two lengths ([widestUnder]). */
    private fun seldomOver1000(spec: FieldSpec, values: FieldContent.Values): Boolean =
        !spec.style.over1000 && values.bar?.kind == ZoneKind.POWER && !isFull(spec.cell)

    /** [make] for the main [text], kept as a fit is: it asks for one. */
    private fun kept(
        spec: FieldSpec,
        values: FieldContent.Values,
        text: String,
        le: LayoutEnv,
        part: Int = PART,
        make: () -> BarBox?,
    ): BarBox? {
        val second = sizeSecond(values, spec.style)
        val key = FitKey.of<Kept>(
            le, BaselineLayout, spec, values, text,
            second = when (second) {
                is Second.Text -> second.text
                is Second.Zone -> ChipGeometry.text(second)
                is Second.Missing, is Second.Held, null -> null
            },
            icon = iconOf(second),
            zone = second as? Second.Zone,
            part = part,
        )
        return le.cache.of(key) { Kept(make()) }.box
    }

    private fun iconOf(second: Second?) = when (second) {
        is Second.Text -> second.icon
        is Second.Zone -> second.icon
        is Second.Missing, is Second.Held, null -> null
    }

    private fun isFull(cell: Cell): Boolean = cell.m.labelLines < 2

    /** Baseline: the left edge of the advance box of the main [text] at [px]. */
    private fun mainLeft(spec: FieldSpec, text: String, px: Int, le: LayoutEnv): Double =
        spec.cell.baselineMainRight(spec.style, px) - ValueRun.em(text, le) * px

    /** Baseline: the lowest row that the ink of an icon of the pair reaches, marks and all. */
    private fun iconsEnd(spec: FieldSpec, values: FieldContent.Values, le: LayoutEnv): Double {
        val cell = spec.cell
        val drop = spec.style.secondaryRules.iconDrop(cell.m, Layout.BASELINE)
        return (values.icons + listOfNotNull(iconOf(fitSecond(values)))).maxOfOrNull { id ->
            val y = NameLines.iconY(cell, shift = drop - NameLines.shapeOffset(cell, id, le))
            y + (le.iconInk.of(id)?.bottom ?: ICON_UNITS) * cell.m.iconBox / ICON_UNITS
        } ?: NameLines.iconY(cell).let { it + cell.m.iconBox }
    }
}
