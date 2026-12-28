package com.alex.karoo.doppio.app.ui

import android.graphics.Bitmap
import com.alex.karoo.doppio.app.core.home.HomeFrame
import com.alex.karoo.doppio.app.core.home.HomeSpec
import com.alex.karoo.doppio.app.core.home.HomeWorld
import com.alex.karoo.doppio.app.core.model.HomeRider
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.android.MotionDriver
import com.alex.karoo.doppio.ui.android.PictureMotion
import com.alex.karoo.doppio.ui.android.PictureParts
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A moving picture starts at frame 0, its still, and stays there until it is driven: while its
 * view is on screen and the element lets it move. Hidden, it keeps its place; opened again, it
 * starts at its still.
 */
class StillFrameTest {

    // The still of each motion.

    @Test
    fun everyPropRestsAtFrame0() {
        val float = WelcomeFloat()
        assertEquals(10, WelcomeFloat.PROPS.size)
        for (i in WelcomeFloat.PROPS.indices) {
            assertEquals(WelcomeFloat.PROPS[i].name, 0.0, float.dx(i), 0.0)
            assertEquals(WelcomeFloat.PROPS[i].name, 0.0, float.dy(i), 0.0)
        }
    }

    @Test
    fun theRideStartsAtItsStill() {
        val ride = HomeRide()
        assertEquals(0.0, ride.road, 0.0)
        assertEquals(0.0, ride.turn, 0.0)
        // Frame 0 is the world's still at road 0, the same for every seed.
        for (seed in listOf(ride.seed, 1, -7)) {
            val w = HomeWorld(HomeSpec.shipped, seed).apply { advance(0.0) }
            val items = HomeFrame(w).visible(0.0)
                .map { "${it.layer} ${it.frame} ${it.x} ${it.y}" }
            assertEquals(STILL, items)
        }
    }

    /** The table itself: a ride meets a piece only when its world happens to place it. */
    @Test
    fun everyPieceHasACellButTheOnesNeverPlaced() {
        val without = HomeSpec.shipped.pieces.map { it.key }.filter { ART.cellsOf(it) == null }
        assertEquals(NEVER_PLACED.sorted(), without.sorted())
    }

    @Test
    fun theArtHasACellForEveryPieceTheWorldDraws() {
        val art = ART
        val pages = art.pages.map { File("src/main/res/drawable-nodpi/pic_home_${it.name}.webp") }
        assertTrue("its pages", pages.all { it.isFile })
        // Each city, country and place has a page of its own, by the name the world asks for.
        val packs = HomeSpec.shipped.packs.filter { it != "more" }
        assertEquals(packs.sorted(), art.pages.mapNotNull { it.pack }.sorted())
        val spec = HomeSpec.shipped
        val missing = sortedSetOf<String>()
        val elsewhere = sortedSetOf<String>()
        for (seed in 1..3) {
            val w = HomeWorld(spec, seed)
            val frame = HomeFrame(w)
            var road = 0.0
            while (road <= 20 * 60 * 200.0) {
                w.advance(road, Int.MAX_VALUE)
                val open = w.packsFor(road, 0)
                for (it in frame.visible(road)) {
                    if (it.layer == "ground" || it.layer == "rider") continue
                    val keys = listOfNotNull(it.frameKey ?: it.key, it.front?.key) +
                        it.rotors.orEmpty().map { r -> r.key }
                    for (k in keys) {
                        val cell = art.cellsOf(k)?.last()
                        if (cell == null) {
                            missing.add(k)
                        } else {
                            val pack = art.pages[cell.page].pack
                            if (pack != null && pack !in open) elsewhere.add("$k in $pack")
                        }
                    }
                }
                road += 100.0
            }
        }
        assertEquals(emptySet<String>(), missing)
        assertEquals("drawn while its page is not asked for", emptySet<String>(), elsewhere)
        // The still is drawn from cells at its own scales.
        val w = HomeWorld(spec, 1).apply { advance(0.0) }
        for (it in HomeFrame(w).visible(0.0)) {
            if (it.layer == "ground" || it.layer == "rider") continue
            val z = Math.round(it.z * 1000).toInt()
            assertTrue(it.key, art.cellsOf(it.frameKey ?: it.key)!!.any { c -> c.zc == z })
        }
    }

