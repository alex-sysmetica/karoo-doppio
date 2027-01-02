package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.UnitFamily
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem

/**
 * The widest text a value has on a ride, every digit a 0: `0000` for the power (KE-206). A zone bar
 * keeps clear of it from the start, so the bar never moves or gets narrower while the number does.
 *
 * It is what a ride gives, not all that [Formatter] could write: one digit more, kept free for a
 * number no rider sees, would take the bar its width, and at half width the number in it, on every
 * ride. A number that is wider all the same is drawn, and the bar gives way to it. So does the
 * small bar of the field Power to a fourth digit, for a rider who is seldom over 1000 watts
 * (`BarPlace`).
 */
object WidestText {
    /** The shape of [def] in the rider's [units]. `null` for a zone, which is no main value. */
    fun of(def: ValueDef, units: UnitPrefs): String? = when (def.format) {
        FormatId.INT -> whole(def, units)
        FormatId.DEC_1 -> tenths(def, units)
        FormatId.DEC_2 -> "00.00"
        // From 10 minutes to an hour, and from 10 hours on.
        FormatId.DURATION, FormatId.CLOCK -> "00:00"
        // A full battery.
        FormatId.PERCENT -> "000%"
        // A loss, so it has a minus. 10 percent an hour is a usual one with the map on.
        FormatId.DRAIN -> "-00%/h"
        FormatId.N_OF_TOTAL -> "00/00"
        FormatId.ZONE -> null
    }

    private fun whole(def: ValueDef, units: UnitPrefs): String = when {
        def.id in UNDER_1000 -> "000"
        // A hard frost in °C, a hot day in °F.
        def.unit == UnitFamily.TEMPERATURE ->
            if (units.temperature == UnitSystem.METRIC) "-00°" else "000°"
        // Watts: a sprint has four digits.
        def.unit != UnitFamily.ELEVATION -> "0000"
        else -> {
            // No road is 10 000 m high, but many a pass is over 10 000 feet.
            val height = if (units.elevation == UnitSystem.METRIC) "0000" else "00000"
            // Metres an hour are as many, and have a minus on the way down.
            if (def.id in CLIMB_RATES) "-$height" else height
        }
    }

    private fun tenths(def: ValueDef, units: UnitPrefs): String = when {
        // A body is never at 100 °C, and always near 100 °F.
        def.unit == UnitFamily.TEMPERATURE ->
            if (units.temperature == UnitSystem.METRIC) "00.0°" else "000.0°"
        // A ride of 100 km or miles is a usual one.
        def.unit == UnitFamily.DISTANCE -> "000.0"
        // A fast descent goes over 100 km/h, and the bar must not move there. No ride's does 100
        // miles an hour.
        def.unit == UnitFamily.SPEED && units.distance == UnitSystem.METRIC -> "000.0"
        // A descent of 10 percent and more, with its minus.
        def.id in GRADES -> "-00.0"
        // Miles an hour. Watts per kilogram: a sprint has over 10.
        else -> "00.0"
    }

    /** Beats and turns per minute, and laps. */
    private val UNDER_1000 = setOf(
        ValueIds.HEART_RATE, ValueIds.AVERAGE_HR, ValueIds.WORKOUT_HEART_RATE_TARGET,
        ValueIds.AVERAGE_LAP_HR, ValueIds.MAX_HR_LAP, ValueIds.AVERAGE_HR_LAST_LAP,
        ValueIds.CADENCE, ValueIds.AVERAGE_CADENCE, ValueIds.CADENCE_LAP,
        ValueIds.MAX_CADENCE_LAP, ValueIds.AVERAGE_CADENCE_LAST_LAP, ValueIds.LAP_NUMBER,
    )

    private val CLIMB_RATES = setOf(ValueIds.VERTICAL_SPEED, ValueIds.AVERAGE_VERTICAL_SPEED_LAP)

    private val GRADES = setOf(ValueIds.ELEVATION_GRADE, ValueIds.DOPPIO_GRADE_TO_TOP)
}
