package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why

/**
 * The way to the next point of interest (POI) on a loaded route: how far, how long, when, and how
 * much up and down before it. The answers are unrounded, in the raw units of [RawUnits].
 *
 * - The next POI is the first one that is not behind the rider. At the POI itself the way is 0. A
 *   route can pass one POI more than once: each pass counts.
 * - Without a route or a destination every answer is `NoData(NO_ROUTE)`. Whatever else is missing
 *   is `NoData(NO_POI_AHEAD)`: a destination without a route, a reversed route, no POI ahead, no
 *   speed above 0, a profile that does not reach that far, an input without its number.
 * - Off the route the way to the POI is the way back and the route from there on. The Karoo does
 *   not say how much up and down the way back has, so the ascent and the descent count from the
 *   place where it meets the route, as the Karoo's own climb left does.
 * - There is no hold here: only the samples of now count. [DerivedCalc.isGap] says when the number
 *   is missing for a moment only.
 */
object PoiCalcs {
    // What no source settles yet. Each is one line, to be compared with the Karoo on a ride.

    /** The speed the rider is taken to keep up to the POI. */
    internal val SPEED_MODEL: ValueId = ValueIds.AVERAGE_SPEED

    /**
     * The rider's distance along the route, from the route's length and the distance to its end,
     * all in m. The Karoo gives no such number. Off the route the distance to the end holds the
     * way back too, so the answer lies that much before the place where the way back ends, and
     * below 0 when the way back is longer than the route up to there.
     */
    internal val RIDER_DISTANCE_M: (routeM: Double, toDestinationM: Double) -> Double =
        { routeM, toDestinationM -> routeM - toDestinationM }

    /** A step of the profile smaller than this counts for nothing. 0: every step counts. */
    internal const val SMOOTHING_M = 0.0

    /**
     * How far the rider and the POI may lie outside the profile. The profile comes in tenths of a
     * metre, so its last point can be a little short of a POI at the route's end.
     */
    internal const val PROFILE_SLACK_M = 0.1

    private val toDestination = StreamInput.of(ValueIds.DISTANCE_TO_DESTINATION)
    private val speed = StreamInput.of(SPEED_MODEL)
    private val clock = StreamInput.of(ValueIds.CLOCK_TIME)

    val TO_POI: DerivedCalc = calc(toDestination) { _, way ->
        RawUnits.DISTANCE.toRaw(way.poiM - way.riderM)
    }

    val TIME_TO_POI: DerivedCalc = calc(toDestination, speed) { i, way ->
        secondsFor(way, i)?.let(RawUnits.DURATION::toRaw)
    }

    /**
     * The instant the rider is at the POI, as the clock is one. The formatter makes it a time of
     * day in the rider's zone, so past midnight it starts again at 0.
     */
    val ETA_AT_POI: DerivedCalc = calc(toDestination, speed, clock) { i, way ->
        val now = clock.read(i)
        val seconds = secondsFor(way, i)
        if (now == null || seconds == null) null else RawUnits.CLOCK.toRaw(now + seconds)
    }

    val ASCENT_TO_POI: DerivedCalc = calc(toDestination) { i, way ->
        sumOfSteps(i.nav.routeElevation, way.routeFromM, way.poiM, up = true)
            ?.let(RawUnits.ELEVATION::toRaw)
    }

    val DESCENT_TO_POI: DerivedCalc = calc(toDestination) { i, way ->
        sumOfSteps(i.nav.routeElevation, way.routeFromM, way.poiM, up = false)
            ?.let(RawUnits.ELEVATION::toRaw)
    }

    /**
     * The sum of the rises ([up]) or of the drops of [profile] from [fromM] to [toM], both
     * distances along the route, with the elevation at each end on the line between its two
     * points. `null` when the profile does not cover both ends.
     *
     * It is no difference of two elevations: a dip on the way adds to both sums.
     */
    internal fun sumOfSteps(
        profile: List<Pair<Double, Double>>,
        fromM: Double,
        toM: Double,
        up: Boolean,
        smoothingM: Double = SMOOTHING_M,
    ): Double? {
        if (profile.size < 2) return null
        if (profile.first().first - PROFILE_SLACK_M > fromM) return null
        if (profile.last().first + PROFILE_SLACK_M < toM) return null
        var sum = 0.0
        for (k in 1 until profile.size) {
            val start = profile[k - 1]
            val end = profile[k]
            // A step that only touches an end lies outside, so a point there never counts twice.
            if (end.first <= fromM || start.first >= toM) continue
            val first = if (start.first < fromM) elevationAt(fromM, start, end) else start.second
            val last = if (end.first > toM) elevationAt(toM, start, end) else end.second
            val step = if (up) last - first else first - last
            if (step > 0 && step >= smoothingM) sum += step
        }
        return sum
    }

    /** On the line from [start] to [end]. [m] lies between the two, so they are never one spot. */
    private fun elevationAt(
        m: Double,
        start: Pair<Double, Double>,
        end: Pair<Double, Double>,
    ): Double {
        val part = (m - start.first) / (end.first - start.first)
        return start.second + (end.second - start.second) * part
    }

    private fun secondsFor(way: Way, i: DerivedInputs): Double? =
        speed.read(i)?.takeIf { it > 0 }?.let { (way.poiM - way.riderM) / it }

    /**
     * The rider ([RIDER_DISTANCE_M]) and the next POI as distances along the route, in m.
     * [routeFromM]: from here on the rider is on the route, the rider's own place unless off it.
     */
    private class Way(val riderM: Double, val routeFromM: Double, val poiM: Double)

    private fun way(i: DerivedInputs): Way? {
        val nav = i.nav
        if (nav.kind != NavKind.ROUTE || nav.reversed) return null
        val routeM = nav.routeDistanceM ?: return null
        val onRoute = toDestination.raw(i, DerivedSdkIds.FIELD_ON_ROUTE) ?: return null
        val riderM = RIDER_DISTANCE_M(routeM, toDestination.read(i) ?: return null)
        // The way back never ends before the rider's distance: such a place is of an older way.
        val rejoinM = nav.rejoinM?.takeIf { onRoute <= 0 && it > riderM }
        val routeFromM = rejoinM ?: riderM
        // A POI that the way back leaves out is behind the rider, as one that was passed.
        return nav.poiDistancesM.firstOrNull { it >= routeFromM }?.let {
            Way(riderM, routeFromM, it)
        }
    }

    /** A calculation that reads [from], and answers what [answer] makes of the way to the POI. */
    private fun calc(
        vararg from: StreamInput,
        answer: (DerivedInputs, Way) -> Double?,
    ): DerivedCalc = object : DerivedCalc {
        override val inputs: List<SourceDef.Stream> = from.map { it.stream }

        override fun compute(i: DerivedInputs): Reading {
            if (i.nav.kind == NavKind.IDLE) return Reading.NoData(Why.NO_ROUTE)
            val raw = way(i)?.let { answer(i, it) }?.takeIf { it.isFinite() }
            return if (raw == null) Reading.NoData(Why.NO_POI_AHEAD) else Reading.Live(raw)
        }

        /** The Karoo leaves the distance out for a second or two each time it works out a way. */
        override fun isGap(i: DerivedInputs): Boolean =
            i.nav.kind == NavKind.ROUTE && !i.nav.reversed &&
                i.samples[toDestination.stream.typeId] is StreamSample.Streaming &&
                toDestination.read(i) == null
    }
}
