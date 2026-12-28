package com.alex.karoo.doppio.app.core.sun

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Doppio's own sunset, for After sunset on Light or dark app? (KE-176). */
class SunTest {
    /** Sunrise and sunset as the almanacs print them, each within five minutes. */
    @Test
    fun theSunGoesDownAndComesUpWhenTheAlmanacSays() {
        almanac(WARSAW, "Europe/Warsaw", "2026-06-21", up = "04:14", down = "21:01")
        almanac(WARSAW, "Europe/Warsaw", "2026-12-21", up = "07:43", down = "15:25")
        almanac(Place(41, -74), "America/New_York", "2026-03-20", up = "06:59", down = "19:09")
        almanac(Place(-34, 151), "Australia/Sydney", "2026-12-21", up = "05:41", down = "20:05")
    }

    @Test
    fun aPolarSummerHasNoNightAndAPolarWinterNoDay() {
        val tromso = Place(70, 19)
        for (hour in 0..23) {
            val at = LocalTime.of(hour, 0)
            assertFalse(Sun.isDown(ms("2026-06-21", at, "Europe/Oslo"), tromso))
            assertTrue(Sun.isDown(ms("2026-12-21", at, "Europe/Oslo"), tromso))
        }
    }

    /** On a December afternoon the sun goes down 40 minutes sooner in the east of the zone. */
    @Test
    fun theLastRidesPlaceCountsWhileTheKarooIsInItsZone() {
        val zone = ZoneId.of("Europe/Berlin")
        val dusk = ms("2026-12-21", LocalTime.of(16, 20), zone.id)
        assertTrue(Sun.isDown(dusk, zone, LastPlace(Place(48, 15), zone.id)))
        assertFalse(Sun.isDown(dusk, zone, LastPlace(Place(48, 5), zone.id)))
        // Flown in from Tokyo, where it is night: the city of the zone it is in now.
        val day = ms("2026-12-21", LocalTime.of(15, 0), zone.id)
        val tokyo = LastPlace(Place(36, 140), "Asia/Tokyo")
        assertTrue(Sun.isDown(day, tokyo.place))
        assertFalse(Sun.isDown(day, zone, tokyo))
        assertFalse(Sun.isDown(day, zone, null))
    }

    /** A zone that names no city has a day from about 6 to 6 by its own clock. */
    @Test
    fun aZoneWithoutACityGoesByItsHours() {
        for (id in listOf("Etc/GMT-9", "Etc/GMT+8", "UTC")) {
            assertNull(ZonePlaces.of(id))
            val zone = ZoneId.of(id)
            assertTrue(id, Sun.isDown(ms("2026-05-10", LocalTime.of(5, 0), id), zone, null))
            assertFalse(id, Sun.isDown(ms("2026-05-10", LocalTime.of(8, 0), id), zone, null))
            assertFalse(id, Sun.isDown(ms("2026-05-10", LocalTime.of(16, 0), id), zone, null))
            assertTrue(id, Sun.isDown(ms("2026-05-10", LocalTime.of(19, 0), id), zone, null))
        }
    }

    /** The names of today and the older ones an Android may still report. */
    @Test
    fun everyZoneThatNamesACityHasAPlace() {
        val named = ZoneId.getAvailableZoneIds()
            .filter { '/' in it && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }
        val without = named.filter { ZonePlaces.of(it) == null }
        assertEquals(emptyList<String>(), without.sorted())
        for (old in listOf("Europe/Kiev", "Asia/Calcutta", "Poland", "Asia/Saigon")) {
            assertNotNull(old, ZonePlaces.of(old))
        }
    }

    /** North and south, east and west: no sign or column is swapped. */
    @Test
    fun theCitiesOfTheWorldLieWhereTheyDo() {
        val cities = mapOf(
            "Europe/Warsaw" to WARSAW,
            "Europe/Berlin" to Place(52, 13),
            "America/New_York" to Place(41, -74),
            "America/Sao_Paulo" to Place(-24, -47),
            "Africa/Johannesburg" to Place(-26, 28),
            "Australia/Sydney" to Place(-34, 151),
            "Pacific/Auckland" to Place(-37, 175),
        )
        for ((zone, place) in cities) assertEquals(zone, place, ZonePlaces.of(zone))
    }

    /** At noon by the zone's standard clock the sun stands high: each longitude is its zone's. */
    @Test
    fun everyPlaceLiesInItsZone() {
        val far = ZonePlaces.ids.mapNotNull { id ->
            val place = ZonePlaces.of(id)!!
            assertTrue(id, place.lat in -90..90 && place.lng in -180..180)
            val zone = runCatching { ZoneId.of(id) }.getOrNull() ?: return@mapNotNull null
            val noon = LocalDateTime.parse("2026-01-15T12:00").atZone(zone).toInstant()
            val hours = zone.rules.getStandardOffset(noon).totalSeconds / 3600.0
            val off = (hours * 15 - place.lng + 540) % 360 - 180
            id.takeIf { abs(off) > 50 }
        }
        assertEquals(emptyList<String>(), far.sorted())
    }

    private fun almanac(place: Place, zone: String, date: String, up: String, down: String) {
        val five = 5L
        val rise = LocalTime.parse(up)
        val set = LocalTime.parse(down)
        val what = "$zone $date"
        fun isDown(at: LocalTime) = Sun.isDown(ms(date, at, zone), place)
        assertTrue("$what before sunrise", isDown(rise.minusMinutes(five)))
        assertFalse("$what after sunrise", isDown(rise.plusMinutes(five)))
        assertFalse("$what before sunset", isDown(set.minusMinutes(five)))
        assertTrue("$what after sunset", isDown(set.plusMinutes(five)))
    }

    private fun ms(date: String, at: LocalTime, zone: String): Long =
        LocalDate.parse(date).atTime(at).atZone(ZoneId.of(zone)).toInstant().toEpochMilli()

    private companion object {
        val WARSAW = Place(52, 21)
    }
}
