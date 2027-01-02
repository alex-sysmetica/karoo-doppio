package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.BoldStroke
import com.alex.karoo.doppio.app.core.field.CacheKey
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.FieldTokens
import com.alex.karoo.doppio.app.core.field.ICON_UNITS
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.TextBox
import com.alex.karoo.doppio.app.core.math.JsMath
import kotlin.math.min
import kotlin.math.sqrt

/**
 * One value as a run of glyphs, placed glyph by glyph in the Karoo's own advances: all digits
 * are equally wide, so a number never moves as it ticks.
 *
 * - A digit ends its ink as far inside its advance as the Karoo's does: as the centred '0', plus
 *   the digit's own right bearing. Every other glyph is centred in its advance.
 * - '.' and ':' are the Karoo's rectangles, not the font's dots.
 * - A compact run has nothing below the baseline: '/' is the compact slash, and any other glyph
 *   that reaches below it is lifted onto it, and squeezed where it is taller than the digits.
 *   Only a bold glyph's outline reaches below it, by half its width (times the squeeze).
 * - A bold run ([RunBold]) draws an outline round each glyph of the font: its ink grows by half
 *   the outline on every side, and a squeezed glyph's by that times its squeeze above and below.
 *   Its advances, and so its advance box, do not change. The rectangles and the compact slash
 *   get no outline: they are drawn larger instead, a rectangle by half the outline on every
 *   side and its corners as round as an outlined corner, the slash thicker along a row by the
 *   outline across its slant, on the same line and as tall.
 *
 * A second value in the narrow face ([SecondaryFont.NARROW]) is the name's face, set in its own
 * advances: its digits are as wide as each other too. It has none of the Karoo's rectangles and
 * bearings, and in a compact run its '/' is lifted and squeezed as any other glyph.
 *
 * A size is a whole number of px.
 */
internal object ValueRun {
    private const val DEGREE = '°'

    /**
     * How large the degree sign is drawn: this share of the value's size, its top where the font
     * has it. At the value's own size it is as wide as a digit, and reads as one (KE-240).
     */
    private const val DEGREE_SHARE = 0.65

    /** The size the own advance and the depth of a glyph are measured at. */
    private const val PROBE = 100

    /** A value with decimals: what [shorten] rounds. A time never matches. */
    private val DECIMAL = Regex("-?[0-9]+\\.[0-9]+")

    /**
     * The ops of [text] at [size] px in [role], in text order. [anchor] says which edge of the
     * run sits at [x]: its ink's left or right edge, or the right edge of its advance box.
     * [baseline] may lie between two pixel rows.
     *
     * [bold]: how heavy the run is drawn; every caller says it. [compact]: see the class. [flat]
     * leaves out every glyph that reaches below the baseline ([descends]) and keeps the others
     * where they are: for a row probe of the digits' bottom.
     */
    fun place(
        text: String,
        size: Int,
        anchor: Anchor,
        x: Double,
        baseline: Double,
        role: ColourRole,
        le: LayoutEnv,
        bold: RunBold,
        compact: Boolean = false,
        flat: Boolean = false,
        font: SecondaryFont = SecondaryFont.VALUE,
    ): List<DrawOp> = run(text, size, anchor, x, baseline, le, bold, compact, font).ops(role, flat)

    /** The same run before it has a colour: its edges, and its ops for a role. */
    fun run(
        text: String,
        size: Int,
        anchor: Anchor,
        x: Double,
        baseline: Double,
        le: LayoutEnv,
        bold: RunBold,
        compact: Boolean = false,
        font: SecondaryFont = SecondaryFont.VALUE,
    ): PlacedRun {
        val glyphs = glyphs(text, size, compact, baseline, le, bold, font)
        val dx = when (anchor) {
            Anchor.INK_LEFT -> x - glyphs.inkLeft
            Anchor.INK_RIGHT -> x - glyphs.inkRight
            Anchor.RIGHT -> x - glyphs.advance
        }
        return PlacedRun(glyphs, dx, baseline, le, font)
    }

