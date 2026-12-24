package com.alex.karoo.doppio.app.core.field.layout

import com.alex.karoo.doppio.app.core.field.Cell
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.ICON_UNITS
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.math.JsMath
import com.alex.karoo.doppio.app.core.model.IconId
import kotlin.math.max
import kotlin.math.min

/** What a name that does not fit one line at full size becomes. */
internal enum class NameMode {
    /**
     * The whole name at full size, whatever happens: over two lines in a cell that has two, else
     * on one, even where it does not fit. The Karoo names its own fields so.
     */
    WRAP,

    /** The longest short name that fits at full size, else the shortest. */
    SHORTEN,

    /** The smallest change: the longest name that fits at nearly full size. Always one line. */
    BEST_FIT,
    ;

    companion object {
        fun of(longNames: LongNames): NameMode = when (longNames) {
            LongNames.WRAP -> WRAP
            LongNames.SHORTEN -> SHORTEN
        }
    }
}

/**
 * How a header places its name and icons. By default a one-line name is centred in the space of
 * the cell's lines, and the icons with it.
 *
 * - [topLine]: a one-line name on the first of two lines instead. [capsTop]: its capitals' top
 *   at any place; it wins over [topLine].
 * - [noOverflow]: a line that would come closer to the icons than [NameRules.MIN_ICON_SPACE], or
 *   without icons run past its room, gets smaller text, in half px steps. It keeps the capitals'
 *   top of its earlier size: it is not centred again.
 * - [iconCapsTop]: the capitals' top that the icons are centred on, `null` for the one-line
 *   name's. [iconShift] moves the icons down.
 * - [pairGap]: the clear px between two icon boxes, [SecondaryRules.iconPairGap] of the style.
 * - [iconDx]: how far the icon row moves right, left where negative ([NameLines.inkDx]); the
 *   name beside icons starts that much further right too. [byShape]: each icon's shape, marks
 *   left out, is centred where its box would be ([NameLines.shapeOffset]).
 * - [legends]: how far, in px, the icons' legend columns reach past their square boxes (Header's
 *   own drawings, KE-141); the name beside icons starts that much further right.
 */
internal data class HeaderOptions(
    val mode: NameMode,
    val pairGap: Double,
    val topLine: Boolean = false,
    val capsTop: Double? = null,
    val noOverflow: Boolean = false,
    val iconCapsTop: Double? = null,
    val iconShift: Double = 0.0,
    val iconDx: Double = 0.0,
    val byShape: Boolean = false,
    val legends: Double = 0.0,
)

/**
 * One line of a name: its text size, its capitals' top and its baseline, where its ink starts
 * and the origin [x] it is drawn from.
 */
internal data class NameLine(
    val text: String,
    val size: Double,
    val capsTop: Double,
    val baseline: Double,
    val x: Double,
    val inkLeft: Double,
) {
    fun op(role: ColourRole = ColourRole.Text): DrawOp.Line =
        NameLines.lineOp(text, x, baseline, size, role)
}

/**
 * The name as a header shows it.
 *
 * - [room]: the width from [left], behind the icons, to the cell's ink edge. The name's form and
 *   its line breaks go by it; beside icons its size goes by a little less
 *   ([NameRules.MIN_ICON_SPACE]).
 * - [overflow]: a line is wider than its room. Only without [HeaderOptions.noOverflow].
 * - [how]: what the name became.
 */
internal data class NameLayout(
    val lines: List<NameLine>,
    val room: Double,
    val left: Double,
    val overflow: Boolean,
    val how: How,
) {
    enum class How { NATIVE, WRAPPED, SHORT, SMALLER, SHORT_SMALLER }

    /** `FitInfo.name`: the lines as drawn, one per line of text. */
    val text: String get() = lines.joinToString("\n") { it.text }

    /** `FitInfo.nameSize`: the first line's. */
    val size: Double get() = lines[0].size
}

/** A header: [ops] hold the icons, then the name's lines. [iconsEnd]: the icon row's right end. */
internal class Header(val ops: List<DrawOp>, val name: NameLayout, val iconsEnd: Double)

/** One icon of a header, placed ([id] is a drawing), in the role it is drawn in. */
internal data class HeaderIcon(val id: IconId, val role: ColourRole)

/** The name and the icons of a field. Labels have no letter spacing. */
internal object NameLines {
    /**
     * The header of a cell: [icons] from the left, the name against the cell's ink edge, its
     * lines in [nameRole] (a pair's is [ColourRole.Name]).
     */
    fun header(
        cell: Cell,
        name: FieldName,
        icons: List<HeaderIcon>,
        options: HeaderOptions,
        le: LayoutEnv,
        nameRole: ColourRole = ColourRole.Text,
    ): Header {
        val ids = icons.map { it.id }
        val legends = legendsPx(cell, ids, ids.size, le)
        val layout = layout(cell, name, icons.size, options.copy(legends = legends), le)
        val iconOps = icons.mapIndexed { i, icon ->
            val off = if (options.byShape) shapeOffset(cell, icon.id, le) else 0.0
            val x = iconX(cell, ids, i, options.pairGap, options.iconDx, le)
            val y = iconY(cell, options.iconCapsTop, options.iconShift - off)
            DrawOp.Icon(icon.id, x, y, cell.m.iconBox.toDouble(), icon.role)
        }
        val dx = if (icons.isEmpty()) 0.0 else options.iconDx
        return Header(
            ops = iconOps + layout.lines.map { it.op(nameRole) },
            name = layout,
            iconsEnd = cell.m.iconLeft + iconsWidth(cell, icons.size, options.pairGap) + dx +
                legends,
        )
    }

