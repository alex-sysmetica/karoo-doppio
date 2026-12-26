package com.alex.karoo.doppio.app.core.values

import org.junit.Assert.assertEquals
import org.junit.Test

/** Whether a destination is a point on the way of a route that was loaded. */
class NavSnapshotTest {
    private val idle = NavSnapshot(NavKind.IDLE, null, false, emptyList())
    private val route = NavSnapshot(NavKind.ROUTE, 80_000.0, false, listOf(15_000.0))
    private val place = NavSnapshot(NavKind.DESTINATION, null, false, emptyList())
    private val onTheWay = place.copy(onTheWay = true)

    @Test
    fun aPlaceThatTakesTheRoutesPlaceIsOnTheWay() {
        assertEquals(onTheWay, place.after(route))
        // The Karoo tells the same place again with each new way there.
        assertEquals(onTheWay, place.after(onTheWay))
    }

    @Test
    fun aPlaceWithoutARouteIsADestination() {
        assertEquals(place, place.after(idle))
        assertEquals(place, place.after(place))
    }

    @Test
    fun theRouteAndTheEndForgetThePlace() {
        assertEquals(route, route.after(onTheWay))
        assertEquals(idle, idle.after(onTheWay))
        assertEquals(place, place.after(idle.after(onTheWay)))
    }
}
