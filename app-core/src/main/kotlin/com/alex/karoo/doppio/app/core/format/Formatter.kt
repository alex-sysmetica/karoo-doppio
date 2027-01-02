package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.UnitFamily
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.floor

/**
 * Turns one live raw number into what the field shows. [RawUnits] says what the raw number means;
 * the rider's units and the text are made here.
 *
 * - The text is the same in every language: a point before the decimals, and `-` as the minus
 *   (the Karoo's value font has no other). It is built from integers.
 * - Decimals round half up by the magnitude, so `28.45` is `28.5` and `-2.35` is `-2.4`. A number
 *   that rounds to zero has no minus.
 * - A duration, a clock time and a zone are cut to the shown unit, never ahead.
 * - A temperature ends in its degree sign, without a C or an F.
 * - A clock value is an instant. It shows as the time of day in the rider's zone at that instant,
 *   so a change to or from summer time counts on the day it happens.
 */
object Formatter {
    /**
     * [clock24h] and [zone] are read by `CLOCK` values only: [zone] is the rider's time zone. A
     * `ZONE` value gives its zone counted from 1, with the tenth of it the rider has come through;
     * the caller clamps it to the rider's zones. A number that is not finite shows `--`. So does
     * an n of total without its total, unless the value does not need it
     * ([SourceDef.StreamPair.needsTotal]): that is n alone.
     *
     * [hours] is read by `DURATION` values only: hours and minutes also under an hour, for a value
     * that shares its unit with the other one of its Blend (`PairUnit`).
     */
    fun format(
        def: ValueDef,
        live: Reading.Live,
        units: UnitPrefs,
        clock24h: Boolean,
        zone: ZoneId,
        hours: Boolean = false,
    ): Shown {
        if (!live.value.isFinite()) return Shown.Text(NO_NUMBER)
        val raw = RawUnits.of(def)
        val base = raw.toBase(live.value)
        return when (def.format) {
            FormatId.INT -> Shown.Text(inRidersUnit(base, def.unit, units, 0))
            FormatId.DEC_1 -> {
                val text = inRidersUnit(base, def.unit, units, 1)
                Shown.Text(if (def.restsAtZero && text == ZERO_DEC_1) ZERO else text)
            }
            FormatId.DEC_2 -> Shown.Text(inRidersUnit(base, def.unit, units, 2))
            FormatId.DURATION -> Shown.Text(durationText(base, hours))
            FormatId.CLOCK -> Shown.Text(clock(base, clock24h, zone))
            FormatId.PERCENT -> Shown.Text("${decimal(base, 0)}%")
            FormatId.DRAIN -> Shown.Text(drain(base))
            FormatId.N_OF_TOTAL ->
                Shown.Text(nOfTotal(base, live.extra?.let(raw::toBase), needsTotal(def)))
            FormatId.ZONE -> zone(base, zoneSource(def).kind)
        }
    }

    /**
     * `h:mm` from one hour on, `m:ss` under it; with [hours] `h:mm` always, so 48 minutes are
     * `0:48`.
     */
    fun durationText(seconds: Double, hours: Boolean = false): String {
        val whole = wholeSeconds(seconds)
        val text = if (hours || whole >= HOUR) {
            "${whole / HOUR}:${twoDigits(whole % HOUR / MINUTE)}"
        } else {
            "${whole / MINUTE}:${twoDigits(whole % MINUTE)}"
        }
        val shown = if (hours) whole / MINUTE else whole
        return if (seconds < 0 && shown > 0) "-$text" else text
    }

    /** The magnitude of [seconds] in the whole seconds a duration shows: cut, never ahead. */
    internal fun wholeSeconds(seconds: Double): Long = micros(seconds) / MICROS

    /**
     * An "H:mm" or "HH:mm" sample text in the clock rule; unchanged when [clock24h]. Only for the
     * sample of a `CLOCK` value: a duration can read the same.
     */
    fun clockText(text: String, clock24h: Boolean): String {
        if (clock24h) return text
        val (hour, minute) = CLOCK_TEXT.matchEntire(text)?.destructured ?: return text
        return "${hour12(hour.toInt())}:$minute"
    }
}

/** What stands where a number is missing, as on every field without one. */
private const val NO_NUMBER = "--"

/** A zero with one decimal, and the bare one of a value that rests there. */
private const val ZERO_DEC_1 = "0.0"
private const val ZERO = "0"

private const val METRES_PER_KM = 1_000.0
private const val METRES_PER_MILE = 1_609.344
private const val METRES_PER_FOOT = 0.3048

/** What stands after a temperature, in °C and in °F alike. */
private const val DEGREE = "°"
private const val FAHRENHEIT_PER_CELSIUS = 1.8
private const val FAHRENHEIT_AT_ZERO = 32.0

private const val MINUTE = 60
private const val HOUR = RawUnits.SECONDS_PER_HOUR
private const val DAY = RawUnits.SECONDS_PER_DAY

/** The parts of one in which a number is held before it is rounded or cut. */
private const val MICROS = 1_000_000L

/** Far above every number a ride gives, and low enough that its millionths fit a `Long`. */
private const val LIMIT = 1e12

