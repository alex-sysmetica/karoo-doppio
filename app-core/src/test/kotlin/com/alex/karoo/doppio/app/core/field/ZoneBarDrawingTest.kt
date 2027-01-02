package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.BarBox
import com.alex.karoo.doppio.app.core.field.layout.BarDrawing
import com.alex.karoo.doppio.app.core.field.layout.BarGeometry
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.values.RideStep
import com.alex.karoo.doppio.app.core.values.ZoneRides
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a zone bar draws in its box (KE-206). Where the box is, is in [ZoneBarPlaceTest]. */
class ZoneBarDrawingTest {
    private val le = FieldFixtures.layoutEnv(FakeMetrics)
    private val style = baselineStyle.copy(zoneBar = true)

    /** Five parts of 20 px, 3 px apart, and seven of 10 px, 2 px apart. */
    private val five = BarBox(9.0, 40.0, 121.0, 64.0)
    private val seven = BarBox(9.0, 40.0, 91.0, 64.0)

    private fun draw(
        now: ZoneSpot?,
        average: ZoneSpot? = null,
        box: BarBox = five,
        of: Int = 5,
        style: FieldStyle = this.style,
    ): List<DrawOp> =
        BarDrawing.ops(box, ZoneBar(ZoneKind.HR, of, now, average), style, le)

    private fun boxes(ops: List<DrawOp>) = ops.filterIsInstance<DrawOp.Box>()

    private fun fill(n: Int, of: Int = 5) = ColourRole.ZoneFill(n, of, ZoneKind.HR)

    /**
     * Filled up to the rider's zone, all in its colour, empty over it, and the rider's own on top
     * of its rest, with no line round it.
     */
    @Test
    fun theZonesBehindAreFilledAndThoseAboveAreEmpty() {
        val ops = draw(ZoneSpot(3, 4))
        val parts = boxes(ops).take(5)
        val rest = ColourRole.ZoneRest(3, 5, ZoneKind.HR)
        val off = ColourRole.ZoneOff
        assertEquals(listOf(fill(3), fill(3), rest, off, off), parts.map { it.role })
        assertEquals(listOf(9.0, 32.0, 55.0, 78.0, 101.0), parts.map { it.l })
        assertEquals(listOf(29.0, 52.0, 75.0, 98.0, 121.0), parts.map { it.r })
        assertTrue(parts.all { it.t == 40.0 && it.b == 64.0 && it.radius == 3.0 })
        val own = boxes(ops).drop(5)
        assertEquals(parts[2].copy(role = fill(3), upTo = 63.0), own[0])
        assertEquals(1, own.size)
        val number = ops.last() as DrawOp.Line
        assertEquals("3" to ColourRole.ZoneInk(3, 5, ZoneKind.HR), number.text to number.role)
        assertEquals(Face.CHIP to 0.0, number.face to number.outline)
    }

    /** Bar colour, Each zone: the zones behind keep their own colours, and nothing else changes. */
    @Test
    fun eachZoneCanKeepItsOwnColour() {
        val own = style.copy(barOneColour = false)
        val ops = draw(ZoneSpot(3, 4), ZoneSpot(2, 5), style = own)
        assertEquals(listOf(fill(1), fill(2)), boxes(ops).take(2).map { it.role })
        assertEquals(draw(ZoneSpot(3, 4), ZoneSpot(2, 5)).drop(2), ops.drop(2))
        // On its way too: only the number is shared where two zones meet.
        val bar = ZoneBar(ZoneKind.HR, 5, ZoneSpot(3, 0), null, through = 0.02)
        val roles = BarDrawing.ops(five, bar, own, le).map { ZoneBars.role(it) }
        assertEquals(listOf(fill(1), fill(2)), roles.take(2))
        val faded = roles.filterIsInstance<ColourRole.Faded>().map { it.role }
        assertTrue("$faded", faded.none { it is ColourRole.ZoneFill })
        assertEquals(2, faded.count { it is ColourRole.ZoneInk })
    }