    @Test
    fun eachProcessRidesItsOwnWorld() {
        assertTrue("a seed of its own", List(4) { HomeRide().seed }.toSet().size > 1)
        assertEquals(42, HomeRide(42).seed)
    }

    @Test
    fun aMissingPartLeavesThePictureStill() {
        val parts = NoParts()
        assertNull(WelcomeFloat().open(parts, PictureRef("welcome")))
        assertNull(HomeRide().open(parts, FOREST))
        assertNull(HomeStills().make(parts, FOREST))
        assertEquals("no table, no rider", listOf("welcome_ground"), parts.asked)
    }

    /** The ride opens the sheet of the rider the picture names, and no other (KE-204). */
    @Test
    fun theRideAsksForTheRiderOfThePicture() {
        for (rider in HomeRider.entries) {
            val parts = NoParts(RIDERS)
            assertNull(HomeRide().open(parts, FOREST.copy(version = rider.id)))
            assertEquals(listOf("home_rider_${rider.id}"), parts.asked)
        }
        val parts = NoParts(RIDERS)
        assertNull(HomeRide().open(parts, FOREST))
        assertEquals("a picture that names nobody", listOf("home_rider_road"), parts.asked)
    }

    @Test
    fun aRiderOrAColourNobodyKnowsLeavesThePictureStill() {
        for (picture in listOf(
            PictureRef("home"), PictureRef("home", ColourRef("plaid")),
            FOREST.copy(version = "tandem"),
        )) {
            val parts = NoParts(RIDERS)
            assertNull(HomeRide().open(parts, picture))
            assertNull(HomeStills().make(parts, picture))
            assertEquals("$picture", emptyList<String>(), parts.asked)
        }
    }

    // How far each motion goes.

    @Test
    fun thePropsDriftOnTheirOwnPaths() {
        val float = WelcomeFloat()
        var farX = 0.0
        var farY = 0.0
        var last = DoubleArray(20)
        repeat(60 * 60) { frame ->
            float.advance(1 / 60.0)
            val now = DoubleArray(20) { if (it < 10) float.dx(it) else float.dy(it - 10) }
            for (i in 0 until 10) {
                farX = maxOf(farX, abs(now[i]))
                farY = maxOf(farY, abs(now[i + 10]))
                val step = hypot(now[i] - last[i], now[i + 10] - last[i + 10])
                assertTrue("prop $i jumps $step px at frame $frame", step < 0.2)
            }
            last = now
        }
        assertTrue("sideways $farX", farX in 2.8..3.4)
        assertTrue("up and down $farY", farY in 5.5..6.2)
        val cycles = WelcomeFloat.PROPS.map { it.cycle }
        assertTrue("$cycles", cycles.all { it in 7.0..13.0 })
        assertEquals("$cycles", 10, cycles.distinct().size)
    }

    @Test
    fun thePropsAreOutOfStep() {
        val float = WelcomeFloat()
        float.advance(3.0)
        val places = WelcomeFloat.PROPS.indices.map { float.dy(it) }
        assertTrue("$places", places.any { it > 1 } && places.any { it < -1 })
    }

    @Test
    fun theRideGoesAt80RpmAnd200PxPerSecond() {
        val ride = HomeRide()
        ride.advance(0.5)
        assertEquals(100.0, ride.road, 1e-9)
        assertEquals(80 / 60.0 / 2, ride.turn, 1e-9)
        ride.advance(0.5)
        assertEquals(80 / 60.0 - 1, ride.turn, 1e-9)
    }

    // The driver: when a motion goes on.

    @Test
    fun aMotionThatIsNotDrivenStaysOnFrame0() {
        for (set in listOf<MotionDriver.() -> Unit>(
            { animated = false; onScreen = true },
            { animated = true; onScreen = false },
            { animated = false; onScreen = false },
        )) {
            val float = WelcomeFloat()
            val ride = HomeRide()
            for (motion in listOf<PictureMotion>(float, ride)) {
                val driver = MotionDriver().apply { this.motion = motion }.apply(set)
                assertFalse(driver.moving)
                for (second in 0L..5L) assertFalse(driver.frame(second * SECOND))
            }
            assertEquals(0.0, ride.road, 0.0)
            assertEquals(0.0, ride.turn, 0.0)
            assertEquals(0.0, float.dx(0), 0.0)
        }
    }

