package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.UnitFamily
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.model.ValueId

/**
 * The unit of a raw number. [name] says it in words. [perBase] raw numbers make one of the base
 * unit, the unit the code works in: metres, metres per second, seconds, percent.
 */
class RawUnit internal constructor(val name: String, private val perBase: Double) {
    fun toBase(raw: Double): Double = raw / perBase
    fun toRaw(base: Double): Double = base * perBase
}

/**
 * The one home of raw units and scales: what the number of a stream means, and what Doppio's own
 * calculations must answer in. No other file holds a raw scale.
 *
 * Nearly all of these units are measured on a Karoo. The `trust` of a value's row says how well its
 * unit is known, and `UnitTrustTest` lists those only reported. A unit that turns out wrong is one
 * line here: the quantity's line when every stream of it is wrong, a line in [OWN] when one is.
 */
object RawUnits {
    /** The number a zone stream gives for the first zone. */
    const val ZONE_BASE = 1

    /** Base: m/s. */
    val SPEED = RawUnit("m/s", perBase = 1.0)

    /** Base: m. */
    val DISTANCE = RawUnit("m", perBase = 1.0)

    /** Elevations, ascents, descents and heights. Base: m. */
    val ELEVATION = RawUnit("m", perBase = 1.0)

    /**
     * Base: m/h. The Karoo sends metres per second, whatever the SDK's text says: measured on a
     * ride against the height it recorded (KE-186).
     */
    val VAM = RawUnit("m/s", perBase = 1.0 / SECONDS_PER_HOUR)

    /** Base: percent, 100 for as many metres up as along. */
    val GRADE = RawUnit("percent", perBase = 1.0)

    /** Base: percent, 0 for an empty battery to 100 for a full one. */
    val BATTERY = RawUnit("percent, 0 to 100", perBase = 1.0)

    /** The loss of the battery, positive while it empties. Base: percent per hour. */
    val DRAIN = RawUnit("percent per hour", perBase = 1.0)

    /**
     * Base: °C, whatever the rider's own unit is: the SDK's maintainer says so of the air and of
     * the core temperature.
     */
    val TEMPERATURE = RawUnit("°C", perBase = 1.0)

    /** Base: W/kg. */
    val POWER_TO_WEIGHT = RawUnit("W/kg", perBase = 1.0)

    /** Base: s. */
    val DURATION = RawUnit("ms", perBase = 1_000.0)

    /**
     * An instant, as the Karoo sends `CLOCK_TIME` and the sunrise and sunset. Base: s since
     * 1970-01-01 00:00 UTC. Only the rider's zone makes it a time of day.
     */
    val CLOCK = RawUnit("ms since 1970-01-01 00:00 UTC", perBase = 1_000.0)

    /**
     * A zone number, the first zone being [ZONE_BASE]. It comes with a fraction: 2.9 is the end of
     * the second zone.
     */
    val ZONE = RawUnit("zone number", perBase = 1.0)

    /** Watts, beats and turns per minute, counts: shown as they come. */
    val AS_IT_IS = RawUnit("as it is", perBase = 1.0)

    // Between base units, for a calculation that mixes them.

    const val SECONDS_PER_HOUR = 3_600

    /** A time of day wraps here. */
    const val SECONDS_PER_DAY = 86_400

    /** A ratio of 1 in percent, such as a grade of one metre up for one along. */
    const val PERCENT_PER_ONE = 100

    /** The values whose format and unit family do not tell their raw unit. */
    private val OWN: Map<ValueId, RawUnit> = mapOf(
        ValueIds.ELEVATION_GRADE to GRADE,
        ValueIds.DOPPIO_GRADE_TO_TOP to GRADE,
        ValueIds.VERTICAL_SPEED to VAM,
        ValueIds.AVERAGE_VERTICAL_SPEED_LAP to VAM,
        ValueIds.POWER_TO_WEIGHT to POWER_TO_WEIGHT,
        ValueIds.POWER_TO_WEIGHT_LAP to POWER_TO_WEIGHT,
        ValueIds.POWER_TO_WEIGHT_LAST_LAP to POWER_TO_WEIGHT,
    )

    /**
     * The raw unit of a value: the unit of its stream, or the one its calculation answers in. A
     * new value of a known format and unit family needs no line here.
     */
    fun of(def: ValueDef): RawUnit = OWN[def.id] ?: when (def.format) {
        FormatId.DURATION -> DURATION
        FormatId.CLOCK -> CLOCK
        FormatId.PERCENT -> BATTERY
        FormatId.DRAIN -> DRAIN
        FormatId.ZONE -> ZONE
        FormatId.INT, FormatId.DEC_1, FormatId.DEC_2, FormatId.N_OF_TOTAL -> when (def.unit) {
            UnitFamily.SPEED -> SPEED
            UnitFamily.DISTANCE -> DISTANCE
            UnitFamily.ELEVATION -> ELEVATION
            UnitFamily.TEMPERATURE -> TEMPERATURE
            UnitFamily.NONE -> AS_IT_IS
        }
    }
}
