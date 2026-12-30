package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why
import kotlin.math.abs
import kotlin.math.min

/**
 * The way to the next point of interest (POI) on a loaded route: how far, how long, when, and how
 * much up and down before it. The answers are unrounded, in the raw units of [RawUnits].
 *
 * - The next POI is the first one that is not behind the rider. At the POI itself the way is 0, and
 *   it stays 0 until the rider is [PASSED_M] past it: a stop is rarely on the metre, and the
 *   rider's place on the route is not either. The next POI does not wait for that when it is
 *   as near itself. A POI that was left stays left until the rider is back within [BACK_M] of
 *   it: the place shakes while they stand, and the answer would change to and fro. A route can
 *   pass one POI more than once: each pass counts.
 * - A place the rider chose while a route was loaded, such as one shared from the phone, is a point
 *   on the way ([NavSnapshot.onTheWay]). The Karoo leaves the route and leads there, so until the
 *   rider is there it is the next POI.
 * - Without a route or a destination every answer is `NoData(NO_ROUTE)`. Whatever else is missing
 *   is `NoData(NO_POI_AHEAD)`: a destination without a route, a reversed route, no POI ahead, no
 *   speed above 0, a profile that does not reach that far, an input without its number.
 * - Off the route the way to the POI is the way back and the route from there on. The Karoo does
 *   not say how much up and down the way back has, so the ascent and the descent count from the
 *   place where it meets the route, as the Karoo's own climb left does.
 * - There is no hold here: only the samples of now count. [DerivedCalc.isGap] says when the number
 *   is missing because the Karoo works out a way, [DerivedCalc.isLate] when only its profile is,
 *   and [DerivedCalc.goOn] takes the metres the rider rides meanwhile off the last way.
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

    /**
     * How much further than the length of the way back its end may lie. The length is measured on
     * the line the Karoo draws, and the distance is the Karoo's own number.
     */
    private const val WAY_BACK_SLACK_M = 50.0

    /** How far past a POI it still is the next one. */
    internal const val PASSED_M = 50.0

    /** How near to a POI that was left the rider is there again. */
    internal const val BACK_M = 25.0

    /**
     * How much the profile must turn before a rise or a drop counts. A route's profile is made of
     * map heights, whose small steps up and down no rider feels: summed up they made 84 m of a
     * route the Karoo itself gave 49 m. In a ride's recorded heights the sums stop falling at
     * 1.5 to 2 m. A long climb counts whole however gentle it is.
     */
    internal const val TURN_M = 2.0

    /**
     * How far the rider and the POI may lie outside the profile. The profile comes in tenths of a
     * metre, so its last point can be a little short of a POI at the route's end.
     */
    internal const val PROFILE_SLACK_M = 0.1

    private val toDestination = StreamInput.of(ValueIds.DISTANCE_TO_DESTINATION)
    private val speed = StreamInput.of(SPEED_MODEL)
    private val clock = StreamInput.of(ValueIds.CLOCK_TIME)

    val TO_POI: DerivedCalc = calc(toDestination) { _, way ->
        RawUnits.DISTANCE.toRaw(way.aheadM)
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

    val ASCENT_TO_POI: DerivedCalc = calc(toDestination, readsProfile = true) { i, way ->
        climbOn(i.nav.routeElevation, way.routeFromM, way.poiM, up = true)
            ?.let(RawUnits.ELEVATION::toRaw)
    }

    val DESCENT_TO_POI: DerivedCalc = calc(toDestination, readsProfile = true) { i, way ->
        climbOn(i.nav.routeElevation, way.routeFromM, way.poiM, up = false)
            ?.let(RawUnits.ELEVATION::toRaw)
    }

    /**
     * Where the rider is on the route, in m along it: off the route, where the way back meets it.
     * No value of the catalogue: `NextStop` turns the auto-switch values by it. It has no number
     * while the place is not known: in a gap, and off the route while nobody knows where the way
     * back leads. At the end of the route the Karoo has no distance any more.
     */
    val PLACE: DerivedCalc = object : DerivedCalc {
        override val inputs: List<SourceDef.Stream> = listOf(toDestination.stream)
        override val wayLeft: SourceDef.Stream = toDestination.stream

        override fun compute(i: DerivedInputs): Reading =
            placeM(i)?.let { Reading.Live(it) } ?: Reading.NoData(Why.NOT_YET)

        private fun placeM(i: DerivedInputs): Double? {
            if (i.nav.kind != NavKind.ROUTE) return null
            if (isOver(i)) return i.nav.routeDistanceM
            return placeOnRoute(i)?.knownM
        }

        override fun isOver(i: DerivedInputs): Boolean = isAtTheEnd(i)

        override fun leftPoiM(i: DerivedInputs): Double? = leftPoi(i)
    }

    /**
     * The sum of the rises ([up]) or of the drops of [profile] from [fromM] to [toM], both
     * distances along the route, with the elevation at each end on the line between its two
     * points. `null` when the profile does not cover both ends.
     *
     * It is no difference of two elevations: a dip on the way adds to both sums. A rise ends where
     * the profile falls [turnM] below its top, and a drop where it rises as much above its foot.
     */
    internal fun climbOn(
        profile: List<Pair<Double, Double>>,
        fromM: Double,
        toM: Double,
        up: Boolean,
        turnM: Double = TURN_M,
    ): Double? {
        if (profile.size < 2) return null
        if (profile.first().first - PROFILE_SLACK_M > fromM) return null
        if (profile.last().first + PROFILE_SLACK_M < toM) return null
        val climb = Climb(turnM)
        for (k in 1 until profile.size) {
            val start = profile[k - 1]
            val end = profile[k]
            // A step that only touches an end lies outside, so a point there never counts twice.
            if (end.first <= fromM || start.first >= toM) continue
            climb.take(if (start.first < fromM) elevationAt(fromM, start, end) else start.second)
            climb.take(if (end.first > toM) elevationAt(toM, start, end) else end.second)
        }
        return if (up) climb.up else climb.down
    }

    /** The rises and the drops of the elevations it takes, one after the other. */
    private class Climb(private val turnM: Double) {
        /** The foot and the top of the rise or the drop it is on. */
        private var low = Double.NaN
        private var high = Double.NaN

        /** Whether it is on a rise. `null` until it went [turnM] one way. */
        private var rises: Boolean? = null
        private var upM = 0.0
        private var downM = 0.0

        val up: Double get() = if (rises == true) upM + (high - low) else upM
        val down: Double get() = if (rises == false) downM + (high - low) else downM

        fun take(elevation: Double) {
            if (low.isNaN()) {
                low = elevation
                high = elevation
            }
            when (rises) {
                null -> {
                    low = minOf(low, elevation)
                    high = maxOf(high, elevation)
                    if (high - low >= turnM) rises = elevation == high
                }
                true -> if (high - elevation >= turnM && elevation < high) {
                    upM += high - low
                    low = elevation
                    rises = false
                } else {
                    high = maxOf(high, elevation)
                }
                false -> if (elevation - low >= turnM && elevation > low) {
                    downM += high - low
                    high = elevation
                    rises = true
                } else {
                    low = minOf(low, elevation)
                }
            }
        }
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

    /** `null` under [ClimbCalcs.MIN_SPEED]. */
    private fun secondsFor(way: Way, i: DerivedInputs): Double? =
        speed.read(i)?.takeIf { it >= ClimbCalcs.MIN_SPEED }?.let { way.aheadM / it }

    /**
     * The next POI is [aheadM] ahead. [routeFromM] and [poiM] are where the route counts from and
     * to, in m along the profile: the rider's own place, or off the route the place where the way
     * back ends, and the POI, or the same place again when the rider is just past the POI.
     */
    private class Way(val aheadM: Double, val routeFromM: Double, val poiM: Double) {
        /** What is left of it [m] further on: the way back first, then the route up to the POI. */
        fun after(m: Double): Way {
            val leftM = (aheadM - m).coerceAtLeast(0.0)
            return Way(leftM, poiM - min(leftM, poiM - routeFromM), poiM)
        }
    }

    private fun way(i: DerivedInputs): Way? = when (i.nav.kind) {
        NavKind.IDLE -> null
        NavKind.ROUTE -> wayOnRoute(i)
        NavKind.DESTINATION -> if (i.nav.onTheWay) wayToPoint(i) else null
    }

    private fun wayOnRoute(i: DerivedInputs): Way? {
        val nav = i.nav
        if (nav.reversed) return null
        val place = placeOnRoute(i) ?: return null
        val routeFromM = place.rejoinM ?: place.riderM
        // A POI that the way back leaves out is behind the rider, as one that was passed.
        val poiM = nextPoi(nav.poiDistancesM, routeFromM, i.leftPoiM)?.coerceAtLeast(routeFromM)
            ?: return null
        return Way(poiM - place.riderM, routeFromM, poiM)
    }

    /**
     * The rider's distance along the route, as [RIDER_DISTANCE_M] counts it. [rejoinM]: off the
     * route, where the way back meets it, `null` when that is not known. [knownM]: where the way
     * goes on along the route. It is `null` off the route while there is no word of the way back
     * yet: its length is in the distance already, and nobody can tell how much that is.
     */
    private class Place(val riderM: Double, val rejoinM: Double?, val knownM: Double?)

    private fun placeOnRoute(i: DerivedInputs): Place? {
        val routeM = i.nav.routeDistanceM ?: return null
        val onRoute = toDestination.raw(i, DerivedSdkIds.FIELD_ON_ROUTE) ?: return null
        val riderM = RIDER_DISTANCE_M(routeM, leftM(i) ?: return null)
        if (onRoute > 0) return Place(riderM, rejoinM = null, knownM = riderM)
        val rejoinM = rejoinM(i, routeM, riderM)
        return Place(riderM, rejoinM, rejoinM ?: riderM.takeIf { i.nav.wayBack != null })
    }

    /**
     * Where the way back meets the route. A route can pass that place more than once. Then it is
     * the pass that fits the lengths: the rider's distance when the way was worked out, and the way
     * back from there. When nobody saw that distance, no more than the whole way back is left, so
     * a pass further on is out. The Karoo sends a distance for the place too, but it is not settled
     * whether that counts from the route's start or from the start of the way back.
     *
     * The way back never ends before the rider's distance. When the pass that fits does, the rider
     * is at the end of the way back, or the way is an older one. No other pass takes its place.
     */
    private fun rejoinM(i: DerivedInputs, routeM: Double, riderM: Double): Double? {
        val back = i.nav.wayBack ?: return null
        val firstLeftM = i.firstLeft?.let(RawUnits.DISTANCE::toBase)
        val fittingM = (firstLeftM?.let { RIDER_DISTANCE_M(routeM, it) } ?: riderM) + back.lengthM
        val furthestM = if (firstLeftM == null) fittingM + WAY_BACK_SLACK_M else Double.MAX_VALUE
        return back.endsM.filter { it <= furthestM }.minByOrNull { abs(it - fittingM) }
            ?.takeIf { it > riderM }
    }

    /**
     * The first of [pois] ahead of [fromM], or the last one behind it that is not left yet:
     * [leftM] is.
     */
    private fun nextPoi(pois: List<Double>, fromM: Double, leftM: Double?): Double? {
        val next = pois.firstOrNull { it >= fromM }
        val reached = pois.lastOrNull { it < fromM }
            ?.takeIf { fromM - it <= PASSED_M && it != leftM }
        return if (reached == null || next != null && next - reached <= PASSED_M) next else reached
    }

    /**
     * The last POI behind the rider once they are [PASSED_M] past it, and until they are back
     * within [BACK_M]. As it was while nobody knows where they are.
     */
    private fun leftPoi(i: DerivedInputs): Double? {
        if (i.nav.kind != NavKind.ROUTE || i.nav.reversed) return i.leftPoiM
        val fromM = placeOnRoute(i)?.knownM ?: return i.leftPoiM
        val behindM = i.nav.poiDistancesM.lastOrNull { it < fromM } ?: return null
        val limitM = if (behindM == i.leftPoiM) BACK_M else PASSED_M
        return behindM.takeIf { fromM - it > limitM }
    }

    /** The point on the way is the end of the way the Karoo leads now, and of its profile. */
    private fun wayToPoint(i: DerivedInputs): Way? {
        val leftM = leftM(i) ?: return null
        val endM = i.nav.routeElevation.lastOrNull()?.first ?: leftM
        return Way(leftM, (endM - leftM).coerceAtLeast(0.0), endM)
    }

    /**
     * The distance to the end of what the rider navigates now. For a moment after a start the
     * Karoo still sends the one of the navigation before it, and says which kind that was.
     */
    private fun leftM(i: DerivedInputs): Double? {
        val of = when (toDestination.raw(i, DerivedSdkIds.FIELD_NAVIGATION_STATE)) {
            STATE_ROUTE -> NavKind.ROUTE
            STATE_DESTINATION -> NavKind.DESTINATION
            else -> i.nav.kind
        }
        return if (of == i.nav.kind) toDestination.read(i) else null
    }

    /** What [DerivedSdkIds.FIELD_NAVIGATION_STATE] holds, as a Karoo sends it. */
    private const val STATE_ROUTE = 0.0
    private const val STATE_DESTINATION = 1.0

    /** The rider is there: the Karoo has no distance any more, and still navigates. */
    private fun isAtTheEnd(i: DerivedInputs): Boolean = i.nav.kind != NavKind.IDLE &&
        i.samples[toDestination.stream.typeId] == StreamSample.NotAvailable

    /**
     * A calculation that reads [from], and answers what [answer] makes of the way to the POI.
     * [readsProfile]: it needs the profile of the way too.
     */
    private fun calc(
        vararg from: StreamInput,
        readsProfile: Boolean = false,
        answer: (DerivedInputs, Way) -> Double?,
    ): DerivedCalc = object : DerivedCalc {
        override val inputs: List<SourceDef.Stream> = from.map { it.stream }
        override val wayLeft: SourceDef.Stream = toDestination.stream

        override fun compute(i: DerivedInputs): Reading {
            if (i.nav.kind == NavKind.IDLE) return Reading.NoData(Why.NO_ROUTE)
            val raw = way(i)?.let { answer(i, it) }?.takeIf { it.isFinite() }
            return if (raw == null) Reading.NoData(Why.NO_POI_AHEAD) else Reading.Live(raw)
        }

        /**
         * The Karoo leaves the distance out each time it works out a way: for a second or two
         * mostly, and for up to 66 s on a drive. At a start it sends the one of the navigation
         * before for a moment.
         *
         * In breadcrumb navigation no way back is ever worked out, so off the route the distance
         * stays away until the rider is back: that is no gap.
         */
        override fun isGap(i: DerivedInputs): Boolean {
            val leads = when (i.nav.kind) {
                NavKind.IDLE -> false
                NavKind.ROUTE -> !i.nav.reversed && !i.nav.breadcrumb
                NavKind.DESTINATION -> i.nav.onTheWay
            }
            return leads && i.samples[toDestination.stream.typeId] is StreamSample.Streaming &&
                leftM(i) == null
        }

        /**
         * The profile of a way to a place goes a moment before the distance does, and comes 3 to
         * 5 s after it. A way can have none at all.
         */
        override fun isLate(i: DerivedInputs): Boolean =
            readsProfile && i.nav.onTheWay && i.nav.routeElevation.isEmpty() && leftM(i) != null

        /**
         * The last way less what the rider rode of it. A state of the navigation that came in the
         * gap is of the next way, so it does not count yet. At the POI the way stays 0: which POI
         * is the next one is told by the distance only.
         */
        override fun goOn(last: DerivedInputs, i: DerivedInputs, riddenM: Double): Reading? =
            way(last)?.let { answer(i.copy(nav = last.nav), it.after(riddenM)) }
                ?.takeIf { it.isFinite() }
                ?.let { Reading.Live(it) }

        override fun isOver(i: DerivedInputs): Boolean = isAtTheEnd(i)

        override fun leftPoiM(i: DerivedInputs): Double? = leftPoi(i)
    }
}