    /** The width of [text] in em of its size: the sum of its advances. The fit rules use it. */
    fun em(
        text: String,
        le: LayoutEnv,
        compact: Boolean = false,
        font: SecondaryFont = SecondaryFont.VALUE,
    ): Double = text.fold(0.0) { sum, ch -> sum + advance(ch, le, compact, font) }

    /**
     * The advance of [ch] in em. A letter, '/' and '%' take the font's own, '°' its share of it
     * ([DEGREE_SHARE]); every glyph of the narrow face does.
     */
    fun advance(
        ch: Char,
        le: LayoutEnv,
        compact: Boolean = false,
        font: SecondaryFont = SecondaryFont.VALUE,
    ): Double {
        if (ch == DEGREE) return ownAdvance(ch, face(font), le) * DEGREE_SHARE
        if (font == SecondaryFont.NARROW) return ownAdvance(ch, Face.LABEL, le)
        val number = le.tokens.type.number
        return when {
            compact && ch == '/' -> slash(le).adv
            ch in '0'..'9' -> number.digitAdvance
            ch == '.' -> number.periodAdvance
            ch == ':' -> number.colonAdvance
            ch in 'A'..'Z' || ch in 'a'..'z' || ch == '/' || ch == '%' ->
                ownAdvance(ch, Face.VALUE, le)
            else -> number.otherAdvance
        }
    }

    /**
     * Whether [ch] reaches below the round digits' bottom: '/', ',' and the brackets do, '%',
     * ':' and the digits do not.
     */
    fun descends(ch: Char, le: LayoutEnv, font: SecondaryFont = SecondaryFont.VALUE): Boolean {
        if (ch in '0'..'9' || ch == '.' || ch == ':') return false
        val face = face(font)
        return le.cache.of(DescendsKey(le.metrics.id, ch, face)) {
            val own = le.metrics.text(face, PROBE.toDouble(), ch.toString()).descent
            own > le.metrics.text(face, PROBE.toDouble(), "0").descent + 0.5
        }
    }

    /** The face a run of [font] is drawn in. */
    fun face(font: SecondaryFont): Face =
        if (font == SecondaryFont.NARROW) Face.LABEL else Face.VALUE

    /**
     * How far the advance box of a value ends right of its ink at [size], for a value that is
     * placed by its ink. A value that ends in a digit counts as ending in '0', so a placement
     * does not move with the last digit; any other last character stays the same as it ticks.
     */
    fun bearing(text: String, size: Int, le: LayoutEnv): Double {
        val last = text.lastOrNull()?.takeIf { it !in '0'..'9' } ?: '0'
        val box = le.metrics.text(Face.VALUE, size.toDouble(), last.toString())
        return (advance(last, le) * size + box.advance) / 2 - box.inkRight
    }

    /**
     * [text] without its decimals, rounded. Only a plain decimal number has any: a temperature of
     * the body says little without its tenth, and gives it up last ([least]).
     */
    fun shorten(text: String): String =
        if (DECIMAL.matches(text)) JsMath.roundText(text) else text

    /**
     * The least [text] can be drawn as, before it is not drawn at all: [shorten]'s, and a
     * temperature in whole degrees (KE-240).
     */
    fun least(text: String): String =
        if (text.endsWith(DEGREE)) shorten(text.dropLast(1)) + DEGREE else shorten(text)

    /**
     * The largest whole size at which [text] alone fits the cell, at most the native size: its
     * advances take at most the cell's value room. [more] is how many px a value of a size takes
     * in the room beyond its advances: under bold the size gives way a px at a time while the
     * two do not fit. Without bold, 0.0, it is the size of the advances alone, to the bit.
     */
    fun aloneSize(
        cell: Cell,
        text: String,
        le: LayoutEnv,
        more: (size: Int) -> Double = { 0.0 },
    ): Int {
        val em = em(text, le)
        var size = min(cell.m.valueSize, JsMath.floor(cell.valueRoom / em))
        while (size > 1 && more(size) > 0.0 && size * em + more(size) > cell.valueRoom) size--
        return size
    }

