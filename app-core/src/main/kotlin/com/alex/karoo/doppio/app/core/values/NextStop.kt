package com.alex.karoo.doppio.app.core.values

import kotlin.math.min

/**
 * What the rider comes to next, a point of interest (POI) or only the destination: what the
 * auto-switch values of `AutoRule.POI_FIRST` turn by (KE-210). There is one for all of them, so
 * they turn together. Pure; one caller at a time.
 *
 * It asks the way, never whether a value has a number: a number is also missing while the Karoo
 * works out a way, and then the destination would show for a moment, or for minutes.
 *
 * - The destination is next once the rider is at the last POI of the route ([REACHED_M]), or at
 *   the route's end. A POI is next again when the last one is more than [AGAIN_M] ahead. Between
 *   the two the side stays, so a stop at the POI does not turn it to and fro.
 * - A way without POIs has the destination next at once: a route that has none, a reversed one, a
 *   destination without a route.
 * - A place the rider chose while a route was loaded is a POI itself ([NavSnapshot.onTheWay]).
 *   The route that comes back after it goes on from the rider's last place on it, also from its
 *   last stretch.
 * - While the rider's place is not known the side stays. Another way starts on the POI side.
 * - The Karoo can take the start of a loop for its end. So a place that lies far on from the last
 *   one ([isFar]) counts only once the rider has ridden [SURE_M] on from it. The end of a way back
 *   counts at once, as it stands still while the rider rides to it: but not one in the last
 *   stretch for a rider who has not left the start yet. After a place on the way they have, if
 *   that way back cannot lead to the start.
 */
class NextStop {
    enum class Side { POI, DESTINATION }

    private var way: NavSnapshot? = null

    /** The last route: it can come again after a place on the way, or loaded once more. */
    private var route: NavSnapshot? = null

    /** The rider's last place on [route] that counted, in m along it. */
    private var placeM: Double? = null

    /** The rider was more than [END_M] along the route since it started. */
    private var hasLeft = false

    /** The route came back after a place on the way, and no place on it counted since. */
    private var isBack = false

    /** The nearest of the places that lie far on and do not count yet. */
    private var farM: Double? = null

    var side = Side.POI
        private set

    /** The side for the way [nav] and the rider's place [alongM] on it, `null` while not known. */
    fun take(nav: NavSnapshot, alongM: Double?): Side {
        val before = way
        way = nav
        // Without a way the last side stays, and shows what it has without a route.
        if (nav.kind == NavKind.IDLE) return side
        if (before?.leadsWhere(nav) != true) {
            starts(nav, comesBack = before?.onTheWay == true)
        } else if (!before.hasPois && nav.hasPois) {
            // The POIs of a route can come a moment after the route itself.
            side = Side.POI
        }
        when {
            nav.onTheWay -> Unit
            !nav.hasPois -> side = Side.DESTINATION
            alongM != null && counts(alongM, nav) -> side = sideAt(alongM, nav)
        }
        return side
    }

    /** A ride starts: the way it is on starts too. */
    fun startAnew() {
        way = null
    }

    /** [comesBack]: after a place on the way, and not from its start. */
    private fun starts(nav: NavSnapshot, comesBack: Boolean) {
        side = Side.POI
        farM = null
        hasLeft = false
        isBack = false
        if (nav.kind != NavKind.ROUTE) return
        val isSame = route?.leadsWhere(nav) == true
        route = nav
        // A route that was ridden to its end starts at its start.
        placeM = placeM?.takeIf {
            isSame && (comesBack || it < (nav.routeDistanceM ?: 0.0) - END_M)
        }
        isBack = comesBack && placeM != null
    }

    private fun sideAt(alongM: Double, nav: NavSnapshot): Side {
        val aheadM = nav.poiDistancesM.last() - alongM
        return when {
            aheadM <= REACHED_M || alongM >= (nav.routeDistanceM ?: Double.MAX_VALUE) ->
                Side.DESTINATION
            aheadM > AGAIN_M -> Side.POI
            else -> side
        }
    }

    /** Whether the rider is taken to be at [alongM]. It is the last place then. */
    private fun counts(alongM: Double, nav: NavSnapshot): Boolean {
        if (isFar(alongM, nav)) {
            // The very end is what the Karoo says at the start of a loop: nobody rode there.
            if (alongM >= (nav.routeDistanceM ?: 0.0)) return false
            val from = min(farM ?: alongM, alongM)
            farM = from
            if (alongM - from < SURE_M) return false
        }
        farM = null
        isBack = false
        placeM = alongM
        if (alongM > END_M) hasLeft = true
        return true
    }

    /**
     * More than half the route on from the last place, or from the start before there is one. The
     * very end, which the Karoo also gives when it has no distance any more, is far from anywhere
     * but the last [END_M]: the rider rode along the route, unless it only came back now.
     */
    private fun isFar(alongM: Double, nav: NavSnapshot): Boolean {
        val routeM = nav.routeDistanceM ?: return true
        val back = nav.wayBack
        if (back != null) {
            val isNotToStart = isBack && back.endsM.none { it <= END_M }
            if (hasLeft || alongM < routeM - END_M || isNotToStart) return false
        }
        val limitM = if (alongM >= routeM && !isBack) min(END_M, routeM / 2) else routeM / 2
        return alongM - (placeM ?: 0.0) > limitM
    }

    private val NavSnapshot.hasPois: Boolean
        get() = kind == NavKind.ROUTE && !reversed && poiDistancesM.isNotEmpty()

    companion object {
        /**
         * As near as this before the last POI, or anywhere after it, the rider is there: a stop is
         * rarely on the metre. The way to the POI is drawn as 0.0 from here on anyway.
         */
        const val REACHED_M = 20.0

        /** The last POI is ahead again from here on: more than a place shakes while standing. */
        const val AGAIN_M = 50.0

        /** So far on along the route, nobody takes its start for its end any more. */
        const val SURE_M = 200.0

        /** The last stretch of a route, where its end may come at any moment. */
        const val END_M = 1_000.0
    }
}
