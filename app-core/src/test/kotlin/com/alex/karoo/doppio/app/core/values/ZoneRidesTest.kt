package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.NameProbe
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneBar
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneSpot
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ride of the example of Heart rate and of Power (KE-206). */
class ZoneRidesTest {
    private val average = ZoneSpot(2, 4)

    private fun field(kind: ZoneKind) = FieldContent.Values(
        name = FieldName("HR", emptyList()),
        icons = emptyList(),
        main = MainText.Text("142", live = true),
        second = Second.Text("136", icon = null, live = true),
        nameProbe = NameProbe("142", null),
        widest = "000",
        bar = ZoneBar(kind, SAMPLE_LIMITS.of(kind).size, ZoneSpot(2, 6), average),
    )

    /** How many zones are behind the rider, the one they are in counted as far as they are. */
    private val RideStep.place: Double get() = n - 1 + through

    /** The numbers as they stand one after the other. */
    private fun numbers(kind: ZoneKind): List<Int> =
        ZoneRides.of(kind).map { it.number }.fold(emptyList()) { all, n ->
            if (all.lastOrNull() == n) all else all + n
        }

    /**
     * It starts at the start of the first zone, goes up to the last one and comes back, and no
     * number skips a zone. Every one has three digits, so the average beside it stays where it is.
     */
    @Test
    fun itGoesUpFromTheFirstZoneAndBack() {
        for (kind in ZoneKind.entries) {
            val ride = ZoneRides.of(kind)
            assertEquals(0.0, ride.first().place, 0.0)
            assertEquals(ride.minOf { it.number }, ride.first().number)
            assertTrue(ride.all { it.number in 100..999 })
            val limits = SAMPLE_LIMITS.of(kind)
            val zones = numbers(kind).map { ZoneRule.spot(it, limits).n }
            assertEquals(limits.indices.map { it + 1 }.toSet(), zones.toSet())
            for ((a, b) in zones.zipWithNext()) assertTrue("$kind $a $b", abs(a - b) <= 1)
        }
    }

    /** The number changes as a sensor's: about once a second, by steps that are not alike. */
    @Test
    fun theNumberChangesAsASensorsDoes() {
        for (kind in ZoneKind.entries) {
            val steps = numbers(kind).zipWithNext { a, b -> b - a }
            assertTrue("$kind $steps", steps.distinct().size > steps.size / 3)
            val least = if (kind == ZoneKind.POWER) 12 else 5
            assertTrue("$kind $steps", steps.all { abs(it) >= least })
        }
        val power = numbers(ZoneKind.POWER)
        val up = power.take(power.indexOf(power.max()) + 1).zipWithNext { a, b -> b - a }
        assertTrue("now and then back a little", up.any { it < 0 })
    }

    /**
     * The bar moves in every frame and never far: an eighth of a zone at most, the step from the
     * end to the start too. It is where its number is in the middle of the number's time.
     */
    @Test
    fun theBarFlows() {
        for (kind in ZoneKind.entries) {
            val ride = ZoneRides.of(kind)
            for ((a, b) in (ride + ride[0]).zipWithNext()) {
                val step = abs(a.place - b.place)
                assertTrue("$kind $a $b", step > 0 && step <= 0.125)
            }
            val limits = SAMPLE_LIMITS.of(kind)
            for (step in ride.filterIndexed { i, _ -> i % ZoneRides.FRAMES == 0 }) {
                assertEquals("$step", ZoneRule.spot(step.number, limits).n, step.n)
                // The first zone fills from the start of the ride, not from 0.
                val through = ZoneRule.through(step.number, limits)
                if (step.n > 1) assertEquals("$step", through, step.through, 1e-9)
            }
        }
    }

    /** The app keeps 400 pictures: two rides and the examples of their page have room there. */
    @Test
    fun aRideHasNoMorePicturesThanTheAppKeeps() {
        for (kind in ZoneKind.entries) assertTrue(2 * ZoneRides.of(kind).size + 40 <= 400)
    }

    /** The number and its bar change with the ride, and nothing else does, the average neither. */
    @Test
    fun onlyTheNumberAndItsZoneChange() {
        for (kind in ZoneKind.entries) for (step in ZoneRides.of(kind)) {
            val at = ZoneRides.at(field(kind), step)
            assertEquals(MainText.Text("${step.number}", live = true), at.main)
            assertEquals(step.n to step.through, at.bar?.now?.n to at.bar?.through)
            assertEquals(average, at.bar?.average)
            assertEquals(field(kind), at.copy(main = field(kind).main, bar = field(kind).bar))
        }
    }

    /**
     * In a last zone, 5 of heart rate or 6 of power, is the zone, and the value it is of: a bar over
     * its average, a value beside its own zone, but not another value. A zone keeps its look.
     */
    @Test
    fun anExampleInALastZoneIsInOne() {
        for ((kind, last) in mapOf(ZoneKind.HR to (182 to 5), ZoneKind.POWER to (380 to 6))) {
            val (number, n) = last
            val bar = ZoneRides.inALastZone(field(kind))
            assertEquals(MainText.Text("$number", live = true), bar.main)
            assertEquals(n, bar.bar?.now?.n)
            assertEquals(ZoneRule.spot(number, SAMPLE_LIMITS.of(kind)), bar.bar?.now)
            assertEquals(average, bar.bar?.average)
            val of = SAMPLE_LIMITS.of(kind).size
            val icon = if (kind == ZoneKind.HR) IconIds.HR_HEART else IconIds.BOLT
            for (tenth in listOf(null, 6)) {
                val zone = Second.Zone(2, of, kind, "ZONE", icon, live = true, tenth = tenth)
                val beside = field(kind).copy(icons = listOf(icon), second = zone, bar = null)
                val at = ZoneRides.inALastZone(beside)
                assertEquals(MainText.Text("$number", live = true), at.main)
                val now = at.second as Second.Zone
                assertEquals(n to (tenth == null), now.n to (now.tenth == null))
                val speed = beside.copy(icons = listOf(IconIds.SPEED))
                assertEquals(speed.main, ZoneRides.inALastZone(speed).main)
                assertEquals(at.second, ZoneRides.inALastZone(speed).second)
            }
        }
        val pair = field(ZoneKind.HR).copy(bar = null)
        assertEquals("without a zone it is as it was", pair, ZoneRides.inALastZone(pair))
    }
}
