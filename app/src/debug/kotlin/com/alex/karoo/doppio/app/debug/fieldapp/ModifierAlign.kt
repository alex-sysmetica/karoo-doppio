package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.field.IconAnatomies
import com.alex.karoo.doppio.app.field.MarkBox
import com.alex.karoo.doppio.app.field.ModifierKind
import com.alex.karoo.doppio.app.field.ModifierPlace
import com.alex.karoo.doppio.app.field.ModifierRow
import com.alex.karoo.doppio.app.field.gen.IconAnatomyGen
import kotlin.math.abs

/**
 * One row of the Icons page's modifier section: a modifier on its example icon, held to the
 * corner it shares with the other modifiers of its place.
 *
 * - [label]: the modifier ("Average bar", "Lap distance"); [value]: the example's value, the
 *   first name of its caption ("AVG SPEED").
 * - [mark]: the example's mark of [ModifierRow.mark]'s kind, to draw alone; `null` when the
 *   table has none.
 * - [wide], [right] and [edge]: the mark's width, its right edge and its outer edge (its top for
 *   a top modifier, its bottom for a bottom one), in units. [rightAlign] and [edgeAlign] say
 *   whether the two edges are on the corner's ([ModifierAlign.corner]).
 */
data class ModifierLine(
    val row: ModifierRow,
    val label: String,
    val value: String,
    val mark: MarkBox?,
    val rightAlign: EdgeAlign,
    val edgeAlign: EdgeAlign,
) {
    val wide: Double get() = row.box.width
    val right: Double get() = row.box.r
    val edge: Double get() = ModifierAlign.outerEdge(row)

    /** True when either edge is off the corner. */
    val off: Boolean get() = rightAlign == EdgeAlign.OFF || edgeAlign == EdgeAlign.OFF
}

/**
 * The Icons page's modifier section: every modifier once, the top ones and then the bottom ones,
 * each against the outer corner of the room drawn 1 unit past the 38-unit box. An edge
 * is [EdgeAlign.OK] within [MarkAlignment.TOLERANCE] of the corner's, else [EdgeAlign.OFF]; a
 * modifier that keeps a place of its own is [EdgeAlign.OWN].
 */
object ModifierAlign {
    /** The section's heading. */
    const val TITLE = "How all modifier icons align"

    /** The right edge of the corner, for both places: the room's. */
    const val CORNER_RIGHT = 39.0

    /** The heading of the table's column of the marks' widths. */
    const val WIDE_HEADING = "wide"

    /** The heading of the table's column of the marks' right edges. */
    const val RIGHT_HEADING = "right"

    /** The outer edge of [place]'s corner: the room's top or bottom. */
    fun corner(place: ModifierPlace): Double = when (place) {
        ModifierPlace.TOP -> -1.0
        ModifierPlace.BOTTOM -> 39.0
    }

    /** The heading of [place]'s part of the section. */
    fun title(place: ModifierPlace): String = when (place) {
        ModifierPlace.TOP -> "Top"
        ModifierPlace.BOTTOM -> "Bottom"
    }

    /** The heading of the table's column of [place]'s outer edge. */
    fun edgeHeading(place: ModifierPlace): String = when (place) {
        ModifierPlace.TOP -> "top"
        ModifierPlace.BOTTOM -> "bottom"
    }

    /** The name of a modifier. */
    fun label(kind: ModifierKind): String = when (kind) {
        ModifierKind.AVERAGE_BAR -> "Average bar"
        ModifierKind.MAX -> "Max"
        ModifierKind.MIN -> "Min"
        ModifierKind.LAST_LAP -> "Last lap"
        ModifierKind.TARGET -> "Target"
        ModifierKind.TO_SUNSET -> "To sunset"
        ModifierKind.TO_SUNRISE -> "To sunrise"
        ModifierKind.LAP -> "Lap"
        ModifierKind.LAP_DISTANCE -> "Lap distance"
        ModifierKind.NUMBER -> "Number"
    }

    /** The section's rows, in the order of [rows]. */
    fun lines(
        rows: List<ModifierRow> = IconAnatomyGen.modifiers,
        anatomies: IconAnatomies = IconAnatomyGen,
        uses: IconUses = IconUses(),
    ): List<ModifierLine> = rows.map { row ->
        val mark = anatomies.of(row.example)?.marks?.firstOrNull { it.kind == row.mark }
        ModifierLine(
            row = row,
            label = label(row.kind),
            value = uses.name(row.example),
            mark = mark,
            rightAlign = align(row.box.r, CORNER_RIGHT, row.own),
            edgeAlign = align(outerEdge(row), corner(row.place), row.own),
        )
    }

    /** The outer edge of [row]'s mark: its top for a top modifier, its bottom for a bottom one. */
    fun outerEdge(row: ModifierRow): Double =
        if (row.place == ModifierPlace.TOP) row.box.t else row.box.b

    /** What a chip says of [lines]: "2 of 7 not aligned", or "all aligned". */
    fun summary(lines: List<ModifierLine>): String {
        val off = lines.count { it.off }
        return if (off == 0) "all aligned" else "$off of ${lines.size} not aligned"
    }

    private fun align(at: Double, corner: Double, own: Boolean): EdgeAlign = when {
        own -> EdgeAlign.OWN
        abs(at - corner) <= MarkAlignment.TOLERANCE -> EdgeAlign.OK
        else -> EdgeAlign.OFF
    }
}
