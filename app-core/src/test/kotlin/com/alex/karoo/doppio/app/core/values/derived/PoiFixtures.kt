package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.NavSnapshot.WayBack
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.Why
import org.junit.Assert.assertEquals

// What the tests of PoiCalcs share: a rider 20 km into a route of 80 km at 7 m/s, at five in the
// afternoon, with a POI 12.6 km ahead. Each test changes one thing.

internal const val POI_KM = 1_000.0
internal const val POI_SECOND = 1_000.0
internal const val POI_HOUR = 3_600 * POI_SECOND

internal val poiCalcs: Map<String, DerivedCalc> = mapOf(
    "TO POI" to PoiCalcs.TO_POI,
    "TIME TO POI" to PoiCalcs.TIME_TO_POI,
    "ETA AT POI" to PoiCalcs.ETA_AT_POI,
    "ASCENT TO POI" to PoiCalcs.ASCENT_TO_POI,
    "DESCENT TO POI" to PoiCalcs.DESCENT_TO_POI,
)

internal fun poiRow(id: ValueId): ValueDef = ValueTableGen.rows.single { it.id == id }

internal fun poiStream(id: ValueId): SourceDef.Stream = poiRow(id).source as SourceDef.Stream

internal fun poiNav(
    kind: NavKind = NavKind.ROUTE,
    routeM: Double? = 80 * POI_KM,
    reversed: Boolean = false,
    pois: List<Double> = listOf(15 * POI_KM, 32.6 * POI_KM),
    profile: List<Pair<Double, Double>> = listOf(
        0.0 to 100.0,
        40 * POI_KM to 300.0,
        80 * POI_KM to 0.0,
    ),
    wayBack: WayBack? = null,
    onTheWay: Boolean = false,
) = NavSnapshot(kind, routeM, reversed, pois, profile, wayBack, onTheWay)

/** The point of the distance to the destination: the first key is not the distance. */
internal fun poiDestination(
    leftM: Double? = 60 * POI_KM,
    onRoute: Double? = 1.0,
    state: Double? = null,
): StreamSample = StreamSample.Streaming(
    buildMap {
        put("another key", 3.0)
        onRoute?.let { put(DerivedSdkIds.FIELD_ON_ROUTE, it) }
        state?.let { put(DerivedSdkIds.FIELD_NAVIGATION_STATE, it) }
        leftM?.let { put(poiStream(ValueIds.DISTANCE_TO_DESTINATION).fieldId, it) }
    },
)

/** The point of a stream with one number, or one without its key. */
internal fun poiPoint(id: ValueId, value: Double?): StreamSample = StreamSample.Streaming(
    buildMap {
        put("another key", 3.0)
        value?.let { put(poiStream(id).fieldId, it) }
    },
)

/** A `null` sample has not arrived yet. */
internal fun poiInputs(
    nav: NavSnapshot = poiNav(),
    destination: StreamSample? = poiDestination(),
    speed: StreamSample? = poiPoint(ValueIds.AVERAGE_SPEED, 7.0),
    clock: StreamSample? = poiPoint(ValueIds.CLOCK_TIME, 17 * POI_HOUR),
    firstLeftM: Double? = null,
): DerivedInputs {
    val samples = mapOf(
        ValueIds.DISTANCE_TO_DESTINATION to destination,
        ValueIds.AVERAGE_SPEED to speed,
        ValueIds.CLOCK_TIME to clock,
    )
    return DerivedInputs(
        samples = buildMap {
            for ((id, sample) in samples) sample?.let { put(poiStream(id).typeId, it) }
        },
        nav = nav,
        ride = RidePhase.RECORDING,
        memory = null,
        nowMs = 0,
        sinceBoot = null,
        firstLeft = firstLeftM,
    )
}

internal val poiNone = Reading.NoData(Why.NO_POI_AHEAD)

/** [calc] answers [expected], to within a millionth: only floating-point noise is let through. */
internal fun assertPoiLive(
    expected: Double,
    calc: DerivedCalc,
    i: DerivedInputs,
    what: String = "",
) {
    val reading = calc.compute(i)
    val live = reading as? Reading.Live ?: throw AssertionError("$what: $reading")
    assertEquals(what, expected, live.value, 1e-6)
    assertEquals(what, null, live.extra)
}