    /** The lines of [name] beside [icons] icons. */
    fun layout(
        cell: Cell,
        name: FieldName,
        icons: Int,
        options: HeaderOptions,
        le: LayoutEnv,
    ): NameLayout = Fitter(cell, name, icons, options, le).fit()

    /**
     * Where the square of icon [i] of [icons] starts in every icon row, words, singles, extras
     * and pairs alike: after the squares before it, [gap] clear px after each, and their legend
     * columns ([legendPx]), the whole row [dx] px further right (left where negative).
     */
    fun iconX(
        cell: Cell,
        icons: List<IconId>,
        i: Int,
        gap: Double,
        dx: Double,
        le: LayoutEnv,
    ): Double =
        cell.m.iconLeft + i * (cell.m.iconBox + gap) + dx + legendsPx(cell, icons, i, le)

    /**
     * The top of an icon's square, centred on a label line whose capitals start at [capsTop]
     * (`null`: the one-line name's), moved down by [shift].
     */
    fun iconY(cell: Cell, capsTop: Double? = null, shift: Double = 0.0): Double {
        val m = cell.m
        val top = capsTop ?: m.capsTop1.toDouble()
        return top + m.caps / 2.0 + m.iconDy - m.iconBox / 2.0 + shift
    }

    /**
     * How far an icon's box moves up so that the shape of [id], marks left out, is centred where
     * the box's centre would be; 0 without a drawing. A drawing whose shape sits high or low in
     * its box (the heart, elevation, descent, grade) then lines up with the others.
     */
    fun shapeOffset(cell: Cell, id: IconId, le: LayoutEnv): Double =
        le.iconInk.shapeOf(id)?.let {
            ((it.top + it.bottom) / 2 - ICON_UNITS / 2) * cell.m.iconBox / ICON_UNITS
        } ?: 0.0

    /**
     * How far the icon row moves right (left where negative) so that the icons' ink starts at
     * the cell's right inset ([SecondaryRules.baselineInkAtInset]); 0 without the rule.
     */
    fun inkDx(cell: Cell, rules: SecondaryRules, le: LayoutEnv): Double =
        if (rules.baselineInkAtInset) {
            cell.m.rightInset.toDouble() - ValueRun.iconInkLeft(cell.m, le.tokens)
        } else {
            0.0
        }

    /**
     * How far, in px, the legend column of drawing [id] reaches past its square box of [box] px
     * (`IconInk.widthOf`, Header's own drawings, KE-141): the text beside it starts that much
     * further right. 0 for a square, every plain drawing among them, and for no icon.
     */
    fun legendPx(id: IconId?, box: Double, le: LayoutEnv): Double {
        val width = id?.let(le.iconInk::widthOf) ?: return 0.0
        return max(0.0, (width - ICON_UNITS) * box / ICON_UNITS)
    }

    /** The legend columns of the first [count] of [icons] in [cell], in px. */
    fun legendsPx(cell: Cell, icons: List<IconId>, count: Int, le: LayoutEnv): Double =
        (0 until count).sumOf { legendPx(icons[it], cell.m.iconBox.toDouble(), le) }

    /** The width of [icons] icon boxes in a row, [gap] px clear between two. */
    fun iconsWidth(cell: Cell, icons: Int, gap: Double): Double =
        if (icons <= 0) 0.0 else icons * cell.m.iconBox + (icons - 1) * gap

    /** A run of text in the label's face, as a name line and the words without data are drawn. */
    fun lineOp(
        text: String,
        x: Double,
        baseline: Double,
        size: Double,
        role: ColourRole,
    ): DrawOp.Line = DrawOp.Line(text, x, baseline, size, Face.LABEL, role)

    /** Kana and the common Chinese characters, which a name may break between. */
    private fun isCjk(ch: Char): Boolean = ch in '぀'..'ヿ' || ch in '㐀'..'鿿'

