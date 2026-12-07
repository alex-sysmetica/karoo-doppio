package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Anchor
import com.alex.karoo.doppio.app.core.field.CacheKey
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldTokens
import com.alex.karoo.doppio.app.core.field.SecondaryFont
import com.alex.karoo.doppio.app.core.field.TextBox
import com.alex.karoo.doppio.app.core.math.JsMath
import kotlin.math.min

/**
 * One value as a run of glyphs, placed glyph by glyph in the Karoo's own advances: all digits
 * are equally wide, so a number never moves as it ticks.
 *
 * - A digit ends its ink as far inside its advance as the Karoo's does: as the centred '0', plus
 *   the digit's own right bearing. Every other glyph is centred in its advance.
 * - '.' and ':' are the Karoo's rectangles, not the font's dots.
 * - A compact run has nothing below the baseline: '/' is the compact slash, and any other glyph
 *   that reaches below it is lifted onto it, and squeezed where it is taller than the digits.
 *
 * A second value in the narrow face ([SecondaryFont.NARROW]) is the name's face, set in its own
 * advances: its digits are as wide as each other too. It has none of the Karoo's rectangles and
 * bearings, and in a compact run its '/' is lifted and squeezed as any other glyph.
 *
 * A size is a whole number of px.
 */
internal object ValueRun {
    /** The size the own advance and the depth of a glyph are measured at. */
    private const val PROBE = 100

    /** A value with decimals: what [shorten] rounds. A time never matches. */
    private val DECIMAL = Regex("-?[0-9]+\\.[0-9]+")

    /**
     * The ops of [text] at [size] px in [role], in text order. [anchor] says which edge of the
     * run sits at [x]: its ink's left or right edge, or the right edge of its advance box.
     * [baseline] may lie between two pixel rows.
     *
     * [compact]: see the class. [flat] leaves out every glyph that reaches below the baseline
     * ([descends]) and keeps the others where they are: for a row probe of the digits' bottom.
     */
    fun place(
        text: String,
        size: Int,
        anchor: Anchor,
        x: Double,
        baseline: Double,
        role: ColourRole,
        le: LayoutEnv,
        compact: Boolean = false,
        flat: Boolean = false,
        font: SecondaryFont = SecondaryFont.VALUE,
    ): List<DrawOp> = run(text, size, anchor, x, baseline, le, compact, font).ops(role, flat)

    /** The same run before it has a colour: its edges, and its ops for a role. */
    fun run(
        text: String,
        size: Int,
        anchor: Anchor,
        x: Double,
        baseline: Double,
        le: LayoutEnv,
        compact: Boolean = false,
        font: SecondaryFont = SecondaryFont.VALUE,
    ): PlacedRun {
        val glyphs = glyphs(text, size, compact, baseline, le, font)
        val dx = when (anchor) {
            Anchor.INK_LEFT -> x - glyphs.inkLeft
            Anchor.INK_RIGHT -> x - glyphs.inkRight
            Anchor.RIGHT -> x - glyphs.advance
        }
        return PlacedRun(glyphs, dx, size, baseline, le, font)
    }

    /** The width of [text] in em of its size: the sum of its advances. The fit rules use it. */
    fun em(
        text: String,
        le: LayoutEnv,
        compact: Boolean = false,
        font: SecondaryFont = SecondaryFont.VALUE,
    ): Double = text.fold(0.0) { sum, ch -> sum + advance(ch, le, compact, font) }

