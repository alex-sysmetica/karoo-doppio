package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot.WayBack
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rider's place on the route, which the auto-switch values turn by (KE-210). */
class PlaceOnRouteTest {
    private val unknown = Reading.NoData(Why.NOT_YET)
    private val wayBack = WayBack(3 * POI_KM, listOf(25 * POI_KM))

    @Test
    fun onTheRouteItIsTheRoutesLengthLessWhatIsLeft() {
        assertPoiLive(20 * POI_KM, PoiCalcs.PLACE, poiInputs())
    }

    /** Off the route the POIs before the end of the way back are behind the rider. */
    @Test
    fun offTheRouteItIsWhereTheWayBackEnds() {
        val left = poiDestination(58 * POI_KM, onRoute = 0.0)
        val off = poiInputs(poiNav(wayBack = wayBack), left)
        assertPoiLive(25 * POI_KM, PoiCalcs.PLACE, off)
    }

    /** On a path beside the road, past the end of an older way back, the own place counts. */
    @Test
    fun offTheRoutePastTheEndOfTheWayBackItIsTheRidersOwn() {
        val left = poiDestination(50 * POI_KM, onRoute = 0.0)
        val off = poiInputs(poiNav(wayBack = wayBack), left)
        assertPoiLive(30 * POI_KM, PoiCalcs.PLACE, off)
    }

    /** The rider's own distance would be before a POI that the way back may leave out. */
    @Test
    fun offTheRouteWithoutAWayBackItIsNotKnown() {
        val off = poiInputs(destination = poiDestination(58 * POI_KM, onRoute = 0.0))
        assertEquals(unknown, PoiCalcs.PLACE.compute(off))
    }

    @Test
    fun withoutADistanceItIsNotKnown() {
        for (left in listOf(null, poiDestination(leftM = null), poiDestination(state = 1.0))) {
            assertEquals("$left", unknown, PoiCalcs.PLACE.compute(poiInputs(destination = left)))
        }
    }

    @Test
    fun aWayThatIsNoRouteHasNone() {
        for (kind in listOf(NavKind.IDLE, NavKind.DESTINATION)) {
            assertEquals("$kind", unknown, PoiCalcs.PLACE.compute(poiInputs(poiNav(kind))))
        }
    }

    /** At the end the Karoo has no distance any more, and still navigates. */
    @Test
    fun atTheEndItIsTheRoutesLength() {
        val over = poiInputs(destination = StreamSample.NotAvailable)
        assertTrue(PoiCalcs.PLACE.isOver(over))
        assertPoiLive(80 * POI_KM, PoiCalcs.PLACE, over)
        val none = poiInputs(poiNav(NavKind.IDLE), StreamSample.NotAvailable)
        assertFalse(PoiCalcs.PLACE.isOver(none))
    }
}
