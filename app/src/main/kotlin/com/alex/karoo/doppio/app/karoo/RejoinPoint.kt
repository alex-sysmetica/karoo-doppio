package com.alex.karoo.doppio.app.karoo

import com.alex.karoo.doppio.app.core.values.NavSnapshot.WayBack
import kotlin.math.cos
import kotlin.math.hypot

/**
 * Where the way back to a route meets it. Pure Kotlin.
 *
 * The Karoo sends that distance too, but it is not settled whether it counts it from the route's
 * start or from the start of its new way. The place itself leaves no doubt, so it is looked up on
 * the route's own line. Which of two passes of it is meant is for the calculation to say.
 */
internal object RejoinPoint {
    /**
     * The length of [wayBack], and each place along the route where the route passes its last
     * point. Both lines are Google polylines at precision 5. [routeM] is the route's length as the
     * Karoo counts it: the places are on that scale. `null` when a line cannot be read, or the way
     * back does not end on the route.
     */
    fun along(route: String, routeM: Double, wayBack: String?): WayBack? {
        val back = Polyline.pairs(wayBack, PER_DEGREE)
        val end = back.lastOrNull() ?: return null
        val line = Polyline.pairs(route, PER_DEGREE)
        // Of each pass of the end, the nearest place: how far along the line, and how far off it.
        val passes = ArrayList<Pair<Double, Double>>()
        var before = 0.0
        for (k in 1 until line.size) {
            val (x1, y1) = metres(end, line[k - 1])
            val (x2, y2) = metres(end, line[k])
            val (dx, dy) = metres(line[k - 1], line[k])
            val length = hypot(dx, dy)
            // The part of this step up to its place nearest to the end, which is at 0, 0.
            val square = (x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1)
            val part = if (square == 0.0) {
                0.0
            } else {
                (-(x1 * (x2 - x1) + y1 * (y2 - y1)) / square).coerceIn(0.0, 1.0)
            }
            val offM = hypot(x1 + part * (x2 - x1), y1 + part * (y2 - y1))
            if (offM <= NEAR_M) {
                val place = before + part * length to offM
                val last = passes.lastOrNull()
                if (last == null || place.first - last.first > ONE_PASS_M) {
                    passes += place
                } else if (offM < last.second) {
                    passes[passes.lastIndex] = place
                }
            }
            before += length
        }
        if (before <= 0 || passes.isEmpty()) return null
        val lengthM = back.zipWithNext { a, b -> metres(a, b).let { (x, y) -> hypot(x, y) } }.sum()
        return WayBack(lengthM, passes.map { (alongM, _) -> alongM * routeM / before })
    }

    /**
     * [point] as metres east and north of [from], both (latitude, longitude). Flat, so it is good
     * for the length of one step and for places near [from], and nothing else is asked of it.
     */
    private fun metres(
        from: Pair<Double, Double>,
        point: Pair<Double, Double>,
    ): Pair<Double, Double> {
        val middle = Math.toRadians((from.first + point.first) / 2)
        return (point.second - from.second) * M_PER_DEGREE * cos(middle) to
            (point.first - from.first) * M_PER_DEGREE
    }

    /** Precision 5: a hundred thousandth of a degree. */
    private const val PER_DEGREE = 100_000.0

    /** A degree of latitude. */
    private const val M_PER_DEGREE = 111_195.0

    /** How far off the route's line the end of the way back still counts as on it. */
    private const val NEAR_M = 30.0

    /** Places this close along the route are one pass: the steps of a bend, not a second time. */
    private const val ONE_PASS_M = 200.0
}
