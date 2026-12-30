package com.alex.karoo.doppio.app.field

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * A box in the units of the 38-unit icon box, y down: its left, top, right and bottom edges. A
 * mark may reach past the box ([IconPath]).
 */
data class UnitBox(val l: Double, val t: Double, val r: Double, val b: Double) {
    val width: Double get() = r - l
    val height: Double get() = b - t

    /** True when [other] lies inside this box, up to [slack] past each side. */
    fun holds(other: UnitBox, slack: Double = 0.0): Boolean =
        other.l >= l - slack && other.t >= t - slack && other.r <= r + slack && other.b <= b + slack

    /** The smallest box round both. */
    operator fun plus(other: UnitBox): UnitBox =
        UnitBox(min(l, other.l), min(t, other.t), max(r, other.r), max(b, other.b))
}

/** A point in the units of the 38-unit icon box, y down. */
data class UnitPoint(val x: Double, val y: Double)

/** What a mark of a legend is. */
enum class MarkKind {
    /** The average bar, two-tipped: lying in Baseline, standing in Header. */
    BAR,

    /** The arrow up: a maximum, the time to sunrise. */
    UP,

    /** The arrow down: a minimum, the time to sunset. */
    DOWN,

    /** The last lap's check. */
    CHECK,

    /** The lap badge. */
    BADGE,

    /** The mountain in the lap badge's place: of the climb the rider is on. */
    CLIMB,

    /** The target's ring and dot. */
    TARGET,

    /** The number sign of the lap number. */
    NUMBER,

    /** A zone's three rising bars, one mark. */
    ZONE,
}

/**
 * A mark of a drawing: what it is, its [box], and [d], its own part of the drawing's path, filled
 * even-odd as the drawing is.
 */
data class MarkBox(val kind: MarkKind, val box: UnitBox, val d: String)

/**
 * The smallest gap between the shape and one of its marks, ink to ink: its length in units, the
 * nearest point [a] on the shape and [b] on the mark.
 */
data class PartGap(val units: Double, val a: UnitPoint, val b: UnitPoint)

/**
 * DEBUG BUILDS ONLY (src/debug): how a value icon is built, for the field app's Icons page, read
 * out of the very path a field is painted with ([of]), so it can never tell of another drawing.
 *
 * - [ink]: the whole drawing, marks included. [shape]: the drawing without its marks, as it is
 *   drawn, so cut where a mark makes it give way.
 * - [marks]: from the top down. [gaps]: one per mark, in their order, worked out when first read.
 */