private val CLOCK_TEXT = Regex("([01]?[0-9]|2[0-3]):([0-5][0-9])")

/** [base] in the rider's unit as a text, with the sign of its unit where the field shows one. */
private fun inRidersUnit(base: Double, family: UnitFamily, units: UnitPrefs, decimals: Int) =
    decimal(inRidersUnit(base, family, units), decimals) +
        if (family == UnitFamily.TEMPERATURE) DEGREE else ""

/** The profile has no unit for speed: it follows the distance. */
private fun inRidersUnit(base: Double, family: UnitFamily, units: UnitPrefs): Double =
    when (family) {
        UnitFamily.NONE -> base
        UnitFamily.SPEED -> base * HOUR / metresOf(units.distance)
        UnitFamily.DISTANCE -> base / metresOf(units.distance)
        UnitFamily.ELEVATION -> when (units.elevation) {
            UnitSystem.METRIC -> base
            UnitSystem.IMPERIAL -> base / METRES_PER_FOOT
        }
        UnitFamily.TEMPERATURE -> when (units.temperature) {
            UnitSystem.METRIC -> base
            UnitSystem.IMPERIAL -> base * FAHRENHEIT_PER_CELSIUS + FAHRENHEIT_AT_ZERO
        }
    }

private fun metresOf(distance: UnitSystem): Double = when (distance) {
    UnitSystem.METRIC -> METRES_PER_KM
    UnitSystem.IMPERIAL -> METRES_PER_MILE
}

/**
 * The magnitude of [value] in whole millionths. A double can sit a hair below the number it
 * stands for: `1.005 * 100` is `100.49999999999999`, and a speed turned from m/s into km/h is a
 * product too. Whole millionths take the hair away; what follows is integer arithmetic.
 */
private fun micros(value: Double): Long =
    (abs(value).coerceAtMost(LIMIT) * MICROS + 0.5).toLong()

/** [value] in whole parts of one, [perOne] of them, rounded half away from zero. */
private fun rounded(value: Double, perOne: Long): Long {
    val part = MICROS / perOne
    val magnitude = (micros(value) + part / 2) / part
    return if (value < 0) -magnitude else magnitude
}

private fun decimal(value: Double, decimals: Int): String {
    var perOne = 1L
    repeat(decimals) { perOne *= 10 }
    val scaled = rounded(value, perOne)
    if (decimals == 0) return scaled.toString()
    val sign = if (scaled < 0) "-" else ""
    val fraction = (abs(scaled) % perOne).toString().padStart(decimals, '0')
    return "$sign${abs(scaled) / perOne}.$fraction"
}

/**
 * The time of day in [zone] at the instant [seconds] after 1970-01-01 00:00 UTC: `HH:mm`, or
 * `h:mm` with no mark for the half of the day. Past midnight it starts again.
 */
private fun clock(seconds: Double, clock24h: Boolean, zone: ZoneId): String {
    val instant = seconds.coerceIn(-LIMIT, LIMIT)
    val local = instant + offsetSeconds(instant, zone)
    val whole = micros(local.mod(DAY.toDouble())) / MICROS % DAY
    val hour = whole / HOUR
    val shown = if (clock24h) twoDigits(hour) else hour12(hour.toInt()).toString()
    return "$shown:${twoDigits(whole % HOUR / MINUTE)}"
}

/** The offset of [zone] from UTC at the instant [seconds], summer time included. */
private fun offsetSeconds(seconds: Double, zone: ZoneId): Int =
    zone.rules.getOffset(Instant.ofEpochSecond(floor(seconds).toLong())).totalSeconds

private fun hour12(hour: Int): Int = (hour + 11) % 12 + 1

private fun twoDigits(n: Long): String = n.toString().padStart(2, '0')

/** A loss, so it has a minus, unless it rounds to zero. A battery that gains loses nothing. */
private fun drain(lossPerHour: Double): String = "${-maxOf(rounded(lossPerHour, 1), 0)}%/h"

private fun nOfTotal(n: Double, total: Double?, needsTotal: Boolean): String = when {
    total?.isFinite() == true -> "${decimal(n, 0)}/${decimal(total, 0)}"
    needsTotal -> NO_NUMBER
    else -> decimal(n, 0)
}

private fun needsTotal(def: ValueDef): Boolean =
    (def.source as? SourceDef.StreamPair)?.needsTotal ?: true

/**
 * The zone of a raw zone number: its whole part. The rest says how far through the zone the rider
 * is, so 2.9 is still zone 2 (KE-186), and is cut to its tenth in the same way: 2.96 is 2.9.
 */
private fun zone(raw: Double, kind: ZoneKind): Shown.Zone {
    val micros = micros(raw)
    val whole = micros / MICROS
    val tenth = micros % MICROS / (MICROS / 10)
    return Shown.Zone(
        n = (if (raw < 0) -whole else whole).toInt() - RawUnits.ZONE_BASE + 1,
        tenth = if (raw < 0) 0 else tenth.toInt(),
        kind = kind,
    )
}

private fun zoneSource(def: ValueDef): SourceDef.ZoneStream =
    requireNotNull(def.source as? SourceDef.ZoneStream) {
        "Formatter: ${def.id.value} has the format ZONE and no zone stream"
    }
