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
 * The Home picture at night (KE-176): the same ride from a table and pages of its own,
 * with the light of the bike and of the cities.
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

    /** Were one missing, its city would be a gap in the night's ride. */
    @Test
    fun everyCityAndCountryHasItsNightPage() {
        val packs = NIGHT.pages.mapNotNull { it.pack }
        assertEquals(DAY.pages.mapNotNull { it.pack }.sorted(), packs.sorted())
        for (page in NIGHT.pages) {
            assertTrue(page.name, page.name.endsWith("_night"))
            assertEquals(page.name, page.w to page.h, size(File(DRAWN, "pic_home_${page.name}.webp")))
        }
    }

    /** What every ride needs is always open; a city's pieces lie on the city's own page. */
    @Test
    fun aPieceLiesOnThePageOfItsCity() {
        for (piece in HomeSpec.shipped.pieces) for (c in NIGHT.cellsOf(piece.key).orEmpty()) {
            val pack = piece.pack.takeIf { it != "more" }
            assertEquals(piece.key, pack, NIGHT.pages[c.page].pack)
        }
        assertTrue(NIGHT.night!!.glow.cells.all { NIGHT.pages[it.page].pack == null })
    }

    @Test
    fun theCellsLieInsideTheirPages() {
        for (key in HomeSpec.shipped.pieces.map { it.key } + GLOW) {
            for (c in NIGHT.cellsOf(key).orEmpty()) {
                val page = NIGHT.pages[c.page]
                assertTrue(key, c.x >= 0 && c.y >= 0 && c.x + c.w <= page.w && c.y + c.h <= page.h)
            }
        }
    }

    @Test
    fun everyColourHasItsNight() {
        val riders = File(DRAWN).list().orEmpty().mapNotNull { RIDER.matchEntire(it) }
            .map { it.groupValues[1] }
        assertEquals(12, riders.size)
        for (colour in riders) {
            val sheet = File(DRAWN, "pic_home_rider_${colour}_night.webp")
            assertEquals(colour, size(File(DRAWN, "pic_home_rider_$colour.webp")), size(sheet))
            val still = File("src/main/res/drawable", "pic_home_${colour}_night.xml").readText()
            val layers = LAYER.findAll(still).map { it.groupValues[1] }.toList()
            assertEquals(listOf("pic_home_still_night", "pic_home_front_${colour}_night"), layers)
            for (l in layers) assertEquals(l, 480 to 250, size(File(DRAWN, "$l.webp")))
        }
        val ground = size(File(DRAWN, "pic_home_ground.webp"))
        assertEquals(ground, size(File(DRAWN, "pic_home_ground_night.webp")))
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
        val (w, h) = size(File(DRAWN, "pic_home_lights_night.webp"))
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

    /** What lies flat in a city has no lamps: the frame lists it as by day, so it is as wide. */
    @Test
    fun theGroundOfACityIsAsLargeAsByDay() {
        val flat = HomeSpec.shipped.groundEnds.keys
        assertTrue("$flat", flat.size > 40)
        for (key in flat) {
            val (day, night) = listOf(DAY, NIGHT).map { art ->
                art.cellsOf(key)!!.map { listOf(it.w, it.h, it.ox, it.oy) }
            }
            assertEquals(key, day, night)
        }
    }

    /**
     * A piece is drawn until its light has left the picture, and from before it comes in: what the
     * table's reach leaves out has no pixel on the picture. By the day's list a street lamp's light
     * would go out in one frame at the edge.
     */
    @Test
    fun noLightComesOrGoesInOneFrame() {
        val reach = NIGHT.night!!.reach
        val cutByDay = HashSet<String>()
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
                    if (it.layer in OTHERS || !onPicture(it)) continue
                    assertTrue("${it.key} at ${it.x}, seed $seed, road $road", it in atNight)
                    if (it !in byDay) cutByDay += it.layer
                }
            }
        }
        assertTrue("light passes the pieces of $cutByDay", cutByDay.size > 3)
    }

    private fun itself(items: List<HomeFrame.Item>): Set<HomeFrame.Item> =
        Collections.newSetFromMap(IdentityHashMap<HomeFrame.Item, Boolean>())
            .apply { addAll(items) }

    /** Whether a cell of [it] at night, or the light of its city, lies on the picture. */
    private fun onPicture(it: HomeFrame.Item): Boolean {
        val glow = NIGHT.night!!.glow
        val cells = NIGHT.cellsOf(it.frameKey ?: it.key)!!.toTypedArray()
        val behind = it.key.startsWith(glow.behind) &&
            onPicture(glow.cells, it.x + HomeArt.middleOf(PIECES.getValue(it.key)) * it.z, it.z)
        return behind || onPicture(cells, it.x, it.z)
    }

    private fun onPicture(cells: Array<HomeArt.Cell>, x: Double, z: Double): Boolean {
        val c = HomeArt.pick(cells, Math.round(z * 1000).toInt())
        val s = z * 1000 / c.zc
        return x - c.ox * s < 480 && x + (c.w - c.ox) * s > 0
    }

    private companion object {
        /** The items a frame has of its own, always there, and those listed by their rows. */
        val OTHERS = setOf("ground", "marks", "rider", "land", "cityGround")
        const val DRAWN = "src/main/res/drawable-nodpi"
        const val GLOW = "city-glow"
        val RIDER = Regex("pic_home_rider_([a-z]+)\\.webp")
        val LAYER = Regex("@drawable/([a-z0-9_]+)")
        val PIECES = HomeSpec.shipped.pieces.associateBy { it.key }
        val DAY = table("pic_home_art")
        val NIGHT = table("pic_home_art_night")

        fun table(name: String) = HomeArt.parse(File("src/main/res/raw/$name.json").readText())

        fun size(file: File): Pair<Int, Int> = LosslessWebp.sizeOf(file)
    }
}
