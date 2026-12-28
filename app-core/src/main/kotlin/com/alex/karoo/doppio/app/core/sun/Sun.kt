package com.alex.karoo.doppio.app.core.sun

import java.time.Instant
import java.time.ZoneId
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** A place on the earth to a whole degree: [lat] north, [lng] east. Close enough for a sunset. */
data class Place(val lat: Int, val lng: Int)

/**
 * Where a ride was last (KE-176): its [place], and the id of the time [zone] the Karoo had there.
 * It stays on the Karoo, and it is a whole degree wide, so it names a region and no address.
 */
data class LastPlace(val place: Place, val zone: String)

/**
 * Whether the sun is down where the Karoo is (KE-176). The Karoo tells its own sunset only in a
 * ride, so Doppio works it out, from the time and a place alone: no network and no permission.
 */
object Sun {
    /**
     * Whether the sun is down at [epochMs] for a Karoo in [zone]. The place is the one of the last
     * ride while the Karoo is still in that ride's zone: after a flight it would be hours off.
     * Else it is the zone's own city: about an hour off at the edges of most zones, some hours
     * at the far edge of a very wide one, and more in the far north.
     */
    fun isDown(epochMs: Long, zone: ZoneId, last: LastPlace?): Boolean {
        val place = last?.takeIf { it.zone == zone.id }?.place
            ?: ZonePlaces.of(zone.id)
            ?: onTheEquator(epochMs, zone)
        return isDown(epochMs, place)
    }

    /**
     * Whether the sun is down at [epochMs] at [place]: its upper edge is under the horizon, as a
     * sunset is counted. In a polar summer it never is, in a polar winter it always is.
     */
    fun isDown(epochMs: Long, place: Place): Boolean = altitude(epochMs, place) < HORIZON

    /**
     * How high the sun's middle stands, in degrees, by the low-precision formulas of the
     * Astronomical Almanac: right to about a hundredth of a degree from 1950 to 2050.
     */
    internal fun altitude(epochMs: Long, place: Place): Double {
        val days = (epochMs - J2000_MS) / DAY_MS
        val meanLongitude = 280.460 + 0.9856474 * days
        val anomaly = Math.toRadians(357.528 + 0.9856003 * days)
        val longitude =
            Math.toRadians(meanLongitude + 1.915 * sin(anomaly) + 0.020 * sin(2 * anomaly))
        val tilt = Math.toRadians(23.439 - 0.0000004 * days)
        val ascension = atan2(cos(tilt) * sin(longitude), cos(longitude))
        val declination = asin(sin(tilt) * sin(longitude))
        val sidereal = (18.697374558 + 24.06570982441908 * days) % 24 * 15 + place.lng
        val hourAngle = Math.toRadians(sidereal) - ascension
        val lat = Math.toRadians(place.lat.toDouble())
        return Math.toDegrees(
            asin(sin(lat) * sin(declination) + cos(lat) * cos(declination) * cos(hourAngle)),
        )
    }

    /** For a zone no city is known of: its hours alone, with the sun down from about 6 to 6. */
    private fun onTheEquator(epochMs: Long, zone: ZoneId): Place {
        val offset = zone.rules.getStandardOffset(Instant.ofEpochMilli(epochMs))
        return Place(lat = 0, lng = offset.totalSeconds / SECONDS_A_DEGREE)
    }

    /** The sun's radius and the bend of its light in the air, in degrees. */
    private const val HORIZON = -0.833

    /** 2000-01-01 12:00 UTC. */
    private const val J2000_MS = 946_728_000_000L
    private const val DAY_MS = 86_400_000.0
    private const val SECONDS_A_DEGREE = 240
}
