package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.model.DerivedId
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample

/**
 * One value Doppio works out. [inputs] are the streams it needs; the caller opens and collects
 * them and calls [compute]. A calculation never subscribes itself. [compute], [isGap], [isLate],
 * [goOn], [isOver], [memory], [climb], [air] and [leftPoiM] are pure.
 */
interface DerivedCalc {
    val inputs: List<SourceDef.Stream>

    /** Streams it reads too, and answers without: what they say does not hold up its number. */
    val alsoReads: List<SourceDef.Stream> get() = emptyList()

    /**
     * True on the calculations that keep something of the ride: [memory], [climb] or [air]. Their
     * inputs stay open on every page.
     */
    val keepsMemory: Boolean get() = false

    /**
     * The same value for a field that trims its peaks (`FieldConfig.trimPeaks`): with the memory of
     * this one. `null` on a value that has nothing to trim.
     */
    val trimmed: DerivedCalc? get() = null

    fun compute(i: DerivedInputs): Reading

    /**
     * True when an input streams without its number, and the number is known to come back. The
     * caller then asks [goOn]. Without an answer it keeps the last one for as long as it keeps a
     * stream's own.
     */
    fun isGap(i: DerivedInputs): Boolean = false

    /**
     * True when all numbers are there, and another part of the inputs is on its way, or never
     * comes. The caller takes that for a gap too, but only for some seconds.
     */
    fun isLate(i: DerivedInputs): Boolean = false

    /**
     * The answer in a gap, when the rider rode [riddenM] metres since [last]: the inputs of the
     * last answer. [i] is what the inputs say now. `null` when it can say nothing.
     */
    fun goOn(last: DerivedInputs, i: DerivedInputs, riddenM: Double): Reading? = null

    /**
     * True when an input that stopped is no gap but the end: the last answer is over with it, and
     * the caller asks [compute] instead of keeping it.
     */
    fun isOver(i: DerivedInputs): Boolean = false

    /**
     * The input whose number belongs to what the rider navigates now, as the distance to its end
     * does. The caller hands out none of its numbers that are of the navigation before.
     */
    val wayLeft: SourceDef.Stream? get() = null

    /** The ride memory the calculation wants stored. */
    fun memory(i: DerivedInputs): RideMemory? = i.memory

    /** Where the climb began, as the calculation wants it stored (KE-233). */
    fun climb(i: DerivedInputs): ClimbStart? = i.climb

    /** The air temperatures of the ride, as the calculation wants them stored (KE-240). */
    fun air(i: DerivedInputs): AirMemory? = i.air

    /**
     * The POI the rider has left by now, for [DerivedInputs.leftPoiM]. Every calculation with a
     * [wayLeft] answers alike: the caller hands the last answer to the next one that is opened.
     */
    fun leftPoiM(i: DerivedInputs): Double? = i.leftPoiM
}

/**
 * The SDK ids of the inputs that no catalogue row carries, each copied from the vendored
 * `DataType.kt` with its line: `DataType.Field.ON_ROUTE`, `DataType.Field.NAVIGATION_STATE`,
 * `DataType.Type.CLIMB`, `DataType.Field.ELEVATION_FROM_BOTTOM` and
 * `DataType.Field.DISTANCE_FROM_BOTTOM`.
 */
object DerivedSdkIds {
    const val FIELD_ON_ROUTE = "FIELD_ON_ROUTE_ID" // DataType.kt:1331
    const val FIELD_NAVIGATION_STATE = "FIELD_NAVIGATION_STATE_ID" // DataType.kt:1341
    const val TYPE_CLIMB = "TYPE_CLIMB_ID" // DataType.kt:772
    const val FIELD_ELEVATION_FROM_BOTTOM = "FIELD_ELEVATION_FROM_BOTTOM_ID" // DataType.kt:1367
    const val FIELD_DISTANCE_FROM_BOTTOM = "FIELD_DISTANCE_FROM_BOTTOM_ID" // DataType.kt:1365
}

/**
 * Everything a calculation may read. [samples] is keyed by `SourceDef.Stream.typeId`: inputs of
 * one type share one entry. [nowMs] is wall-clock time, the clock of [RideMemory.wallMs].
 * [sinceBoot] is `null` when the device does not say which start it is in. [firstLeft] is the
 * number of [DerivedCalc.wayLeft] that the Karoo gave when it had worked out the way back the rider
 * is on, `null` when nobody saw it. [leftPoiM] is what [DerivedCalc.leftPoiM] said last: the POI
 * the rider has left, in m along the route. [climb]: where the climb the rider is on, or was on
 * last, began. [air]: what is known of the ride's air temperatures.
 */
