package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.field.OverlapIcon
import kotlin.math.abs

/** A part of an icon of the distance family, as All on one box compares it. */
enum class OverlapPart(val title: String) {
    START("Start dot"),
    ROUTE("Route"),
    END("Its end"),
    MARK("Check"),
}

/** What the Agree column says of a row. */
enum class Agree {
    /** Fewer than two icons have the edge: nothing to compare. */
    NONE,

    /** Every icon has the edge in the same place. */
    SAME,

    /** The icons have the edge in more than one place. */
    PLACES,
}

/**
 * One row of All on one box's table: one [edge] of a [part] on each icon shown, in their order.
 *
 * - [values]: the edge in units, `null` where an icon has no such part.
 * - [first]: the first row of its part, the one that names the part.
 * - [places]: how many places the values stand in; [strays]: the values off the place most of
 *   them share, when there is more than one.
 */
data class EdgeRow(
    val part: OverlapPart,
    val edge: String,
    val first: Boolean,
    val values: List<Double?>,
    val places: Int,
    val strays: List<Boolean>,
) {
    val agree: Agree
        get() = when {
            values.count { it != null } < 2 -> Agree.NONE
            places == 1 -> Agree.SAME
            else -> Agree.PLACES
        }

    /** The Agree column's words: "—", "the same" or "3 places". */
    val agreeText: String
        get() = when (agree) {
            Agree.NONE -> "—"
            Agree.SAME -> "the same"
            Agree.PLACES -> "$places places"
        }
}

/**
 * The table of All on one box: where each part of the icons shown has its edges, row by row, and
 * whether the icons agree. Two values within [TOLERANCE] are in the same place; the parts were
 * measured to 1/12 of a unit. A row no icon shown has is left out. Plain and immutable: any
 * thread.
 */
object OverlapEdges {
    /** How far apart, in units, two edges may be and still be in the same place. */
    const val TOLERANCE = 0.1

    /** The table's caption. */
    const val CAPTION = "Where each part’s edges are, in units of the 38-unit box (measured to " +
        "1/12 of a unit). Green: every icon shown has it in the same place."

    /** The first column's heading. */
    const val PART_HEADING = "Part and edge"

    /** The last column's heading. */
    const val AGREE_HEADING = "Agree"

    private class Edge(val part: OverlapPart, val name: String, val of: (OverlapIcon) -> Double?)

    private val EDGES: List<Edge> = listOf(
        Edge(OverlapPart.START, "left") { it.start.l },
        Edge(OverlapPart.START, "top") { it.start.t },
        Edge(OverlapPart.START, "right") { it.start.r },
        Edge(OverlapPart.START, "bottom") { it.start.b },
        Edge(OverlapPart.ROUTE, "left") { it.route.l },
        Edge(OverlapPart.ROUTE, "top") { it.route.t },
        Edge(OverlapPart.ROUTE, "bottom") { it.route.b },
        Edge(OverlapPart.ROUTE, "top bend reaches") { it.route.r },
        Edge(OverlapPart.ROUTE, "last run ends") { it.runEnd },
        Edge(OverlapPart.END, "left") { it.end.l },
        Edge(OverlapPart.END, "top") { it.end.t },
        Edge(OverlapPart.END, "right") { it.end.r },
        Edge(OverlapPart.END, "bottom") { it.end.b },
        Edge(OverlapPart.MARK, "left") { it.mark?.l },
        Edge(OverlapPart.MARK, "top") { it.mark?.t },
        Edge(OverlapPart.MARK, "right") { it.mark?.r },
        Edge(OverlapPart.MARK, "bottom") { it.mark?.b },
    )

    /** The rows for [icons], the icons shown, in their order. */
    fun rows(icons: List<OverlapIcon>): List<EdgeRow> {
        val rows = mutableListOf<EdgeRow>()
        var last: OverlapPart? = null
        for (edge in EDGES) {
            val values = icons.map(edge.of)
            val have = values.filterNotNull()
            if (have.isEmpty()) continue
            val places = mutableListOf<Double>()
            have.forEach { v -> if (places.none { near(it, v) }) places += v }
            val shared = places.maxBy { place -> have.count { near(it, place) } }
            val strays = values.map { v -> v != null && places.size > 1 && !near(v, shared) }
            rows += EdgeRow(edge.part, edge.name, edge.part != last, values, places.size, strays)
            last = edge.part
        }
        return rows
    }

    private fun near(a: Double, b: Double): Boolean = abs(a - b) <= TOLERANCE
}
