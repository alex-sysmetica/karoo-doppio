package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.Why
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * The average speed on the climb the rider is on (KE-233): the metres ridden on it over the moving
 * time they took, as the Karoo's own averages are made, so a pause does not count.
 *
 * The Karoo has no such value and tells no time of a climb. So Doppio keeps where the climb began
 * ([ClimbStart]): the ride's distance and its moving time when it saw the rider on the climb first.
 * That is a few metres after the foot. It is later where the ride, or the field, began on the climb:
 * then the average counts from there.
 *
 * Another climb begins where its foot is well past that place ([isAnother]). The Karoo can join two
 * climbs into a longer one while the rider is on it: the foot is before the start then, and the
 * average goes on. The metres of a side trip belong to the climb too, up to a point.
 *
 * It has no number before [LEAST_M]: over the first metres it would jump with every one of them.
 */
object ClimbSpeed : DerivedCalc {
    /** Of the climb's average, in m. Nearer to the start there is no number. */
    const val LEAST_M = 50.0

    /**
     * How far past the start a foot is another climb's, in m, for a rider who is near that foot. No
     * climb is as short as this.
     */
    const val NEXT_FOOT_M = 300.0

    private const val MS_PER_SECOND = 1_000

    private val fromFoot = StreamInput(
        SourceDef.Stream(DerivedSdkIds.TYPE_CLIMB, DerivedSdkIds.FIELD_DISTANCE_FROM_BOTTOM),
        RawUnits.DISTANCE,
    )
    private val ridden = StreamInput.of(ValueIds.DISTANCE)
    private val moving = StreamInput.of(ValueIds.ELAPSED_TIME)
    private val unit = RawUnits.of(rowOf(ValueIds.DOPPIO_CLIMB_AVG_SPEED))

    override val inputs: List<SourceDef.Stream> =
        listOf(fromFoot.stream, ridden.stream, moving.stream)

    override val keepsMemory: Boolean = true

    override fun climb(i: DerivedInputs): ClimbStart? {
        if (i.ride == RidePhase.IDLE) return null
        val now = now(i) ?: return i.climb
        // Of an earlier ride: this one has not come as far, or not taken as long.
        val kept = i.climb?.takeIf {
            it.distanceM <= now.distanceM && it.movingMs <= now.movingMs
        }
        val up = fromFoot.read(i) ?: return kept
        return kept?.takeUnless { isAnother(up, now.distanceM - it.distanceM) }
            ?: now.takeIf { i.ride == RidePhase.RECORDING }
    }

    /**
     * Whether a rider who is [up] metres from a climb's foot, along the climb, and rode [ridden]
     * since the start of the last one, is on another climb. What they rode more than they came up
     * lies before the foot, or it is a side trip, a way back down, or a wheel that counts too much.
     * So the further up they are, the more of it is allowed: a new climb is seen at its foot.
     */
    private fun isAnother(up: Double, ridden: Double): Boolean =
        ridden - up > max(NEXT_FOOT_M, up / 2)

    override fun compute(i: DerivedInputs): Reading {
        val start = climb(i)
        val now = now(i)
        // Past the climb the ride goes on, and its metres are not the climb's.
        if (start == null || now == null || fromFoot.read(i) == null) return NO_NUMBER
        val metres = now.distanceM - start.distanceM
        val seconds = (now.movingMs - start.movingMs).toDouble() / MS_PER_SECOND
        if (metres < LEAST_M || seconds <= 0) return NO_NUMBER
        return Reading.Live(unit.toRaw(metres / seconds))
    }

    /** How far the ride has come, and in how long. */
    private fun now(i: DerivedInputs): ClimbStart? {
        val metres = ridden.read(i) ?: return null
        val seconds = moving.read(i) ?: return null
        return ClimbStart(metres, (seconds * MS_PER_SECOND).roundToLong())
    }

    private val NO_NUMBER = Reading.NoData(Why.OFF_CLIMB)
}
