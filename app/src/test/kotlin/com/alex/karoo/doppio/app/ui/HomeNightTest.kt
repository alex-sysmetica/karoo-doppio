package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.home.HomeFrame
import com.alex.karoo.doppio.app.core.home.HomeSpec
import com.alex.karoo.doppio.app.core.home.HomeWorld
import java.io.File
import java.util.Collections
import java.util.IdentityHashMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Home picture at night (KE-176): the same ride from a table and pages of its own, in yellow
 * and in white light, with the light of the bike and of the cities.
 */
class HomeNightTest {
    @Test
    fun everyPieceOfTheDayHasItsNightAtTheSameScales() {
        for (piece in HomeSpec.shipped.pieces) {
            val day = DAY.cellsOf(piece.key)?.map { it.zc }
            assertEquals(piece.key, day, NIGHT.cellsOf(piece.key)?.map { it.zc })
        }
    }

    @Test
    fun onlyTheNightHasLights() {
        assertNull(DAY.night)
        assertNotNull(NIGHT.night)
    }

    /** One table serves both lights, so a page is as large in both. */
    @Test
    fun theCellsLieInsideTheirPages() {
        for (white in listOf(false, true)) {
            val pages = (0 until NIGHT.pages).map { size(picture("pic_home_world_$it", white)) }
            for (key in HomeSpec.shipped.pieces.map { it.key } + GLOW) {
                for (c in NIGHT.cellsOf(key).orEmpty()) {
                    val (w, h) = pages[c.page]
                    assertTrue(key, c.x >= 0 && c.y >= 0 && c.x + c.w <= w && c.y + c.h <= h)
                }
            }
        }
    }

    /** A page no lamp lights is there once. The others differ by their light, so they are two. */
    @Test
    fun aPageOfLightIsThereInYellowAndInWhite() {
        val white = (0 until NIGHT.pages)
            .filter { File(DRAWN, "pic_home_world_${it}_night_white.webp").isFile }
        assertTrue("$white of ${NIGHT.pages}", white.isNotEmpty() && white.size < NIGHT.pages)
        val lit = NIGHT.cellsOf("approved-cafe")!! + NIGHT.cellsOf(GLOW)!!
        assertTrue(lit.all { it.page in white })
    }

    @Test
    fun everyColourHasItsNight() {
        val riders = File(DRAWN).list().orEmpty().mapNotNull { RIDER.matchEntire(it) }
            .map { it.groupValues[1] }
        assertEquals(12, riders.size)
        for (colour in riders) {
            val sheet = File(DRAWN, "pic_home_rider_${colour}_night.webp")
            assertEquals(colour, size(File(DRAWN, "pic_home_rider_$colour.webp")), size(sheet))
            for (light in listOf("_night", "_night_white")) {
                val still = File("src/main/res/drawable", "pic_home_$colour$light.xml").readText()
                val layers = LAYER.findAll(still).map { it.groupValues[1] }.toList()
                assertEquals(
                    listOf("pic_home_still$light", "pic_home_front_${colour}_night"),
                    layers,
                )
                for (l in layers) assertEquals(l, 480 to 250, size(File(DRAWN, "$l.webp")))
            }
        }
        assertEquals(size(File(DRAWN, "pic_home_ground.webp")), size(picture("pic_home_ground")))
    }

    /** The bike does not move on the picture: the night's rider stands where the day's does. */
    @Test
    fun theRiderHasTheDaysCells() {
        val (day, night) = listOf(DAY.rider, NIGHT.rider).map {
            listOf(it.x, it.y, it.w, it.h, it.cols, it.frames)
        }
        assertEquals(day, night)
    }

    @Test
    fun theLightsOfTheBikeLieOnThePicture() {
        val night = NIGHT.night!!
        val (w, h) = size(picture("pic_home_lights"))
        for (l in listOf(night.beam, night.under, night.over)) {
            assertTrue(l.x >= 0 && l.y >= 0 && l.x + l.w <= w && l.y + l.h <= h)
            assertTrue(l.left >= 0 && l.top >= 0 && l.left + l.w <= 480 && l.top + l.h <= 250)
        }
        assertTrue("the beam is in front", night.beam.left > NIGHT.rider.x + NIGHT.rider.w / 2)
        assertTrue("the red is behind", night.over.left < NIGHT.rider.x + NIGHT.rider.w / 2)
    }