    /**
     * How far the first glyph of a value can reach left of its advance box at [size]: the fit
     * keeps that much more room. 0 where its ink starts inside the box ([inkStart]).
     */
    fun lead(
        text: String,
        size: Int,
        compact: Boolean,
        le: LayoutEnv,
        bold: RunBold,
        font: SecondaryFont = SecondaryFont.VALUE,
    ): Double = (-inkStart(text, size, compact, le, bold, font)).coerceAtLeast(0.0)

    /**
     * How far right of its advance box's left edge the ink of a value can start at [size], below
     * 0 where it starts further left. A value that starts with a digit takes the worst of the
     * ten, so what is placed by it never changes as the value ticks. A [bold] glyph reaches half
     * its outline further.
     */
    fun inkStart(
        text: String,
        size: Int,
        compact: Boolean,
        le: LayoutEnv,
        bold: RunBold,
        font: SecondaryFont = SecondaryFont.VALUE,
    ): Double {
        val first = text.firstOrNull() ?: return 0.0
        val any = if (first in '0'..'9') null else first
        return le.cache.of(StartKey(le.metrics.id, any, size, compact, font, bold.stroke)) {
            val chars = any?.toString() ?: "0123456789"
            chars.minOf { ch -> glyphs(ch.toString(), size, compact, 0.0, le, bold, font).inkLeft }
        }
    }

    /**
     * The line where a cell's first header icon starts its ink on the 38-unit grid, which most
     * icons do: no ink of a Baseline second value starts left of it.
     */
    fun iconInkLeft(cell: CellMetrics, tokens: FieldTokens): Double =
        cell.iconLeft + (tokens.proposal.iconInkLeft / ICON_UNITS) * cell.iconBox

    /** The compact slash of this font. */
    fun slash(le: LayoutEnv): SlashGeometry =
        le.cache.of(SlashKey(le.metrics.id)) { SlashRule.of(le.metrics, le.tokens) }

    private fun ownAdvance(ch: Char, face: Face, le: LayoutEnv): Double =
        le.cache.of(AdvanceKey(le.metrics.id, ch, face)) {
            le.metrics.text(face, PROBE.toDouble(), ch.toString()).advance / PROBE
        }

    /**
     * How tall in em a compact run squeezes a glyph that reaches below the line: the compact
     * slash's height, or in the narrow face its capitals'.
     */
    private fun squeezeTo(font: SecondaryFont, le: LayoutEnv): Double =
        if (font == SecondaryFont.NARROW) le.tokens.type.label.capsRatio else slash(le).h

