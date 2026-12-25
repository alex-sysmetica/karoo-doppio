package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.home.HomeSpec
import com.alex.karoo.doppio.app.core.home.HomeWorld
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ride remembers the cities it has shown, so the next one begins with another. */
class HomeCitiesTest {
    private val cities = HomeCities(MemoryKeyValue())
    private val all = HomeSpec.shipped.cities.map { it.id }

    @Test
    fun itKeepsTheLastOnesOldestFirst() {
        assertEquals(emptyList<String>(), cities.seen())
        for (c in all) cities.add(c)
        assertEquals(all.takeLast(HomeCities.KEPT), cities.seen())
        assertTrue("some are always new", HomeCities.KEPT < all.size)
    }

    @Test
    fun aCitySeenAgainMovesToTheEnd() {
        for (c in listOf("lviv", "kyiv", "kyiv", "lviv")) cities.add(c)
        assertEquals(listOf("kyiv", "lviv"), cities.seen())
    }

    /** One short ride after another, each one city long: 20 rides show all 20 cities. */
    @Test
    fun shortRidesNeverRepeatASeenCity() {
        val shown = mutableListOf<String>()
        for (ride in 1..60) {
            val visit = HomeWorld.Visit(seen = cities.seen())
            val w = HomeWorld(HomeSpec.shipped, ride, visit = visit)
            var road = 0.0
            while (w.cityAt(road) == null) {
                road += 200.0
                w.advance(road, Int.MAX_VALUE)
            }
            val city = w.cityAt(road)!!
            assertTrue("ride $ride: $city again", city !in shown.takeLast(HomeCities.KEPT))
            shown += city
            cities.add(city)
        }
        assertEquals("every city comes", all.toSet(), shown.toSet())
    }
}
