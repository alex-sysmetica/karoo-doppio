package com.alex.karoo.doppio.app.karoo

/** The points of interest (POIs) of a route as one list of distances along it. Pure Kotlin. */
object PoiDistances {
    /**
     * Every distance along the route of every POI in [pois], in m, sorted. A route can pass one
     * POI more than once, so a POI may give several distances: each one is kept. A distance that
     * is not a finite number is left out.
     *
     * [pois]: the distances along the route of each POI, as the Karoo lists them.
     */
    fun along(pois: List<List<Double>>): List<Double> =
        pois.flatten().filter { it.isFinite() }.sorted()
}