    /**
     * The advance of [ch] in em. A letter, '/' and '%' take the font's own; every glyph of the
     * narrow face does.
     */
    fun advance(
        ch: Char,
        le: LayoutEnv,
        compact: Boolean = false,
        font: SecondaryFont = SecondaryFont.VALUE,
    ): Double {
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

    /** [text] without its decimals, rounded. Only a plain decimal number has any. */
    fun shorten(text: String): String =
        if (DECIMAL.matches(text)) JsMath.roundText(text) else text

    /** The largest whole size at which [text] alone fits the cell, at most the native size. */
    fun aloneSize(cell: Cell, text: String, le: LayoutEnv): Int =
        min(cell.m.valueSize, JsMath.floor(cell.valueRoom / em(text, le)))

    /**
     * How far the first glyph of a value can reach left of its advance box at [size]: the fit
     * keeps that much more room. A value that starts with a digit takes the worst of the ten, so
     * the fit never changes as the value ticks.
     */
    fun lead(
        text: String,
        size: Int,
        compact: Boolean,
        le: LayoutEnv,
        font: SecondaryFont = SecondaryFont.VALUE,
    ): Double {
        val first = text.firstOrNull() ?: return 0.0
        val any = if (first in '0'..'9') null else first
        return le.cache.of(LeadKey(le.metrics.id, any, size, compact, font)) {
            val chars = any?.toString() ?: "0123456789"
            chars.maxOf { ch -> -glyphs(ch.toString(), size, compact, 0.0, le, font).inkLeft }
                .coerceAtLeast(0.0)
        }
    }

    /**
     * The line where a cell's first header icon starts its ink on the 38-unit grid, which most
     * icons do: no ink of a Baseline second value starts left of it.
     */
    fun iconInkLeft(cell: CellMetrics, tokens: FieldTokens): Double =
        cell.iconLeft + (tokens.proposal.iconInkLeft / 38.0) * cell.iconBox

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

    /** The run from x 0: every glyph with its ink edges. [baseline] places only the dots. */
    private fun glyphs(
        text: String,
        size: Int,
        compact: Boolean,
        baseline: Double,
        le: LayoutEnv,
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
                    Part.Dots(ch, tops, w, h, left, left + w, baseline - tops[0])
                }
                karoo && compact && ch == '/' -> {
                    val s = slash(le)
                    val left = x + s.lsb * size
                    val h = s.h * size
                    val th = s.th * size
                    Part.Slash(ch, th, s.slope * h, left, left + th + s.slope * h, h)
                }
                else -> {
                    val box = le.metrics.text(face, px, ch.toString())
                    val own = if (karoo) number.rightBearing[ch.toString()] else null
                    val centred = x + (a - box.advance) / 2
                    if (compact && descends(ch, le, font)) {
                        val tall = box.ascent + box.descent
                        val k = min(1.0, (squeezeTo(font, le) * size) / tall)
                        Part.Letter(ch, box, centred, k, lift = k * box.descent, up = k * tall)
                    } else {
                        val at = if (own == null) centred
                        else x + a - zeroGap - own * size - box.inkRight
                        Part.Letter(ch, box, at, k = 1.0, lift = 0.0, up = box.ascent)
                    }
                }
            }
            x += a
            part
        }
        return Glyphs(parts, x)
    }

    private data class AdvanceKey(override val metricsId: String, val ch: Char, val face: Face) :
        CacheKey<Double>

    private data class DescendsKey(
        override val metricsId: String,
        val ch: Char,
        val face: Face,
    ) : CacheKey<Boolean>

    /** [first] `null`: any digit. */
    private data class LeadKey(
        override val metricsId: String,
        val first: Char?,
        val size: Int,
        val compact: Boolean,
        val font: SecondaryFont,
    ) : CacheKey<Double>

    private data class SlashKey(override val metricsId: String) : CacheKey<SlashGeometry>

    /** A run from x 0. A run without a glyph has no ink: its edges are infinite. */
    internal class Glyphs(val parts: List<Part>, val advance: Double) {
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

        /** A glyph of the font at [x], squeezed to [k] of its height and lifted by [lift]. */
        class Letter(
            override val ch: Char,
            box: TextBox,
            val x: Double,
            val k: Double,
            val lift: Double,
            override val up: Double,
        ) : Part {
            override val l: Double = x - box.inkLeft
            override val r: Double = x + box.inkRight
        }

        /** The rectangles of '.' and ':', with their [tops] as rows of the cell. */
        class Dots(
            override val ch: Char,
            val tops: List<Double>,
            val w: Double,
            val h: Double,
            override val l: Double,
            override val r: Double,
            override val up: Double,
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
 * [top] its ink.
 */
internal class PlacedRun(
    private val glyphs: ValueRun.Glyphs,
    private val dx: Double,
    private val size: Int,
    private val baseline: Double,
    private val le: LayoutEnv,
    private val font: SecondaryFont,
) {
    val left: Double get() = dx
    val right: Double = dx + glyphs.advance
    val inkLeft: Double = glyphs.inkLeft + dx
    val inkRight: Double = glyphs.inkRight + dx
    val top: Double = baseline - glyphs.inkUp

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
                            size = size.toDouble(),
                            role = role,
                            scaleY = part.k,
                            face = ValueRun.face(font),
                        ),
                    )
                    is ValueRun.Part.Dots -> part.tops.map { top ->
                        DrawOp.Box(
                            l = part.l + dx,
                            t = top,
                            r = part.r + dx,
                            b = top + part.h,
                            radius = le.tokens.type.number.dot.r * size,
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
