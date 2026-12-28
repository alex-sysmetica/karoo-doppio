package com.alex.karoo.doppio.app.core.values

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    /** A new way to the same end is no new navigation: the Karoo makes one at each wrong turn. */
    @Test
    fun anotherEndIsAnotherNavigation() {
        val back = route.copy(wayBack = NavSnapshot.WayBack(900.0, listOf(12_000.0)))
        assertTrue(back.leadsWhere(route))
        assertTrue(onTheWay.leadsWhere(place))
        assertFalse(route.copy(target = 7).leadsWhere(route))
        assertFalse(route.copy(reversed = true).leadsWhere(route))
        assertFalse(place.copy(target = 7).leadsWhere(place))
        assertFalse(place.leadsWhere(route))
        assertFalse(route.leadsWhere(idle))
    }

    @Test
    fun theRouteAndTheEndForgetThePlace() {
        assertEquals(route, route.after(onTheWay))
        assertEquals(idle, idle.after(onTheWay))
        assertEquals(place, place.after(idle.after(onTheWay)))
    }
}