    /** One name in one cell. */
    private class Fitter(
        private val cell: Cell,
        private val name: FieldName,
        icons: Int,
        private val options: HeaderOptions,
        private val le: LayoutEnv,
    ) {
        private val m = cell.m
        private val full = m.labelSize.toDouble()
        private val left = m.iconLeft + NameLines.iconsWidth(cell, icons, options.pairGap) +
            if (icons > 0) le.tokens.type.label.iconGap + options.iconDx + options.legends else 0.0
        private val room = cell.inkRight - left

        /** The width a line may take: [room], less what the least space to the icons adds. */
        private val lineRoom = room -
            if (icons > 0) NameRules.MIN_ICON_SPACE - le.tokens.type.label.iconGap else 0.0

        /** A line before its baseline is known. */
        private class Draft(val text: String, var size: Double, val capsTop: Double)

        fun fit(): NameLayout {
            var (drafts, how) = pick()
            if (options.noOverflow) {
                for (line in drafts) {
                    val w = inkWidth(line.text, line.size)
                    if (w > lineRoom) {
                        line.size = JsMath.floor(((line.size * lineRoom) / w) * 2) / 2.0
                        if (how == NameLayout.How.NATIVE) how = NameLayout.How.SMALLER
                    }
                }
            }
            var overflow = false
            val lines = drafts.map { line ->
                val box = le.metrics.text(Face.LABEL, line.size, line.text)
                if (box.inkWidth > room) overflow = true
                NameLine(
                    text = line.text,
                    size = line.size,
                    capsTop = line.capsTop,
                    baseline = line.capsTop + le.metrics.text(Face.LABEL, line.size, "H").ascent,
                    x = cell.inkRight - box.inkRight,
                    inkLeft = cell.inkRight - box.inkWidth,
                )
            }
            return NameLayout(lines, room, left, overflow, how)
        }

        private fun pick(): Pair<List<Draft>, NameLayout.How> {
            val label = name.full
            val shorts = name.shorts
            if (fits(label)) return one(label, full) to NameLayout.How.NATIVE
            return when (options.mode) {
                NameMode.SHORTEN ->
                    // The last short form may still be too wide here: [HeaderOptions.noOverflow].
                    if (shorts.isNotEmpty()) {
                        one(shorts.find(::fits) ?: shorts.last(), full) to NameLayout.How.SHORT
                    } else {
                        oneFit(label) to NameLayout.How.SMALLER
                    }
                NameMode.BEST_FIT -> {
                    val nearly = full * le.tokens.proposal.labelBothFullMin
                    val text = (listOf(label) + shorts).find { fitSize(it) >= nearly }
                    if (text == null) {
                        oneFit(shorts.lastOrNull() ?: label) to NameLayout.How.SHORT_SMALLER
                    } else {
                        one(text, min(full, fitSize(text))) to when {
                            text == label -> NameLayout.How.SMALLER
                            fits(text) -> NameLayout.How.SHORT
                            else -> NameLayout.How.SHORT_SMALLER
                        }
                    }
                }
                NameMode.WRAP -> {
                    val lines = wrap(label)
                    val wrapped = lines.size > 1
                    lines to if (wrapped) NameLayout.How.WRAPPED else NameLayout.How.NATIVE
                }
            }
        }

        private fun fits(text: String): Boolean = inkWidth(text, full) <= room

        private fun inkWidth(text: String, size: Double): Double =
            le.metrics.text(Face.LABEL, size, text).inkWidth

        /** One line, its capitals centred on the capitals of a full-size line at its place. */
        private fun one(text: String, size: Double): List<Draft> {
            val lines = m.capsTop2
            val top = options.capsTop
                ?: if (m.labelLines >= 2 && options.topLine && lines != null) lines[0].toDouble()
                else m.capsTop1.toDouble()
            val caps = (m.caps * size) / full
            return listOf(Draft(text, size, top + m.caps / 2.0 - caps / 2))
        }

        /** Two lines where the cell has them and the name has a place to break. */
        private fun wrap(text: String): List<Draft> {
            val tops = m.capsTop2
            val words = text.split(' ')
            val halves = when {
                m.labelLines < 2 || tops == null -> null
                words.size >= 2 -> {
                    // How many words go up: at least one, never all.
                    val up = (2 until words.size)
                        .takeWhile { fits(words.take(it).joinToString(" ")) }
                        .lastOrNull() ?: 1
                    words.take(up).joinToString(" ") to words.drop(up).joinToString(" ")
                }
                NameRules.CJK_WRAP_MID && text.length > 1 && text.any(::isCjk) -> {
                    val half = JsMath.ceil(text.length / 2.0)
                    text.substring(0, half) to text.substring(half)
                }
                else -> null
            }
            if (halves == null || tops == null) return one(text, full)
            return listOf(
                Draft(halves.first, full, tops[0].toDouble()),
                Draft(halves.second, full, tops[1].toDouble()),
            )
        }

        /** The largest half px at which [text] fits the room; it may be over the full size. */
        private fun fitSize(text: String): Double =
            JsMath.floor(((full * room) / inkWidth(text, full)) * 2) / 2.0

        /** One line, smaller where it has to be, never under the hard floor. */
        private fun oneFit(text: String): List<Draft> =
            one(text, max(full * le.tokens.proposal.labelMinScale, min(full, fitSize(text))))
    }
}
