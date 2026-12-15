package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.field.IconAnatomies
import com.alex.karoo.doppio.app.field.MarkBox
import com.alex.karoo.doppio.app.field.MarkKind
import com.alex.karoo.doppio.app.field.UnitBox
import com.alex.karoo.doppio.app.field.gen.IconAnatomyGen
import kotlin.math.abs

/** How an edge of a mark stands against the same edge of the other marks of its set. */
enum class EdgeAlign {
    /** Every mark of the set has the edge in the same place. */
    OK,

    /** The marks of the set have the edge in more than one place. */
    OFF,

    /** The mark keeps a place of its own on purpose: it is held to no set. */
    OWN,
}

/** One edge of a [UnitBox]. */
enum class UnitEdge {
    LEFT,
    TOP,
    RIGHT,
    BOTTOM,
    ;

    /** Where this edge of [box] is, in units. */
    fun of(box: UnitBox): Double = when (this) {
        LEFT -> box.l
        TOP -> box.t
        RIGHT -> box.r
        BOTTOM -> box.b
    }
}

/**
 * Whether the marks of the Icons page share their places. A mark's set is every mark of its
 * kind at the same end of the box, top or bottom ([low]); the lap number's number sign counts as
 * a lap badge. A mark that keeps a place of its own ([MarkBox.own]) joins no set.
 *
 * Each edge is judged for the whole set: [EdgeAlign.OK] when every mark of the set has it within
 * [TOLERANCE] of the first mark's, else [EdgeAlign.OFF] on every mark of the set, so one stray
 * mark shows on all of them.
 *
 * [marks]: every mark on the page, in page order. Immutable once built: any thread.
 */
class MarkAlignment(marks: List<MarkBox>) {
    private data class Key(val kind: MarkKind, val low: Boolean)

    /** The edges each set shares. */
    private val shared: Map<Key, Set<UnitEdge>> =
        marks.filterNot { it.own }.groupBy { key(it) }.mapValues { (_, set) ->
            UnitEdge.entries.filter { edge ->
                set.all { abs(edge.of(it.box) - edge.of(set.first().box)) <= TOLERANCE }
            }.toSet()
        }

    /** How [edge] of [mark] stands. A mark that is in no set agrees with itself. */
    fun of(mark: MarkBox, edge: UnitEdge): EdgeAlign = when {
        mark.own -> EdgeAlign.OWN
        shared[key(mark)]?.contains(edge) == false -> EdgeAlign.OFF
        else -> EdgeAlign.OK
    }

    companion object {
        /** How far apart, in units, two edges may be and still be in the same place. */
        const val TOLERANCE = 0.02

        /** The box's centre line, across. */
        private const val CENTRE = 19.0

        /** True for a mark at the bottom of the box: its centre is below the box's. */
        fun low(box: UnitBox): Boolean = (box.t + box.b) / 2 > CENTRE

        /** The page's alignment: every mark of [ids], in their order. */
        fun page(
            anatomies: IconAnatomies = IconAnatomyGen,
            ids: List<IconId> = IconFamilies.ids,
        ): MarkAlignment = MarkAlignment(ids.flatMap { anatomies.of(it)?.marks.orEmpty() })

        private fun key(mark: MarkBox): Key {
            val kind = if (mark.kind == MarkKind.NUMBER) MarkKind.BADGE else mark.kind
            return Key(kind, low(mark.box))
        }
    }
}