    @Test
    fun aDrivenMotionMoves() {
        val ride = HomeRide()
        val float = WelcomeFloat()
        for (motion in listOf(ride, float)) {
            val driver = driver(motion)
            assertTrue(driver.frame(0))
            assertTrue(driver.frame(SECOND / 20))
        }
        assertEquals(10.0, ride.road, 1e-9)
        assertNotEquals(0.0, float.dx(0), 0.0)
    }

    @Test
    fun theStillShowsWheneverThePictureMayNotMove() {
        val driver = driver(HomeRide())
        assertFalse(driver.still)
        driver.animated = false
        assertTrue(driver.still)
        assertTrue("a picture with no motion", MotionDriver().apply { animated = true }.still)
    }

    @Test
    fun aHiddenRidePicksUpWhereItWas() {
        val ride = HomeRide()
        val driver = driver(ride)
        driver.frame(0)
        driver.frame(SECOND / 20)
        driver.onScreen = false
        assertFalse(driver.frame(SECOND))
        driver.onScreen = true
        driver.frame(60 * SECOND)
        assertEquals("the time hidden counts for nothing", 10.0, ride.road, 1e-9)
        driver.frame(60 * SECOND + SECOND / 20)
        assertEquals(20.0, ride.road, 1e-9)
    }

    @Test
    fun aStripOfAPictureIsNotEnoughToMoveIt() {
        // Home, 250 px high, scrolled to its end leaves 10 px.
        assertFalse(MotionDriver.seenEnough(10, 250))
        assertFalse(MotionDriver.seenEnough(23, 250))
        assertTrue(MotionDriver.seenEnough(24, 250))
        assertTrue(MotionDriver.seenEnough(250, 250))
        assertTrue("a small picture seen whole", MotionDriver.seenEnough(20, 20))
        assertFalse(MotionDriver.seenEnough(19, 20))
    }

    @Test
    fun aRestartedMotionIsAtItsStill() {
        val ride = HomeRide()
        ride.advance(5.0)
        ride.restart()
        assertEquals(0.0, ride.road, 0.0)
        assertEquals(0.0, ride.turn, 0.0)
        ride.advance(0.5)
        assertEquals("it rides on from there", 100.0, ride.road, 1e-9)

        val float = WelcomeFloat()
        float.advance(5.0)
        assertNotEquals(0.0, float.dy(0), 0.0)
        float.restart()
        for (i in WelcomeFloat.PROPS.indices) {
            assertEquals(WelcomeFloat.PROPS[i].name, 0.0, float.dx(i), 0.0)
            assertEquals(WelcomeFloat.PROPS[i].name, 0.0, float.dy(i), 0.0)
        }
    }

    /** The world lets go of the road behind it, so the one ridden has no start to show again. */
    @Test
    fun aRestartedRideHasAWorldThatStartsAtTheStill() {
        val ride = HomeRide(seed = 1)
        val ridden = ride.worldMade()
        repeat(60) { ride.advance(5.0) }
        assertSame("a ride that goes on keeps its world", ridden, ride.worldMade())
        ride.restart()
        val items = HomeFrame(ride.worldMade()).visible(ride.road)
            .map { "${it.layer} ${it.frame} ${it.x} ${it.y}" }
        assertEquals(STILL, items)
    }

    /** Settings › Developer › Longer cities: every district of a city in a passage. */
    @Test
    fun theRideIsMadeAnewForLongerCities() {
        var long = false
        val ride = HomeRide(seed = 1, longCities = { long })
        assertFalse("nothing is made yet", ride.stale)
        val short = cityLength(ride)
        assertFalse(ride.stale)
        long = true
        assertTrue("made for short cities", ride.stale)
        ride.restart()
        assertFalse(ride.stale)
        assertTrue("one of $short px, then all", cityLength(ride) > short * 3 / 2)
        assertFalse(ride.stale)
        long = false
        assertTrue("and back", ride.stale)
    }

    /** How long the first city of [ride] is on the road, in px. */
    private fun cityLength(ride: HomeRide): Int {
        val world = ride.worldMade()
        val here = (0..SECONDS).filter {
            world.advance(it * 200.0)
            world.cityAt(it * 200.0) != null
        }
        val first = here.first()
        return here.withIndex().takeWhile { (i, second) -> second == first + i }.size * 200
    }

