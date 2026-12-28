package com.alex.karoo.doppio.app.karoo

import org.junit.Assert.assertEquals
import org.junit.Test

/** The route's own POIs, kept while the Karoo leads the rider back to it. */
class RoutePoisTest {
    private val pois = RoutePois()
    private val own = listOf(12_000.0, 32_600.0)
    private val shifted = listOf(900.0, 21_500.0)

    @Test
    fun aListThatComesWithAWayBackDoesNotReplaceTheRoutesOwn() {
        assertEquals(own, pois.of("a", own, leadsBack = false))
        assertEquals(own, pois.of("a", shifted, leadsBack = true))
        assertEquals(own, pois.of("a", emptyList(), leadsBack = true))
    }

    /** A POI added on the way is there again once the rider is on the route. */
    @Test
    fun onTheRouteTheNewestListCounts() {
        pois.of("a", own, leadsBack = false)
        val more = own + 40_000.0
        assertEquals(more, pois.of("a", more, leadsBack = false))
        assertEquals(more, pois.of("a", shifted, leadsBack = true))
    }

    /** Loaded away from the route, or after a restart there: no better list is known. */
    @Test
    fun aRouteThatStartsWithAWayBackTakesTheListItCameWith() {
        assertEquals(shifted, pois.of("a", shifted, leadsBack = true))
        assertEquals(own, pois.of("a", own, leadsBack = false))
        assertEquals(shifted, pois.of("b", shifted, leadsBack = true))
    }
}