    /**
     * The run from x 0: every glyph with its ink edges. [baseline] places only the dots. A glyph
     * of the font grows by half of [bold]'s outline; the rectangles and the slash grow with it.
     */
    private fun glyphs(
        text: String,
        size: Int,
        compact: Boolean,
        baseline: Double,
        le: LayoutEnv,
        bold: RunBold,
        font: SecondaryFont,
    ): Glyphs {
        val number = le.tokens.type.number
        val dot = number.dot
        val px = size.toDouble()
        val face = face(font)
        // The Karoo's own rules: its rectangles, its slash and its digits' bearings.
        val karoo = font == SecondaryFont.VALUE
        val zero = le.metrics.text(face, px, "0")
        // The centred '0': the gap from its ink to the end of its advance.
        val zeroGap = (advance('0', le) * size + zero.advance) / 2 - zero.inkRight
        // The round digits' bottom edge, where the dots are counted from.
        val round = baseline + zero.descent
        val grow = bold.stroke / 2
        // Without an outline no mark grows: not even by 0.0.
        val heavy = bold.stroke > 0.0
        var x = 0.0
        val parts = text.map { ch ->
            val a = advance(ch, le, compact, font) * size
            val part = when {
                karoo && (ch == '.' || ch == ':') -> {
                    val w = dot.w * size
                    val h = dot.h * size
                    val left = x + a / 2 - w / 2
                    val bottoms =
                        if (ch == '.') listOf(dot.bottom) else listOf(dot.colonBottom, dot.bottom)
                    val tops = bottoms.map { round - it * size - h }
                    val radius = dot.r * size
                    if (heavy) {
                        // As the rectangle with an outline: half of it larger on every side.
                        val grown = tops.map { it - grow }
                        Part.Dots(
                            ch, grown, h + bold.stroke, left - grow, left + w + grow,
                            up = baseline - grown[0], radius + grow,
                        )
                    } else {
                        Part.Dots(ch, tops, h, left, left + w, baseline - tops[0], radius)
                    }
                }
                karoo && compact && ch == '/' -> {
                    val s = slash(le)
                    val left = x + s.lsb * size
                    val h = s.h * size
                    val th = s.th * size
                    if (heavy) {
                        // The outline across the slant, measured along a row, as its stem is.
                        val more = bold.stroke * sqrt(1 + s.slope * s.slope)
                        val l = left - more / 2
                        Part.Slash(ch, th + more, s.slope * h, l, l + th + more + s.slope * h, h)
                    } else {
                        Part.Slash(ch, th, s.slope * h, left, left + th + s.slope * h, h)
                    }
                }
                ch == DEGREE -> {
                    val own = degreePx(size)
                    val box = le.metrics.text(face, own, ch.toString())
                    val up = le.metrics.text(face, px, ch.toString()).ascent
                    Part.Letter(
                        ch, box, x + (a - box.advance) / 2, k = 1.0, lift = up - box.ascent, up,
                        grow, own,
                    )
                }
                else -> {
                    val box = le.metrics.text(face, px, ch.toString())
                    val own = if (karoo) number.rightBearing[ch.toString()] else null
                    val centred = x + (a - box.advance) / 2
                    if (compact && descends(ch, le, font)) {
                        val tall = box.ascent + box.descent
                        val k = min(1.0, (squeezeTo(font, le) * size) / tall)
                        Part.Letter(
                            ch, box, centred, k, lift = k * box.descent, up = k * tall, grow, px,
                        )
                    } else {
                        val at = if (own == null) centred
                        else x + a - zeroGap - own * size - box.inkRight
                        Part.Letter(ch, box, at, k = 1.0, lift = 0.0, up = box.ascent, grow, px)
                    }
                }
            }
            x += a
            part
        }
        return Glyphs(parts, x, bold.stroke)
    }

    /** The size in whole px the degree sign of a value of [size] px is drawn at. */
    private fun degreePx(size: Int): Double =
        JsMath.round(size * DEGREE_SHARE).coerceAtLeast(1).toDouble()

    private data class AdvanceKey(override val metricsId: String, val ch: Char, val face: Face) :
        CacheKey<Double>

    private data class DescendsKey(
        override val metricsId: String,
        val ch: Char,
        val face: Face,
    ) : CacheKey<Boolean>

    /** [first] `null`: any digit. [stroke]: the outline in px, as [RunBold] has it. */
    private data class StartKey(
        override val metricsId: String,
        val first: Char?,
        val size: Int,
        val compact: Boolean,
        val font: SecondaryFont,
        val stroke: Double,
    ) : CacheKey<Double>

    private data class SlashKey(override val metricsId: String) : CacheKey<SlashGeometry>

    /**
     * A run from x 0, drawn with an outline [stroke] px wide round each glyph of the font. A run
     * without a glyph has no ink: its edges are infinite.
     */
    internal class Glyphs(val parts: List<Part>, val advance: Double, val stroke: Double) {
        val inkLeft: Double = parts.minOfOrNull { it.l } ?: Double.POSITIVE_INFINITY
        val inkRight: Double = parts.maxOfOrNull { it.r } ?: Double.NEGATIVE_INFINITY
        val inkUp: Double = parts.maxOfOrNull { it.up } ?: Double.NEGATIVE_INFINITY
    }

    /** One glyph of a run: its ink from [l] to [r], and how far it reaches [up] the baseline. */
    internal sealed interface Part {
        val ch: Char
        val l: Double
        val r: Double
        val up: Double

        /**
         * A glyph of the font at [x], [size] px, squeezed to [k] of its height and lifted by
         * [lift]. The `up` it is made with is its ink's without the outline. `grow` is half the
         * outline: the ink grows by it left and right, and by [k] times it up. With no outline
         * every edge stays as it is, to the bit.
         */
        class Letter(
            override val ch: Char,
            box: TextBox,
            val x: Double,
            val k: Double,
            val lift: Double,
            up: Double,
            grow: Double,
            val size: Double,
        ) : Part {
            override val l: Double = out(x - box.inkLeft, -grow)
            override val r: Double = out(x + box.inkRight, grow)
            override val up: Double = out(up, k * grow)

            /** [edge] moved [by]; not at all without an outline, so that -0.0 stays -0.0. */
            private fun out(edge: Double, by: Double): Double = if (by == 0.0) edge else edge + by
        }

