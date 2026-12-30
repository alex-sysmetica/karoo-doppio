package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.field.BarShot
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneSpot
import com.alex.karoo.doppio.app.core.model.gen.IconIds

/**
 * One frame of the example of Heart rate and of Power on its ride ([ZoneRides]): the [number], and
 * how far the bar is [through] the zone [n], 0 to 1.
 */
data class RideStep(val number: Int, val n: Int, val through: Double)

/**
 * The example of Heart rate and of Power on a ride through every zone of a sample (KE-206), from
 * an empty first zone up to the last and back.
 *
 * The number changes as a sensor's does, about once a second and by uneven steps, now and then back
 * a little. The bar glides from one number to the next without a stop, and is at the place of
 * a number in the middle of the time that number stands.
 */
object ZoneRides {
    /**
     * The numbers of a ride in turn, and from the first again. All of them have three digits: one
     * digit more would push the average beside it aside. None skips a zone. So few that the frames
     * of a ride all fit in the app's cache of pictures.
     */
    private val NUMBERS = mapOf(
        ZoneKind.HR to listOf(
            103, 109, 117, 122, 129, 136, 144, 151, 157, 163, 169, 176, 183, 191,
            186, 177, 168, 156, 147, 134, 121, 111,
        ),
        ZoneKind.POWER to listOf(
            104, 138, 126, 163, 192, 221, 239, 262, 281, 308, 346, 391, 437, 512,
            424, 368, 309, 270, 232, 187, 157, 121,
        ),
    )

    /** How many frames a number stands. */
    const val FRAMES: Int = 8

    private val RIDES = NUMBERS.mapValues { (kind, numbers) -> framesOf(kind, numbers) }

    /** The frames of the ride through the zones [kind]. */
    fun of(kind: ZoneKind): List<RideStep> = RIDES.getValue(kind)

    /** [field], an example of such a field, as it is at [step] of its ride. */
    fun at(field: FieldContent.Values, step: RideStep): FieldContent.Values {
        val bar = requireNotNull(field.bar) { "ZoneRides: a field without a zone bar" }
        return field.copy(
            main = MainText.Text(step.number.toString(), live = true),
            bar = bar.copy(now = spotOf(step), through = step.through),
        )
    }

    /** [bar], a zone bar alone, as it is at [step] of its ride (KE-214). */
    fun at(bar: BarShot, step: RideStep): BarShot =
        bar.copy(now = spotOf(step), through = step.through)

    private fun spotOf(step: RideStep) =
        ZoneSpot(step.n, (step.through * 10).toInt().coerceAtMost(9))

    /**
     * [field], an example with a zone as its second value or with a bar of its zones, as it is in
     * one of the last zones: 5 of heart rate, 6 of power. The value whose zone it is has a number
     * of that zone, any other stays. One without a zone is as it was.
     */
    fun inALastZone(field: FieldContent.Values): FieldContent.Values {
        val zone = field.second as? Second.Zone
        val kind = field.bar?.kind ?: zone?.kind ?: return field
        val number = LAST.getValue(kind)
        val spot = ZoneRule.spot(number, SAMPLE_LIMITS.of(kind))
        val itsOwn = field.bar != null || field.icons == listOf(ICONS.getValue(kind))
        val tenth = spot.tenth.coerceAtMost(9)
        return field.copy(
            main = if (itsOwn) MainText.Text("$number", live = true) else field.main,
            second = zone?.copy(n = spot.n, tenth = zone.tenth?.let { tenth }) ?: field.second,
            bar = field.bar?.copy(now = spot),
        )
    }

    /** The numbers of [inALastZone], and the icons of the values they are of. */
    private val LAST = mapOf(ZoneKind.HR to 182, ZoneKind.POWER to 380)
    private val ICONS = mapOf(ZoneKind.HR to IconIds.HR_HEART, ZoneKind.POWER to IconIds.BOLT)

    private fun framesOf(kind: ZoneKind, numbers: List<Int>): List<RideStep> {
        val sample = SAMPLE_LIMITS.of(kind)
        // The first zone fills from the start of the ride and not from 0: it is empty there.
        val zones = listOf(numbers.min()..sample.first().last) + sample.drop(1)
        val places = numbers.map { ZoneRule.spot(it, zones).n - 1 + ZoneRule.through(it, zones) }
        return numbers.indices.flatMap { i ->
            val next = (i + 1) % numbers.size
            (0 until FRAMES).map { frame ->
                val place = places[i] + (places[next] - places[i]) * frame / FRAMES
                val zone = place.toInt().coerceAtMost(zones.lastIndex)
                RideStep(numbers[if (frame < FRAMES / 2) i else next], zone + 1, place - zone)
            }
        }
    }
}