    @Test
    fun aDroppedFrameNeverMakesAJump() {
        val ride = HomeRide()
        val driver = driver(ride)
        driver.frame(0)
        driver.frame(3 * SECOND)
        assertEquals(200 * MotionDriver.LONGEST_STEP, ride.road, 1e-9)
    }

    @Test
    fun aMotionDrawsAtItsOwnRate() {
        for ((fps, want) in listOf(60 to 60, 40 to 40, 30 to 30, 20 to 20)) {
            val motion = object : PictureMotion {
                var moved = 0.0
                override val framesPerSecond = fps
                override fun restart() = Unit
                override fun advance(seconds: Double) {
                    moved += seconds
                }
                override fun open(parts: PictureParts, picture: PictureRef) = null
            }
            val driver = driver(motion)
            var drawn = 0
            // A second of display frames at 60 Hz, after the first.
            driver.frame(0)
            for (f in 1..60) {
                driver.frame(f * SECOND / 60)
                if (driver.drawn) drawn++
            }
            assertEquals("$fps a second", want, drawn)
            assertTrue("time moves on whole: ${motion.moved}", motion.moved in 0.95..1.000001)
        }
    }

    private fun driver(motion: PictureMotion) = MotionDriver().apply {
        this.motion = motion
        animated = true
        onScreen = true
    }

    /** An app that has no part of any picture, but the [texts] given. */
    private class NoParts(private val texts: Map<String, String> = emptyMap()) : PictureParts {
        val asked = mutableListOf<String>()
        override val look: String? = null

        override fun bitmap(name: String): Bitmap? {
            asked += name
            return null
        }

        override fun text(name: String): String? = texts[name]
    }

    private companion object {
        const val SECOND = 1_000_000_000L

        val FOREST = PictureRef("home", ColourRef("forest"))

        val RIDERS =
            mapOf("home_riders" to File("src/main/res/raw/pic_home_riders.json").readText())

        /** Of road: long enough for a first city and all its districts to pass. */
        const val SECONDS = 400

        val ART = HomeArt.parse(File("src/main/res/raw/pic_home_art.json").readText())

        /** The pieces of the spec that no world places, so the exporter gives them no cell. */
        val NEVER_PLACED = listOf(
            "apptree-0", "apptree-1", "apptree-2", "apptree-3", "apptree-4", "apptree-5",
            "apptree-6", "apptree-7", "apptree-8", "appyard-10", "appyard-9", "bird-soaring@0",
            "bird-soaring@1", "city-back", "city-back-berlin", "city-back-oldtown",
            "city-back-palace", "city-back-river", "city-rows-a-front", "city-rows-a-mid",
            "city-rows-b-front", "city-rows-b-mid", "city-rows-c-front", "city-rows-c-mid",
            "city-rows-d-front", "city-rows-d-mid", "city-rows-mix-front", "city-rows-mix-mid",
            "city-track-bridge", "city-track-crossing", "city-track-sidings",
            "city-track-train", "city-track-tunnel", "cloud-bank@0", "cloud-drift@0",
            "cloud-lumpy@0", "cloud-pair@0", "cloud-puff@0", "cloud-small-b@0",
            "cloud-streak@0", "cloud-tall@0", "cloud-trio@0", "far-city", "far-city-b",
            "far-container", "far-estate", "far-industrial", "far-logistics", "far-power",
            "far-railyard", "far-retail", "far-stadium", "far-station", "far-suburb",
            "far-viaduct", "helicopter@0", "helicopter@1", "helicopter@2", "mid-pylons",
            "mid-rail-in", "mid-rail-in-b", "mid-rail-in-c", "mid-rail-out", "mid-rail-out-b",
            "mid-rail-out-c", "mid-train", "milestone", "shadow-20", "shadow-24", "shadow-32",
            "shadow-34", "shadow-38", "water-point",
        )

        /** Frame 0 of every world: the still. */
        val STILL: List<String> = HomeWorld(HomeSpec.shipped, 1).let { w ->
            w.advance(0.0)
            HomeFrame(w).visible(0.0).map { "${it.layer} ${it.frame} ${it.x} ${it.y}" }
        }
    }
}
