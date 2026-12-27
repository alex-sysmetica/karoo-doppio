package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.CacheKey
import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.CellMetrics
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.FitInfo
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.iconDrop
import com.alex.karoo.doppio.app.core.math.JsMath
import kotlin.math.max
import kotlin.math.min

/**
 * The field without a number: the words for the cause where the main value ends, with the second
 * value of a Baseline pair beside them, and the unset tile with its glyph and its hint.
 *
 * The header stays where the field with its numbers has it, so nothing jumps as data comes and
 * goes. The icons keep their colour.
 */
internal object EmptyLayout : FieldLayout {
    /** Two lines of the hint are this many text sizes apart. */
    private const val HINT_PITCH = 1.12

    /** How small the hint may get on one or two lines, and the short hint on its one line. */
    private const val HINT_FLOOR = 0.7
    private const val SHORT_HINT_FLOOR = 0.6

    /** The clear px between the header of the unset tile and the capitals of its hint. */
    private const val HINT_CLEAR = 4

    /** The clear rows between a 'g' and the cell's border. */
    private const val BORDER_CLEAR = 2

    override fun plan(spec: FieldSpec, le: LayoutEnv): FieldPlan =
        when (val content = spec.content) {
            is FieldContent.Unset -> unset(spec, content, le)
            is FieldContent.Values -> words(spec, content, le)
            is FieldContent.Cards -> throw IllegalArgumentException("EmptyLayout plans one card")
        }

    /**
     * Where the words and the hint sit: on the main value's baseline, lifted only as far as a
     * 'g' needs to stay clear of the cell's border, so all words of a cell share one baseline.
     */
    fun baseline(cell: Cell, le: LayoutEnv): Int {
        val g = le.metrics.text(Face.LABEL, wordsSize(le), "g").descent
        val border = le.tokens.page.borderWidth
        return min(cell.baseline, JsMath.floor(cell.m.h - border - BORDER_CLEAR - g))
    }

    /** The text size of the words: capitals of 25 px in every cell. */
    fun wordsSize(le: LayoutEnv): Double =
        le.tokens.type.empty.caps / le.tokens.type.label.capsRatio

    /**
     * The size of [text] as the words of [cell]: [wordsSize], or as much smaller as a card of a
     * row needs, to start no further left than its icon (KE-201).
     */
    fun wordsSize(text: String, cell: Cell, le: LayoutEnv): Double {
        val size = wordsSize(le)
        val room = cell.valueRight - cell.m.iconLeft
        val advance = le.metrics.text(Face.LABEL, size, text).advance
        return if (advance <= room) size else size * room / advance
    }

    /** [text] right-aligned where the main value ends, on [baseline]. */
    fun wordsOp(
        text: String,
        cell: Cell,
        le: LayoutEnv,
        baseline: Double = baseline(cell, le).toDouble(),
    ): DrawOp.Line =
        rightAligned(text, wordsSize(text, cell, le), baseline, ColourRole.Text, cell, le)

    private fun words(spec: FieldSpec, values: FieldContent.Values, le: LayoutEnv): FieldPlan {
        val main = values.main
        require(main is MainText.Words) { "EmptyLayout plans words, not $main" }
        val words = wordsOp(main.text, spec.cell, le)
        if (spec.style.layout == Layout.BASELINE && values.second != null) {
            return BaselineLayout.planWords(spec, values, words, le)
        }
        val header = header(spec, values, le)
        return plan(spec, header.ops + words, header.name, header.size)
    }

    /** The icons and the name lines of a field with words, and what `FitInfo` says of them. */
    private class WordsHeader(val ops: List<DrawOp>, val name: String, val size: Double)

    private fun header(
        spec: FieldSpec,
        values: FieldContent.Values,
        le: LayoutEnv,
    ): WordsHeader {
        val second = values.second
        if (spec.style.layout == Layout.HEADER && second != null) {
            // A Header pair puts its name by its second value's line: take the header of the
            // pair as it is with its numbers.
            val live = HeaderLayout.plan(spec.copy(content = withNumbers(values, second)), le)
            return WordsHeader(headerOps(live.ops), live.fit.name, live.fit.nameSize)
        }
        // A single's: a Baseline pair is BaselineLayout's.
        val header = NameLines.header(
            cell = spec.cell,
            name = values.name,
            icons = values.icons.map { HeaderIcon(it, ColourRole.SingleIcon) },
            options = HeaderOptions(
                NameMode.of(spec.style.longNames),
                spec.style.secondaryRules.iconPairGap,
                noOverflow = true,
                iconShift = spec.style.secondaryRules.iconDrop(spec.cell.m, spec.style.layout),
                iconDx = NameLines.inkDx(spec.cell, spec.style.secondaryRules, le),
                byShape = true,
            ),
            le = le,
            nameRole = ColourRole.Text,
        )
        return WordsHeader(header.ops, header.name.text, header.name.size)
    }

    /** The main icons and the name lines of a pair's plan: the ops before the main value's. */
    fun headerOps(ops: List<DrawOp>): List<DrawOp> =
        ops.takeWhile { it is DrawOp.Icon || it is DrawOp.Line }

    /**
     * The same pair while both values have a number: the main's sample, and the second value as
     * it is fitted ([fitSecond]).
     */
    fun withNumbers(values: FieldContent.Values, second: Second): FieldContent.Values {
        val probe = values.nameProbe
        return values.copy(
            main = MainText.Text(probe?.main ?: NO_NUMBER, live = true),
            second = fitSecond(values.copy(second = second)),
        )
    }

