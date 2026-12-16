package com.alex.karoo.doppio.app.ui

import android.graphics.Bitmap
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.android.MotionDriver
import com.alex.karoo.doppio.ui.android.PictureMotion
import com.alex.karoo.doppio.ui.android.PictureParts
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
 * view is on screen and the element lets it move. Hidden, it keeps its place.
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
        val seen = seen(SCENE.layers[0], ride.road)
        assertEquals(listOf("10 at 10.0", "90 at 90.0"), seen)
        val rider = SCENE.rider.frame(ride.turn)
        assertEquals(listOf(5, 6, 0, 0), listOf(rider.x, rider.y, rider.atlasX, rider.atlasY))
    }

    @Test
    fun aMissingPartLeavesThePictureStill() {
        val parts = NoParts()
        assertNull(WelcomeFloat().open(parts, null))
        assertNull(HomeRide().open(parts, ColourRef("forest")))
        assertEquals(listOf("welcome_ground", "home_rider_forest"), parts.asked)
        assertNull("a ride with no colour", HomeRide().open(parts, null))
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
        val rider = SCENE.rider.frame(ride.turn)
        assertEquals("frame 1 of 4", listOf(20, 0), listOf(rider.atlasX, rider.atlasY))
    }

    @Test
    fun aLayerMovesAtItsShareOfTheRoadAndLoops() {
        val layer = SCENE.layers[0]
        assertEquals(listOf("90 at 80.0"), seen(layer, 20.0).filter { it.startsWith("90") })
        assertEquals("a whole loop on", seen(layer, 0.0), seen(layer, 240.0))
        assertEquals(
            "a sprite on the seam shows at both ends",
            listOf("90 at 110.0", "90 at -10.0"),
            seen(layer, 200.0, width = 120).filter { it.startsWith("90") },
        )
    }

    @Test
    fun onlyASpriteAsLongAsItsLoopIsCutOutOfItsAtlas() {
        val hills = SCENE.layers[1]
        assertEquals(
            "its two ends meet in view, between two pixels",
            listOf("0 at 59.5", "0 at -60.5"),
            seen(hills, 242.0),
        )
        assertSame("the hills", hills.sprites[0], hills.cut)
        assertNull("sprites with gaps between them", SCENE.layers[0].cut)
        val alone = RideLayer("sign", 120, 1.0, listOf(RideSprite(0, 0, 119, 10, 0, 0)))
        assertNull("a sprite that leaves a gap at the seam", alone.cut)
    }

    @Test
    fun version2NamesEachLayersAtlasAndAnimatesItsBirds() {
        assertEquals(listOf("trees", "sky", "sky"), SCENE_2.layers.map { it.atlas })
        assertEquals("version 1 takes the layer's name", "hills", SCENE.layers[1].atlas)
        val bird = SCENE_2.layers[1].sprites.single()
        assertEquals(listOf(40, 5, 6, 4), listOf(bird.x, bird.y, bird.w, bird.h))
        val anim = bird.anim!!
        assertEquals(
            "a wingbeat at 8 frames a second",
            listOf(0, 10, 20, 10, 0),
            (0..4).map { anim.cell(it / 8.0 + 0.01).atlasX },
        )
        assertNull("a still sprite", SCENE_2.layers[0].sprites[0].anim)
    }

    @Test
    fun aLayerWithANegativeSpeedEntersFromTheLeft() {
        val flight = SCENE_2.layers[2]
        assertEquals("out of view at the start", emptyList<String>(), seen(flight, 0.0))
        assertEquals(listOf("114 at -2.0"), seen(flight, 40.0))
        assertEquals(listOf("114 at 6.0"), seen(flight, 120.0))
    }

    @Test
    fun version3RotorsTurnRoundTheirPivot() {
        val scene = RideScene.parse(
            MANIFEST_2.replace("\"version\":2", "\"version\":3")
                .replace("[[10,3,30,20,0,0]]", "[[10,3,30,20,0,0],[20,4,12,10,40,0,6,5,60,90]]"),
        )
        val rotor = scene.layers[0].sprites[1]
        val spin = rotor.spin!!
        assertEquals(listOf(6, 5, 60, 90), listOf(spin.pivotX, spin.pivotY, spin.rate, spin.phase))
        assertEquals("its phase at the start", 90f, spin.angle(0.0), 1e-4f)
        assertEquals("a quarter turn in a second and a half", 180f, spin.angle(1.5), 1e-4f)
        assertEquals("it can reach past its box", 12, rotor.reach)
        assertNull("a still sprite", scene.layers[0].sprites[0].spin)
    }

    @Test
    fun anUnknownVersionIsRefused() {
        val refused = runCatching { RideScene.parse("""{"version":4}""") }.exceptionOrNull()
        assertTrue("$refused", refused is IllegalArgumentException)
        val file = runCatching {
            RideScene.parse(
                MANIFEST_2.replace("\"atlas\":\"trees\"", "\"atlas\":\"trees.png\""),
            )
        }.exceptionOrNull()
        assertTrue("a file name is no atlas name: $file", file is IllegalArgumentException)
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
    fun aDroppedFrameNeverMakesAJump() {
        val ride = HomeRide()
        val driver = driver(ride)
        driver.frame(0)
        driver.frame(3 * SECOND)
        assertEquals(200 * MotionDriver.LONGEST_STEP, ride.road, 1e-9)
    }

    private fun driver(motion: PictureMotion) = MotionDriver().apply {
        this.motion = motion
        animated = true
        onScreen = true
    }

    /** The sprites in view, each by its x in the loop and where it is now. */
    private fun seen(layer: RideLayer, road: Double, width: Int = 100): List<String> {
        val seen = mutableListOf<String>()
        layer.eachInView(road, width) { sprite, x -> seen += "${sprite.x} at $x" }
        return seen
    }

    /** An app that has no part of any picture. */
    private class NoParts : PictureParts {
        val asked = mutableListOf<String>()

        override fun bitmap(name: String): Bitmap? {
            asked += name
            return null
        }

        override fun text(name: String): String? = null
    }

    private companion object {
        const val SECOND = 1_000_000_000L

        /**
         * A small scene of the manifest's shape: one layer at half the road's speed, and one at a
         * quarter of it that fills its loop.
         */
        val SCENE = RideScene.parse(
            """
            {"W":100,"H":50,"frames":4,"ground":"ground.png",
             "layers":[{"name":"trees","T":120,"speed":0.5,"atlas":"trees.png",
               "sprites":[[10,3,30,20,0,0],[90,4,20,20,30,0],[110,4,5,20,50,0]]},
               {"name":"hills","T":120,"speed":0.25,"atlas":"hills.png",
               "sprites":[[0,5,120,40,0,0]]}],
             "rider":{"x":5,"y":6,"w":20,"h":30,"cols":2}}
            """.trimIndent(),
        )

        /**
         * Version 2: a layer of trees, two flights sharing the atlas `sky`, the second drifting the
         * rider's way at a tenth of the road's speed.
         */
        val MANIFEST_2 = """
            {"version":2,"W":100,"H":50,"frames":4,"period":6.0,"road":200,"rpm":80,
             "anims":[{"cells":[[0,0,6,4],[10,0,6,4],[20,0,6,4]],"seq":[0,1,2,1],"fps":8}],
             "layers":[{"name":"trees","atlas":"trees","T":120,"speed":0.5,
               "sprites":[[10,3,30,20,0,0]]},
               {"name":"bird1","atlas":"sky","T":120,"speed":-0.05,"sprites":[[40,5,0]]},
               {"name":"bird2","atlas":"sky","T":120,"speed":-0.1,"sprites":[[114,5,0]]}],
             "rider":{"x":5,"y":6,"w":20,"h":30,"cols":2}}
        """.trimIndent()

        val SCENE_2 = RideScene.parse(MANIFEST_2)
    }
}