data class DerivedInputs(
    val samples: Map<String, StreamSample>,
    val nav: NavSnapshot,
    val ride: RidePhase,
    val memory: RideMemory?,
    val nowMs: Long,
    val sinceBoot: BootTime?,
    val firstLeft: Double? = null,
    val leftPoiM: Double? = null,
    val climb: ClimbStart? = null,
    val air: AirMemory? = null,
)

/**
 * Where Doppio saw the rider on a climb first: the distance of the ride, in m, and its moving time,
 * in ms. An average over the climb counts from here (KE-233).
 */
data class ClimbStart(val distanceM: Double, val movingMs: Long)

/**
 * A moment on a clock nobody can set: [upMs] since the device started, sleep included. [boot]
 * tells that start from every other one, and two moments of one start can be compared.
 */
data class BootTime(val boot: Long, val upMs: Long)

/** The ids of Doppio's own calculations. */
object DerivedIds {
    val DRAIN = DerivedId("drain")
    val BATTERY_LEFT = DerivedId("battery_left")
    val TO_POI = DerivedId("to_poi")
    val TIME_TO_POI = DerivedId("time_to_poi")
    val ETA_AT_POI = DerivedId("eta_at_poi")
    val GRADE_TO_TOP = DerivedId("grade_to_top")
    val CLIMB_HEIGHT = DerivedId("climb_height")
    val TIME_TO_TOP = DerivedId("time_to_top")
    val ETA_AT_TOP = DerivedId("eta_at_top")
    val CLIMB_AVG_SPEED = DerivedId("climb_avg_speed")
    val ASCENT_TO_POI = DerivedId("ascent_to_poi")
    val DESCENT_TO_POI = DerivedId("descent_to_poi")
    val MIN_TEMPERATURE = DerivedId("min_temperature")
    val MAX_TEMPERATURE = DerivedId("max_temperature")
    val AVG_TEMPERATURE = DerivedId("avg_temperature")
}

/** Maps the id of a `SourceDef.Derived` to its calculation. */
object DerivedTable {
    /** Throws [IllegalArgumentException] for an id that is not one of [DerivedIds]. */
    fun of(id: DerivedId): DerivedCalc = when (id) {
        DerivedIds.DRAIN -> BatteryCalcs.DRAIN
        DerivedIds.BATTERY_LEFT -> BatteryCalcs.BATTERY_LEFT
        DerivedIds.TO_POI -> PoiCalcs.TO_POI
        DerivedIds.TIME_TO_POI -> PoiCalcs.TIME_TO_POI
        DerivedIds.ETA_AT_POI -> PoiCalcs.ETA_AT_POI
        DerivedIds.GRADE_TO_TOP -> ClimbCalcs.GRADE_TO_TOP
        DerivedIds.CLIMB_HEIGHT -> ClimbCalcs.CLIMB_HEIGHT
        DerivedIds.TIME_TO_TOP -> ClimbCalcs.TIME_TO_TOP
        DerivedIds.ETA_AT_TOP -> ClimbCalcs.ETA_AT_TOP
        DerivedIds.CLIMB_AVG_SPEED -> ClimbSpeed
        DerivedIds.ASCENT_TO_POI -> PoiCalcs.ASCENT_TO_POI
        DerivedIds.DESCENT_TO_POI -> PoiCalcs.DESCENT_TO_POI
        DerivedIds.MIN_TEMPERATURE -> AirCalcs.LOWEST
        DerivedIds.MAX_TEMPERATURE -> AirCalcs.HIGHEST
        DerivedIds.AVG_TEMPERATURE -> AirCalcs.AVERAGE
        else -> throw IllegalArgumentException("DerivedTable: unknown id ${id.value}")
    }
}

/**
 * What the battery values remember of the ride, so a restart keeps the value. [batteryPct] and
 * [rideTimeMs] are where the loss is counted from. [boot] and [upMs] are the [BootTime] that was
 * taken at, `null` when it was not known. [firstPct] and [firstRideMs] are the level the battery
 * changed to first and the ride's time then, [stepPct] and [stepRideMs] those of its last change:
 * `null` before it changed, and the first two also when nobody saw the first change.
 */
data class RideMemory(
    val batteryPct: Double,
    val rideTimeMs: Long,
    val wallMs: Long,
    val boot: Long? = null,
    val upMs: Long? = null,
    val firstPct: Double? = null,
    val firstRideMs: Long? = null,
    val stepPct: Double? = null,
    val stepRideMs: Long? = null,
)