    private const val NO_NUMBER = "--"

    private fun unset(spec: FieldSpec, content: FieldContent.Unset, le: LayoutEnv): FieldPlan {
        val cell = spec.cell
        val header = NameLines.header(
            cell = cell,
            name = content.name,
            icons = emptyList(),
            options = HeaderOptions(
                NameMode.of(spec.style.longNames),
                spec.style.secondaryRules.iconPairGap,
                noOverflow = true,
            ),
            le = le,
        )
        // The glyph stands where a first icon does: its shape centred, its ink at the inset.
        val rules = spec.style.secondaryRules
        val drop = rules.iconDrop(cell.m, spec.style.layout)
        val box = cell.m.iconBox.toDouble()
        val dx = NameLines.inkDx(cell, rules, le)
        val glyphX = NameLines.iconX(cell, listOf(content.glyph), 0, rules.iconPairGap, dx, le)
        val glyphY =
            NameLines.iconY(cell, shift = drop - NameLines.shapeOffset(cell, content.glyph, le))
        val ink = ColourRole.UnsetInk
        val nameBottom = header.name.lines
            .maxOf { it.capsTop + (cell.m.caps * it.size) / cell.m.labelSize }
        val top = max(glyphY + box, nameBottom) + HINT_CLEAR
        val key = HintKey(le.metrics.id, cell.m, content.hint, content.hintShort, top)
        val hint = le.cache.of(key) { HintFitter(cell, content, top, le).fit() }
        val base = baseline(cell, le)
        val last = hint.lines.size - 1
        val hintOps = hint.lines.mapIndexed { i, text ->
            val y = JsMath.round(base - (last - i) * (hint.size * HINT_PITCH))
            rightAligned(text, hint.size, y.toDouble(), ink, cell, le)
        }
        val glyph = DrawOp.Icon(content.glyph, glyphX, glyphY, box, ink)
        return plan(spec, header.ops + glyph + hintOps, header.name.text, header.name.size)
    }

    /** The hint as it fits its cell: one or two [lines] at [size]. */
    private data class Hint(val lines: List<String>, val size: Double)

    private data class HintKey(
        override val metricsId: String,
        val m: CellMetrics,
        val hint: String,
        val hintShort: String,
        val top: Double,
    ) : CacheKey<Hint>

    /**
     * The hint's fit, the first that fits: one line, else two, at the words' size and then px by
     * px smaller; then the short hint on one line, down to its own floor; else the short hint at
     * that floor. A line fits between the first icon's place and the main value's right edge,
     * and the first line's capitals start at [top] or lower.
     */
    private class HintFitter(
        private val cell: Cell,
        private val content: FieldContent.Unset,
        private val top: Double,
        private val le: LayoutEnv,
    ) {
        private val full = wordsSize(le)
        private val room = cell.valueRight - cell.m.iconLeft
        private val base = baseline(cell, le)

        fun fit(): Hint =
            first(HINT_FLOOR) { size -> split(content.hint, size) }
                ?: first(SHORT_HINT_FLOOR) { size ->
                    listOf(content.hintShort).takeIf { width(it[0], size) <= room }
                }
                ?: Hint(
                    listOf(content.hintShort),
                    JsMath.round(full * SHORT_HINT_FLOOR).toDouble(),
                )

        private inline fun first(floor: Double, linesAt: (Double) -> List<String>?): Hint? {
            var size = full
            while (size >= JsMath.round(full * floor)) {
                val lines = linesAt(size)
                if (lines != null && clears(lines.size, size)) return Hint(lines, size)
                size--
            }
            return null
        }

        private fun clears(lines: Int, size: Double): Boolean {
            val caps = le.tokens.type.empty.caps * size / full
            return base - (lines - 1) * (size * HINT_PITCH) - caps >= top
        }

        /** One line where it fits, else two, split where the longer one is shortest. */
        private fun split(text: String, size: Double): List<String>? {
            if (width(text, size) <= room) return listOf(text)
            val words = text.split(' ')
            var best: List<String>? = null
            var bestWide = Double.POSITIVE_INFINITY
            for (k in 1 until words.size) {
                val two = listOf(
                    words.take(k).joinToString(" "),
                    words.drop(k).joinToString(" "),
                )
                val wide = two.maxOf { width(it, size) }
                if (wide <= room && wide < bestWide) {
                    best = two
                    bestWide = wide
                }
            }
            return best
        }

        private fun width(text: String, size: Double): Double =
            le.metrics.text(Face.LABEL, size, text).advance
    }

    private fun rightAligned(
        text: String,
        size: Double,
        baseline: Double,
        role: ColourRole,
        cell: Cell,
        le: LayoutEnv,
    ): DrawOp.Line {
        val x = cell.valueRight - le.metrics.text(Face.LABEL, size, text).advance
        return NameLines.lineOp(text, x, baseline, size, role)
    }

    private fun plan(
        spec: FieldSpec,
        ops: List<DrawOp>,
        name: String,
        nameSize: Double,
    ): FieldPlan = FieldPlan(
        w = spec.cell.m.w,
        h = spec.cell.m.h,
        ops = ops,
        fit = FitInfo(
            main = 0,
            second = 0,
            secondText = null,
            step = 0,
            stepDown = 0,
            name = name,
            nameSize = nameSize,
            sameSize = null,
            cellExact = spec.cell.exact,
            secondBaseline = null,
            labelTop = null,
            iconY = null,
        ),
        headerBandPx = 0,
    )
}