    /** Without a number now every part is there and empty, as wide as the others, and no more. */
    @Test
    fun withoutANumberEveryPartIsEmpty() {
        val empty = draw(now = null)
        assertEquals(List(5) { ColourRole.ZoneOff }, boxes(empty).map { it.role })
        assertEquals(5, empty.size)
        val with = boxes(draw(ZoneSpot(3, 4))).take(5)
        assertEquals(with.map { it.l to it.r }, boxes(empty).map { it.l to it.r })
    }

    /** By tenths of the part, on whole px; never quite gone, and all of it over the last zone. */
    @Test
    fun theFillGoesThroughTheZoneByTenths() {
        fun end(n: Int, tenth: Int) = boxes(draw(ZoneSpot(n, tenth)))
            .single { it.role == fill(n) && it.l == 9.0 + 23 * (n - 1) }.upTo
        assertEquals(
            listOf(36.0, 36.0, 36.0, 38.0, 40.0, 42.0, 44.0, 46.0, 48.0, 50.0),
            (0..9).map { end(2, it) },
        )
        assertNull(end(5, 10))
        // A part narrower than 13 px keeps a third of itself at least, not 4 px. So narrow is only
        // that of a bar too low for a number.
        val low = seven.copy(b = seven.t + 11)
        val narrow = boxes(draw(ZoneSpot(1, 0), box = low, of = 7)).first { it.upTo != null }
        assertEquals(12.0, narrow.upTo!!, 0.0)
    }

    /**
     * What there is to see of the bar of an example [zones] zones into its ride, by name: how far
     * each part is filled, and how much there is of each colour, rest and number.
     */
    private fun onTheWay(zones: Double): Map<String, Double> {
        val n = minOf(zones.toInt(), 4) + 1
        val bar = ZoneBar(ZoneKind.HR, 5, ZoneSpot(n, 0), ZoneSpot(2, 4), through = zones - (n - 1))
        val seen = HashMap<String, Double>()
        val ops = BarDrawing.ops(five, bar, style, le)
        for (op in ops) {
            val role = ZoneBars.role(op)
            val share = if (role is ColourRole.Faded) role.percent / 100.0 else 1.0
            when (val of = if (role is ColourRole.Faded) role.role else role) {
                is ColourRole.ZoneFill -> {
                    val part = op as DrawOp.Box
                    val at = 1 + ((part.l - five.l) / 23).toInt()
                    seen["fill $at"] = ((part.upTo ?: part.r) - part.l) / (part.r - part.l)
                    // The first part has the colours of all: what is drawn later covers its share.
                    if (at == 1) {
                        val z = (1..5).map { "colour $it" }
                        z.forEach { seen.computeIfPresent(it) { _, was -> was * (1 - share) } }
                        seen.merge("colour ${of.n}", share, Double::plus)
                    }
                }
                is ColourRole.ZoneRest -> seen["rest ${of.n}"] = share
                is ColourRole.ZoneInk -> seen["number ${of.n}"] = share
                else -> Unit
            }
        }
        // Under a full part its rest is not to be seen.
        val full = seen["fill $n"] ?: 0.0
        seen["rest $n"]?.let { seen["rest $n"] = it * (1 - full) }
        return seen
    }

