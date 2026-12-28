package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.field.ZoneSpot

/**
 * Where a number stands in the rider's zones, worked out as the Karoo does for its own zone fields
 * (KE-206): how far it is from the zone's lowest number to its highest, cut to a tenth, 9 at most.
 * So a bar made from a heart rate agrees with a zone the Karoo sends beside it.
 *
 * It counts in whole numbers, and takes the number as it is shown: the bar then says the same as
 * the number beside it, and changes no more often.
 */
object ZoneRule {
    /** Over the end of the last zone. Within a zone there are 9 tenths at most. */
    private const val OVER = 10

    /**
     * Whether [zones] say where a number stands: there is one, and each starts higher than the one
     * before. A profile without a threshold can have zones that are all 0.
     */
    fun usable(zones: List<IntRange>): Boolean =
        zones.isNotEmpty() && zones.zipWithNext().all { (a, b) -> a.first < b.first }

    /**
     * The spot of [shown] in [usable] [zones]: in the last one that starts at it or below, so a
     * number between two zones is at the end of the lower one, and one under all of them at the
     * start of the first.
     */
    fun spot(shown: Int, zones: List<IntRange>): ZoneSpot {
        val at = zones.indexOfLast { it.first <= shown }.coerceAtLeast(0)
        val zone = zones[at]
        if (at == zones.lastIndex && shown > zone.last) return ZoneSpot(at + 1, OVER)
        val width = zone.last.toLong() - zone.first
        val through = shown.toLong() - zone.first
        val tenth = if (width <= 0 || through <= 0) 0 else through * 10 / width
        return ZoneSpot(at + 1, tenth.coerceAtMost(9).toInt())
    }

    /**
     * How far [shown] is from the start of its zone to the start of the next one, 0 to 1: without a
     * step from zone to zone, for an example that rides through them ([ZoneRides]).
     */
    fun through(shown: Int, zones: List<IntRange>): Double {
        val at = spot(shown, zones).n - 1
        val from = zones[at].first
        val to = zones.getOrNull(at + 1)?.first ?: (zones[at].last + 1)
        return if (to <= from) 0.0 else ((shown - from).toDouble() / (to - from)).coerceIn(0.0, 1.0)
    }
}