    /** Else the light of a city would be blown up. */
    @Test
    fun theGlowIsAsLargeAsTheLargestCity() {
        val glow = NIGHT.night!!.glow
        val cities = HomeSpec.shipped.pieces.map { it.key }.filter { it.startsWith(glow.behind) }
        assertTrue("$cities", cities.size > 1)
        val largest = cities.flatMap { NIGHT.cellsOf(it).orEmpty() }.maxOf { it.zc }
        assertEquals(largest, glow.cells.last().zc)
    }

    /**
     * A piece is drawn until its light has left the picture, and from before it comes in: what the
     * table's reach leaves out has no pixel on the picture. By the day's list a street lamp's light
     * would go out in one frame at the edge.
     */
    @Test
    fun noLightComesOrGoesInOneFrame() {
        val reach = NIGHT.night!!.reach
        var cutByDay = 0
        for (seed in 1..3) {
            val world = HomeWorld(HomeSpec.shipped, seed)
            val day = HomeFrame(world)
            val night = HomeFrame(world, reach)
            val all = HomeFrame(world, 5 * reach)
            for (road in 0..15 * 60 * 200 step 25) {
                world.advance(road.toDouble(), Int.MAX_VALUE)
                // The frames of a world share the items of its pieces, so an item is itself.
                val byDay = itself(day.visible(road.toDouble()))
                val atNight = itself(night.visible(road.toDouble()))
                for (it in all.visible(road.toDouble())) {
                    if (it.layer in OF_THE_FRAME || !onPicture(it)) continue
                    assertTrue("${it.key} at ${it.x}, seed $seed, road $road", it in atNight)
                    if (it !in byDay) cutByDay++
                }
            }
        }
        assertTrue("no light reaches past a piece: the test tests nothing", cutByDay > 0)
    }

    private fun itself(items: List<HomeFrame.Item>): Set<HomeFrame.Item> =
        Collections.newSetFromMap(IdentityHashMap<HomeFrame.Item, Boolean>())
            .apply { addAll(items) }

    /** Whether a cell of [it] at night, or the light of its city, lies on the picture. */
    private fun onPicture(it: HomeFrame.Item): Boolean {
        val glow = NIGHT.night!!.glow
        val behind = if (it.key.startsWith(glow.behind)) glow.cells else emptyArray()
        return onPicture(NIGHT.cellsOf(it.frameKey ?: it.key)!!.toTypedArray(), it.x, it.z) ||
            behind.isNotEmpty() && onPicture(behind, it.x + glow.middle * it.z, it.z)
    }

    private fun onPicture(cells: Array<HomeArt.Cell>, x: Double, z: Double): Boolean {
        val c = HomeArt.pick(cells, Math.round(z * 1000).toInt())
        val s = z * 1000 / c.zc
        return x - c.ox * s < 480 && x + (c.w - c.ox) * s > 0
    }

    private companion object {
        /** The items a frame has of its own, always there. */
        val OF_THE_FRAME = setOf("ground", "marks", "rider")
        const val DRAWN = "src/main/res/drawable-nodpi"
        const val GLOW = "city-glow"
        val RIDER = Regex("pic_home_rider_([a-z]+)\\.webp")
        val LAYER = Regex("@drawable/([a-z0-9_]+)")
        val DAY = table("pic_home_art")
        val NIGHT = table("pic_home_art_night")

        fun table(name: String) = HomeArt.parse(File("src/main/res/raw/$name.json").readText())

        /** The night's file of [name] in one light: the white one where there is one. */
        fun picture(name: String, white: Boolean = false): File {
            val own = File(DRAWN, "${name}_night_white.webp")
            return if (white && own.isFile) own else File(DRAWN, "${name}_night.webp")
        }

        fun size(file: File): Pair<Int, Int> = LosslessWebp.sizeOf(file)
    }
}