    /**
     * An example that rides through the zones ([ZoneBar.through]) has no jump, from one zone to the
     * next neither: in fifty steps a zone no fill grows by more than a px, and nothing comes or
     * goes at once. But it does so quickly: a tenth into a zone all of it is there, and a tenth
     * before its end nothing of the next one is.
     */
    @Test
    fun onTheWayOneZoneHandsOverToTheNextSoftly() {
        val ride = (0..250).map { onTheWay(it / 50.0) }
        for ((i, pair) in ride.zipWithNext().withIndex()) {
            val (a, b) = pair
            // Before the first px of the fill there is no colour to hand over.
            for (what in a.keys + b.keys) if ("fill 1" in a || !what.startsWith("colour")) {
                val step = abs((a[what] ?: 0.0) - (b[what] ?: 0.0))
                val most = if (what.startsWith("fill")) 0.051 else 0.26
                assertTrue("$what at $i: $step", step <= most)
            }
        }
        for (zone in 1..3) {
            val start = onTheWay(zone + 0.1)
            assertEquals(1.0 to null, start["number ${zone + 1}"] to start["number $zone"])
            assertEquals(1.0 to null, start["colour ${zone + 1}"] to start["colour $zone"])
            val end = onTheWay(zone + 0.9)
            for (what in listOf("number", "colour")) {
                assertEquals(1.0 to null, end["$what ${zone + 1}"] to end["$what ${zone + 2}"])
            }
        }
        val inside = onTheWay(2.5)
        val whole = listOf("fill 1", "fill 2", "colour 3", "number 3").associateWith { 1.0 }
        assertEquals(whole + mapOf("fill 3" to 0.5, "rest 3" to 0.5), inside)
        val between = onTheWay(2.0)
        assertEquals(0.5 to 0.5, between["number 2"] to between["number 3"])
        assertEquals(0.5 to 0.5, between["colour 2"] to between["colour 3"])
        assertEquals("the last zone keeps its number", 1.0, onTheWay(5.0)["number 5"]!!, 0.0)
        assertEquals("and the first", 1.0, onTheWay(0.0)["number 1"]!!, 0.0)
    }

    /**
     * In the frames the app shows no zone gives way to the next at once: of its colour and its
     * number no more than three quarters go in one frame.
     */
    @Test
    fun noFrameOfTheExampleCutsFromOneZoneToTheNext() {
        for (kind in ZoneKind.entries) {
            val ride = ZoneRides.of(kind)
            val of = ride.maxOf { it.n }
            fun there(step: RideStep): Map<Int, Double> {
                val bar = ZoneBar(kind, of, ZoneSpot(step.n, 0), null, step.through)
                val roles = BarDrawing.ops(five, bar, style, le).map { ZoneBars.role(it) }
                return roles.mapNotNull { role ->
                    val ink = (role as? ColourRole.Faded)?.role ?: role
                    val share = if (role is ColourRole.Faded) role.percent / 100.0 else 1.0
                    (ink as? ColourRole.ZoneInk)?.let { it.n to share }
                }.toMap()
            }
            for ((a, b) in (ride + ride[0]).zipWithNext()) {
                val (was, now) = there(a) to there(b)
                val most = (1..of).maxOf { abs((was[it] ?: 0.0) - (now[it] ?: 0.0)) }
                assertTrue("$kind $a $b $most", most <= 0.75)
            }
        }
    }

    /** One bar has the same ops in the same order in every zone: a tick never adds one. */
    @Test
    fun everyZoneHasTheSameOps() {
        val kinds = (1..7).flatMap { n ->
            (0..10).map { tenth ->
                draw(ZoneSpot(n, tenth), ZoneSpot(n, tenth), of = 7).map { it::class }
            }
        }
        assertEquals(1, kinds.distinct().size)
    }

    /** A number out of the zones there are stands in the nearest, as its colour does. */
    @Test
    fun aZoneOutOfRangeIsTheNearest() {
        assertEquals(draw(ZoneSpot(5, 10)), draw(ZoneSpot(9, 12)))
        assertEquals(draw(ZoneSpot(1, 0)), draw(ZoneSpot(0, -1)))
        assertEquals(emptyList<DrawOp>(), draw(now = null, of = 0))
    }

