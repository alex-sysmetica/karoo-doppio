package com.alex.karoo.doppio.app.karoo

/**
 * The elevation profile of a route, from the text the Karoo sends it in: pairs of the distance
 * along the route and the elevation there, encoded as a Google polyline at precision 1, so each
 * number is held in tenths of a metre. Pure Kotlin.
 */
object ElevationProfile {
    /**
     * The pairs of [polyline] as (distance, elevation), both in m, sorted by distance. `null`, an
     * empty text and a text that is not a whole polyline of pairs give an empty list: a route
     * without a profile.
     */
    fun decode(polyline: String?): List<Pair<Double, Double>> =
        Polyline.pairs(polyline, PER_METRE).sortedBy { it.first }

    /** Precision 1: one tenth of a metre. */
    private const val PER_METRE = 10.0
}