class IconAnatomy private constructor(
    val ink: UnitBox,
    val shape: UnitBox,
    val marks: List<MarkBox>,
    measure: () -> List<PartGap>,
) {
    val gaps: List<PartGap> by lazy(LazyThreadSafetyMode.NONE, measure)

    /** One closed line of a path: its data as written, its corners, its box. */
    private class Ring(val d: String, val points: List<UnitPoint>) {
        val box = UnitBox(
            points.minOf { it.x }, points.minOf { it.y },
            points.maxOf { it.x }, points.maxOf { it.y },
        )
    }

    companion object {
        /**
         * The side of the icon's box. A plain shape never leaves it; every mark does, but not
         * every bar of a zone.
         */
        private const val BOX = 38.0

        /** How far past the box a line must reach to be a mark's, over the paths' rounding. */
        private const val PAST = 0.05

        /** How many bars the mark of a zone has. */
        private const val ZONE_BARS = 3

        /** How many straight pieces stand in for one curve. */
        private const val PIECES = 24

        private const val CUBIC = 6
        private val COMMANDS = Regex("([MLCZ])([^MLCZ]*)")
        private val BREAKS = Regex("[ ,]+")

        /**
         * The anatomy of [path], whose marks are [kinds], from the top down; none for a drawing
         * without marks, which is all shape. A mark's outline is a ring that leaves the 38-unit
         * box; the rings inside its box, a target's inner ring and dot, belong to it. A zone's bars
         * are the last three rings, as not each of them leaves the box. Fails when the path does
         * not hold as many marks as [kinds] says. Only the absolute M, L, C and Z of the generated
         * tables are read.
         */
        fun of(path: IconPath, kinds: List<MarkKind>): IconAnatomy {
            val rings = rings(path.d)
            val parts = when {
                kinds.isEmpty() -> emptyList()
                kinds == listOf(MarkKind.ZONE) -> listOf(rings.takeLast(ZONE_BARS))
                else -> parts(rings)
            }
            require(parts.size == kinds.size) { "${parts.size} marks in the path, not $kinds" }
            val shape = rings.filter { ring -> parts.none { ring in it } }
            require(shape.isNotEmpty()) { "no shape in the path beside $kinds" }
            val marks = parts.mapIndexed { i, part ->
                val box = part.map { it.box }.reduce(UnitBox::plus)
                MarkBox(kinds[i], box, part.joinToString("") { it.d })
            }
            return IconAnatomy(
                ink = rings.map { it.box }.reduce(UnitBox::plus),
                shape = shape.map { it.box }.reduce(UnitBox::plus),
                marks = marks,
            ) { parts.map { part -> part.map { gap(shape, it) }.minBy { it.units } } }
        }

        /** The marks that leave the box, from the top down: each its outline and what it holds. */
        private fun parts(rings: List<Ring>): List<List<Ring>> {
            val past = rings.filter { it.box.r > BOX + PAST || it.box.t < -PAST }
            return past.filter { ring -> past.none { it !== ring && it.box.holds(ring.box) } }
                .sortedBy { it.box.t }
                .map { outline -> rings.filter { outline.box.holds(it.box) } }
        }

        private fun rings(d: String): List<Ring> {
            val rings = mutableListOf<Ring>()
            var points = mutableListOf<UnitPoint>()
            val data = StringBuilder()
            for (match in COMMANDS.findAll(d)) {
                val (command, numbers) = match.destructured
                val n = numbers.trim().split(BREAKS).filter { it.isNotEmpty() }
                    .map { it.toDouble() }
                data.append(match.value)
                when (command) {
                    "M", "L" -> n.chunked(2) { points += UnitPoint(it[0], it[1]) }
                    "C" -> n.chunked(CUBIC) { points += curve(points.last(), it) }
                    else -> {
                        rings += Ring(data.toString(), points)
                        data.clear()
                        points = mutableListOf()
                    }
                }
            }
            require(points.isEmpty()) { "a path with an open line" }
            return rings
        }

        /** The points of the curve from [from] along the three points of [c], its end included. */
        private fun curve(from: UnitPoint, c: List<Double>): List<UnitPoint> = (1..PIECES).map {
            val t = it.toDouble() / PIECES
            val u = 1 - t
            fun at(p0: Double, p1: Double, p2: Double, p3: Double) =
                u * u * u * p0 + 3 * u * u * t * p1 + 3 * u * t * t * p2 + t * t * t * p3
            UnitPoint(at(from.x, c[0], c[2], c[4]), at(from.y, c[1], c[3], c[5]))
        }

        /**
         * The smallest gap between the rings of [shape] and [mark]: two outlines that do not
         * cross are nearest at a corner of one of them.
         */
        private fun gap(shape: List<Ring>, mark: Ring): PartGap {
            var best = PartGap(Double.MAX_VALUE, UnitPoint(0.0, 0.0), UnitPoint(0.0, 0.0))
            for (ring in shape) {
                for (p in ring.points) {
                    val q = nearest(p, mark)
                    val units = hypot(p.x - q.x, p.y - q.y)
                    if (units < best.units) best = PartGap(units, p, q)
                }
                for (q in mark.points) {
                    val p = nearest(q, ring)
                    val units = hypot(p.x - q.x, p.y - q.y)
                    if (units < best.units) best = PartGap(units, p, q)
                }
            }
            return best
        }

        /** The point of [ring]'s line nearest to [p]. */
        private fun nearest(p: UnitPoint, ring: Ring): UnitPoint {
            var best = ring.points.first()
            var least = Double.MAX_VALUE
            for (i in ring.points.indices) {
                val a = ring.points[i]
                val b = ring.points[(i + 1) % ring.points.size]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val length = dx * dx + dy * dy
                val t = if (length == 0.0) {
                    0.0
                } else {
                    (((p.x - a.x) * dx + (p.y - a.y) * dy) / length).coerceIn(0.0, 1.0)
                }
                val q = UnitPoint(a.x + t * dx, a.y + t * dy)
                val far = hypot(p.x - q.x, p.y - q.y)
                if (far < least) {
                    least = far
                    best = q
                }
            }
            return best
        }
    }
}