    /** From the start of the bar to as far through its zone as the average is, 3 px under it. */
    @Test
    fun theLineEndsWhereTheAverageIs() {
        fun line(average: ZoneSpot) =
            boxes(draw(null, average)).single { it.role == ColourRole.ZoneAverage }
        assertEquals(
            DrawOp.Box(9.0, 67.0, 42.0, 71.0, 2.0, ColourRole.ZoneAverage), line(ZoneSpot(2, 5)),
        )
        assertEquals(121.0, line(ZoneSpot(5, 10)).r, 0.0)
        assertEquals("a dot at least", 13.0, line(ZoneSpot(1, 0)).r, 0.0)
        val off = draw(null, ZoneSpot(2, 5), style = style.copy(averageBar = false))
        assertTrue(boxes(off).none { it.role == ColourRole.ZoneAverage })
    }

    /** Zone number off takes the number away, and moves no part. */
    @Test
    fun withoutItsNumberABarIsTheSameBar() {
        for ((box, of) in listOf(five to 5, seven to 7)) {
            val on = draw(ZoneSpot(2, 5), box = box, of = of)
            val plain = style.copy(zoneNumber = false)
            val off = draw(ZoneSpot(2, 5), box = box, of = of, style = plain)
            assertEquals(on.filter { it !is DrawOp.Line }, off)
        }
    }

    /**
     * The number is three quarters of the bar's height where its part is wide enough, then lower,
     * down to 13 px. Under that the rider's zone gets wider for a number of full height, while the
     * others keep about 8 px, then the parts stand closer and the others keep 5, or 4 with a lower
     * number. Only then there is none.
     */
    @Test
    fun theNumberGetsLowerBeforeItGoes() {
        fun of(w: Double, h: Double, zones: Int) = BarGeometry.of(w, h, zones, le)
        assertEquals(18.0 to 3.0, of(200.0, 24.0, 5).let { it.caps to it.gap })
        assertEquals(21.0 to 3.0, of(200.0, 28.0, 5).let { it.caps to it.gap })
        val sizes = (40..200).map { w -> of(w.toDouble(), 24.0, 7) }
        val first = sizes.indexOfFirst { it.caps != null }
        assertTrue("$first", first > 0)
        assertTrue("a wider bar has one too", sizes.drop(first).all { it.caps != null })
        assertEquals(null to 2.0, sizes.first().let { it.caps to it.gap })
        val wider = sizes.drop(first).takeWhile { it.own > it.part }
        val equal = sizes.drop(first + wider.size)
        assertTrue("then all are equal", equal.all { it.own == it.part && it.gap == 3.0 })
        assertTrue(equal.all { it.caps!! >= 13 })
        val (far, close) = wider.partition { it.gap == 3.0 }
        assertEquals("the closer ones are the narrower ones", close + far, wider)
        assertTrue("${far.size}", far.size > 10)
        assertTrue("a full number", far.all { it.caps == 18.0 && it.part >= 7.7 })
        assertTrue(close.all { it.part >= 4 && it.gap == 2.0 })
        val (narrowest, others) = close.partition { it.part < 5 }
        assertTrue("4 px only without room at 5", narrowest.isNotEmpty() && others.isNotEmpty())
        for ((w, size) in (40..200).zip(sizes)) {
            assertEquals("$w", w.toDouble(), 6 * (size.part + size.gap) + size.own, 1e-9)
        }
        // Three px over and under it are its least: a bar of 13 px has no room for 11.
        assertNull(of(200.0, 13.0, 5).caps)
        assertEquals(11.0, of(200.0, 14.0, 5).caps!!, 0.0)
    }

