package com.alex.karoo.doppio.app.karoo

/**
 * The places of the points of interest (POIs) along the loaded route. Pure Kotlin, one per port,
 * for one thread.
 *
 * While the Karoo leads the rider back to the route it lists the climbs from the start of its new
 * way, and may do so with the POIs. So the list of the route itself is kept meanwhile: the one that
 * came with the same route and without a way back.
 */
internal class RoutePois {
    private var route: String? = null
    private var kept = emptyList<Double>()

    /** The POIs of [route], given the ones [listed] now. [leadsBack]: a way back came with them. */
    fun of(route: String, listed: List<Double>, leadsBack: Boolean): List<Double> {
        if (!leadsBack || route != this.route) {
            this.route = route
            kept = listed
        }
        return kept
    }
}