        /**
         * The rectangles of '.' and ':', [h] tall with corners of [radius], with their [tops] as
         * rows of the cell.
         */
        class Dots(
            override val ch: Char,
            val tops: List<Double>,
            val h: Double,
            override val l: Double,
            override val r: Double,
            override val up: Double,
            val radius: Double,
        ) : Part

        /** The compact slash: [th] thick along a row, leaning right by [lean]. */
        class Slash(
            override val ch: Char,
            val th: Double,
            val lean: Double,
            override val l: Double,
            override val r: Double,
            override val up: Double,
        ) : Part
    }
}

/**
 * A value run at its place. [left] and [right] are its advance box, [inkLeft], [inkRight] and
 * [top] its ink, the outline of a bold run included. [stroke] is that outline, 0.0 for none.
 */
internal class PlacedRun(
    private val glyphs: ValueRun.Glyphs,
    private val dx: Double,
    private val baseline: Double,
    private val le: LayoutEnv,
    private val font: SecondaryFont,
) {
    val left: Double get() = dx
    val right: Double = dx + glyphs.advance
    val inkLeft: Double = glyphs.inkLeft + dx
    val inkRight: Double = glyphs.inkRight + dx
    val top: Double = baseline - glyphs.inkUp
    val stroke: Double get() = glyphs.stroke

    /** The run's ops, as [ValueRun.place] gives them. */
    fun ops(role: ColourRole, flat: Boolean = false): List<DrawOp> =
        glyphs.parts
            .filter { !(flat && ValueRun.descends(it.ch, le, font)) }
            .flatMap { part ->
                when (part) {
                    is ValueRun.Part.Letter -> listOf(
                        DrawOp.Glyph(
                            ch = part.ch,
                            x = part.x + dx,
                            baseline = baseline - part.lift,
                            size = part.size,
                            role = role,
                            scaleY = part.k,
                            face = ValueRun.face(font),
                            stroke = glyphs.stroke,
                        ),
                    )
                    is ValueRun.Part.Dots -> part.tops.map { top ->
                        DrawOp.Box(
                            l = part.l + dx,
                            t = top,
                            r = part.r + dx,
                            b = top + part.h,
                            radius = part.radius,
                            role = role,
                        )
                    }
                    is ValueRun.Part.Slash -> {
                        val l = part.l + dx
                        val up = baseline - part.up
                        listOf(
                            DrawOp.Poly(
                                listOf(
                                    l, baseline,
                                    l + part.th, baseline,
                                    l + part.th + part.lean, up,
                                    l + part.lean, up,
                                ),
                                role,
                            ),
                        )
                    }
                }
            }
}

/**
 * How heavy a value run is drawn: the width in px of the outline round each glyph of the font
 * ([DrawOp.Glyph.stroke]), 0.0 for none; the rectangles and the compact slash grow with it. It
 * is in px, not a step, so that a key that holds it tells two outlines of one step apart.
 */
internal data class RunBold(val stroke: Double) {
    init {
        require(stroke >= 0.0) { "RunBold: the outline $stroke is below 0" }
    }

    companion object {
        /** No outline: the run as it is drawn without bold. */
        val OFF = RunBold(0.0)

        /** The outline of Bold [step] ([BoldStroke]) for a value of [sizePx] px. */
        fun of(step: Int, sizePx: Int): RunBold = RunBold(BoldStroke.stroke(step, sizePx))

        /** [style]'s Bold main value for a main of [sizePx] px. */
        fun main(style: FieldStyle, sizePx: Int): RunBold = of(style.mainBold, sizePx)

        /** [style]'s Bold second value for a second value of [sizePx] px. */
        fun second(style: FieldStyle, sizePx: Int): RunBold = of(style.secondBold, sizePx)
    }
}