    /**
     * In a small bar of seven zones the rider's is as wide as one of five in a bar of that length,
     * with its number, from 77 px on, where the others keep about 8. A shorter bar, and one of five
     * zones, is as any other: no width has a number that is gone or low.
     */
    @Test
    fun aSmallBarHasTheRidersZoneAsHeartRateHasIt() {
        val real = FieldFixtures.layoutEnv(BoxRowsMetrics())
        for (env in listOf(le, real)) for (h in listOf(14.0, 20.0, 24.0, 25.0)) {
            for (tenth in 600..1_300) {
                val w = tenth / 10.0
                fun of(zones: Int, asHeartRate: Boolean) =
                    BarGeometry.of(w, h, zones, env, asHeartRate)
                val (power, heart) = of(7, asHeartRate = true) to of(5, asHeartRate = true)
                val at = "$tenth x $h: ${power.own} ${power.caps}"
                assertEquals(at, of(5, asHeartRate = false).own, heart.own, 0.0)
                if (tenth < 773) {
                    assertEquals(at, of(7, asHeartRate = false).own, power.own, 0.0)
                } else {
                    assertEquals(at, heart.part to heart.caps, power.own to power.caps)
                    assertTrue(at, power.part >= 7.7 && power.gap == 3.0)
                    assertEquals(at, w, 6 * (power.part + power.gap) + power.own, 1e-9)
                }
                assertTrue(at, checkNotNull(power.caps) >= 11)
            }
        }
    }

    /** Ten zones have numbers of two digits, and a part needs the room of both for any of them. */
    @Test
    fun tenZonesHaveRoomForTwoDigits() {
        val nine = BarGeometry.of(200.0, 24.0, 9, le)
        val ten = BarGeometry.of(200.0, 24.0, 10, le)
        assertEquals("nine are equal", nine.part, nine.own, 0.0)
        assertTrue("the tenth is wider: ${ten.own} ${nine.own}", ten.own > ten.part)
        val wide = draw(ZoneSpot(10, 5), box = BarBox(0.0, 0.0, 300.0, 24.0), of = 10)
        assertEquals("10", (wide.last() as DrawOp.Line).text)
    }

    /**
     * An example of the zone colours is the bar alone, over all of its size, as a field draws it:
     * the rider's zone is filled in part, over its dimmed rest, and has its number while the style
     * has it.
     */
    @Test
    fun anExampleIsTheBarOfAFieldAlone() {
        val engine = FieldFixtures.engine(FakeMetrics)
        val palette = PaletteSpec(
            Theme.DARK, ColourIds.KAROO, Highlight.MAIN, ZoneColours.SHADES,
            ZoneTint.ALWAYS_COLOUR, MainTone.DEFAULT, lastZones = true,
        )
        for ((kind, of) in listOf(ZoneKind.HR to 5, ZoneKind.POWER to 7)) for (now in 1..of) {
            for (one in listOf(true, false)) for (number in listOf(true, false)) {
                val look = style.copy(barOneColour = one, zoneNumber = number)
                val spot = ZoneSpot(now, 6)
                val plan = engine.zoneBar(BarShot(kind, spot, of, 432, 32, look, palette))
                val at = "$kind $now of $of, one colour $one"
                assertEquals(432 to 32, plan.w to plan.h)
                assertEquals(0, plan.headerBandPx)
                val fills = (1..now).map {
                    ColourRole.ZoneFill(if (one) now else it, of, kind)
                }
                val roles = plan.ops.map { ZoneBars.role(it) }
                assertEquals(at, fills, roles.filterIsInstance<ColourRole.ZoneFill>())
                assertEquals(at, of - now, roles.count { it == ColourRole.ZoneOff })
                assertEquals(at, 1, roles.count { it == ColourRole.ZoneRest(now, of, kind) })
                val texts = plan.ops.filterIsInstance<DrawOp.Line>().map { it.text }
                assertEquals(at, if (number) listOf("$now") else emptyList(), texts)
                assertEquals(0.0, boxes(plan.ops).minOf { it.l }, 0.0)
                assertEquals(432.0, boxes(plan.ops).maxOf { it.r }, 1e-9)
                assertTrue(boxes(plan.ops).all { it.t == 0.0 && it.b == 32.0 })
                val part = boxes(plan.ops).single { it.upTo != null }
                assertEquals(at, 0.6, (part.upTo!! - part.l) / (part.r - part.l), 0.02)
            }
        }
    }
}
