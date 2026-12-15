package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.model.IconId

/**
 * A box in the units of the 38-unit icon box, y down: its left, top, right and bottom edges. A
 * mark may reach past the box, up to 2 units above it and 1 unit left, right and below.
 */
data class UnitBox(val l: Double, val t: Double, val r: Double, val b: Double) {
    val width: Double get() = r - l
    val height: Double get() = b - t
}

/** A point in the units of the 38-unit icon box, y down. */
data class UnitPoint(val x: Double, val y: Double)

/** What a mark on a value icon is. */
enum class MarkKind {
    /** The max or min triangle. */
    TRIANGLE,

    /** The average bar above the shape. */
    BAR,

    /** The lap badge. */
    BADGE,

    /** The last lap's check. */
    CHECK,

    /** The target's ring and dot. */
    TARGET,

    /** The arrow of the time to sunset or sunrise. */
    ARROW,

    /** The number sign of the lap number. */
    NUMBER,
}

/**
 * One shape of a mark, drawn alone: SVG path data in the units of the 38-unit box, filled with
 * the even-odd rule where [evenOdd], else non-zero.
 */
data class MarkShape(val d: String, val evenOdd: Boolean)

/**
 * A mark on an icon: what it is, its [box] and its [shapes].
 *
 * - [box]: the mark's exact extent, from its path. Every mark of a kind shares one place, so the
 *   same edges, unless it is [own].
 * - [own]: the mark keeps a place of its own on purpose (the lap distance's badge, a triangle
 *   nearer its mountain), so it is not held to the place its kind shares.
 * - [shapes]: the mark alone, as it is drawn in the icon. Empty for a [MarkKind.BADGE]: the badge
 *   is the Karoo's lap arrow made small, and the Karoo's shapes ship only inside the icons' own
 *   paths ([IconPaths]). [ring] stands in for it.
 */
data class MarkBox(
    val kind: MarkKind,
    val box: UnitBox,
    val own: Boolean,
    val shapes: List<MarkShape>,
) {
    /**
     * The circle of a [MarkKind.BADGE]'s ring, as the box it fills: as wide as [box], its bottom
     * on [box]'s bottom (the arrow's tip is the box's top). `null` for every other kind.
     */
    val ring: UnitBox?
        get() = if (kind == MarkKind.BADGE) {
            UnitBox(box.l, box.b - box.width, box.r, box.b)
        } else {
            null
        }
}

/**
 * The smallest gap between two parts of an icon, ink to ink: between the shape and its mark of
 * [kind], or, with [kind] `null` ([inside]), between two pieces of the shape itself.
 *
 * - [units]: the gap in the units of the 38-unit box, measured on a grid of 1/12 unit.
 * - [a], [b]: the nearest points; [a] on the shape, [b] on the mark or on the second piece.
 * - [px36], [px33], [px29]: the clear pixels between the shape and the mark when the 38-unit box
 *   is drawn 36, 33 or 29 px tall, as they were measured for the table, not by this app's
 *   painter. `null` for a gap [inside] the shape.
 */
data class PartGap(
    val kind: MarkKind?,
    val units: Double,
    val a: UnitPoint,
    val b: UnitPoint,
    val px36: Double?,
    val px33: Double?,
    val px29: Double?,
) {
    /** True for a gap between two pieces of the shape, not between the shape and a mark. */
    val inside: Boolean get() = kind == null

    /** The clear pixels at [size], one of [SIZES]. */
    fun pxAt(size: Int): Double? = when (size) {
        36 -> px36
        33 -> px33
        29 -> px29
        else -> throw IllegalArgumentException("no gap measured at $size px, only at $SIZES")
    }

    companion object {
        /** The pixel sizes the gaps are measured at: the Karoo's icon boxes, largest first. */
        val SIZES: List<Int> = listOf(36, 33, 29)
    }
}

/**
 * How one value icon is built, in the units of the 38-unit box.
 *
 * - [ink]: the whole drawing, marks included; [IconInk] has its top and bottom.
 * - [base]: the drawing without its marks; `null` when it has none.
 * - [marks]: in the order they are drawn.
 * - [gaps]: one per mark first, in the order of [marks], then the gaps inside the shape.
 */
data class IconAnatomy(
    val ink: UnitBox,
    val base: UnitBox?,
    val marks: List<MarkBox>,
    val gaps: List<PartGap>,
)

/** A family of icons drawn over each other on one box, their parts' edges compared. */
enum class OverlapFamily {
    /** The distance and its places: one route from a start dot to what it ends in. */
    DISTANCE,
}

/**
 * One icon of an [OverlapGroup], each part as its box: the start dot, the route, what the route
 * ends in, and a [mark] where the icon has one. [bend] is where the route's first run turns and
 * [runEnd] where its last run ends, both across the box.
 */
data class OverlapIcon(
    val id: IconId,
    val start: UnitBox,
    val route: UnitBox,
    val end: UnitBox,
    val mark: UnitBox?,
    val bend: Double,
    val runEnd: Double,
)

/** The icons of a [family], in the order they are compared. */
data class OverlapGroup(val family: OverlapFamily, val icons: List<OverlapIcon>)

/** The corner a modifier's mark shares with the other modifiers of its place. */
enum class ModifierPlace { TOP, BOTTOM }

/** A modifier a value icon can carry. The page writes the text of each. */
enum class ModifierKind {
    AVERAGE_BAR,
    MAX,
    MIN,
    LAST_LAP,
    TARGET,
    TO_SUNSET,
    TO_SUNRISE,
    LAP,
    LAP_DISTANCE,
    NUMBER,
}

/**
 * One modifier against the corner it shares with the others of its [place]: its [mark] on the
 * icon [example], where it stands by default, and that mark's [box]. [own]: it keeps a place of
 * its own on purpose (the average bar above the shape, the lap distance's badge).
 */
data class ModifierRow(
    val place: ModifierPlace,
    val kind: ModifierKind,
    val example: IconId,
    val mark: MarkKind,
    val box: UnitBox,
    val own: Boolean,
)

/**
 * DEBUG BUILDS ONLY (src/debug): how every value icon is built, for the field app's Icons page.
 * The parts of a drawing are measured before they are flattened into its one path, so the page
 * can show them over the drawing as [IconPaths] has it. Immutable and shared.
 */
interface IconAnatomies {
    /** The anatomy of a drawing; `null` for a choice id or an id without a drawing. */
    fun of(id: IconId): IconAnatomy?

    /** Every drawing, in the order of the table. */
    val ids: List<IconId>

    /** The families drawn over each other on one box. */
    val overlaps: List<OverlapGroup>

    /** Every modifier once: the top corner's first, then the bottom's. */
    val modifiers: List<ModifierRow>
}
