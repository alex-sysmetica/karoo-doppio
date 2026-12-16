package com.alex.karoo.doppio.app.ui

import java.io.DataInputStream
import java.io.File
import kotlin.math.abs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Home ride as the app ships it: `raw/pic_home_manifest.json` and its atlases. The world's rows
 * repeat together, each loop its speed × the road's speed × one period; at the road's start only
 * today's still shows.
 */
class HomeManifestTest {

    private val root = Json.parseToJsonElement(File(RAW, "pic_home_manifest.json").readText())
        .jsonObject
    private val scene = RideScene.parse(File(RAW, "pic_home_manifest.json").readText())

    @Test
    fun itIsVersion3AtTheRideSpeeds() {
        assertEquals(3, root.int("version"))
        assertEquals(200, root.int("road"))
        assertEquals(80, root.int("rpm"))
        assertEquals(480, scene.width)
        assertEquals(250, scene.height)
    }

    @Test
    fun everyCellLiesInsideItsAtlas() {
        val sizes = scene.layers.map { it.atlas }.distinct().associateWith { atlas ->
            val png = File(DRAWABLES, "pic_home_$atlas.png")
            assertTrue("$png", png.isFile)
            pngSize(png)
        }
        for (layer in scene.layers) {
            val (w, h) = sizes.getValue(layer.atlas)
            for (sprite in layer.sprites) {
                for (cell in sprite.anim?.cells ?: listOf(sprite)) {
                    assertTrue(
                        "${layer.name}: ${cell.atlasX},${cell.atlasY} " +
                            "${cell.w}x${cell.h} in ${w}x$h",
                        cell.atlasX >= 0 && cell.atlasY >= 0 &&
                            cell.atlasX + cell.w <= w && cell.atlasY + cell.h <= h,
                    )
                }
            }
        }
    }

    @Test
    fun theTiedRowsRepeatTogether() {
        val period = root.getValue("period").jsonPrimitive.double
        for (layer in scene.layers.filter { it.name != "marks" }) {
            val loops = if (layer.name in TURNS) LOOPS else 1
            val length = abs(layer.speed) * 200 * period * loops
            assertEquals(layer.name, length, layer.length.toDouble(), 1e-6)
        }
    }

    @Test
    fun atTheStartOnlyTodaysStillShows() {
        val inView = scene.layers.filter { it.name != "hills" && it.name != "marks" }
            .associate { layer ->
                val seen = mutableListOf<Int>()
                layer.eachInView(0.0, scene.width) { sprite, x ->
                    // A clear border pixel may sit at the edge.
                    if (x + 1 < scene.width) seen += x.toInt()
                }
                layer.name to seen
            }
            .filterValues { it.isNotEmpty() }
        assertEquals(
            mapOf(
                "trees" to listOf(19, 157, 237, 351, 439),
                "yard" to listOf(217, 431),
                "town" to listOf(243),
                "roadside" to listOf(124, 363),
            ),
            inView.mapValues { (_, xs) -> xs.sorted() },
        )
    }

    @Test
    fun noSpriteCrossesItsLoopsSeam() {
        for (layer in scene.layers.filter { it.cut == null }) {
            for (sprite in layer.sprites) {
                assertTrue(
                    "${layer.name} at ${sprite.x}",
                    sprite.x >= 0 && sprite.x + sprite.w <= layer.length,
                )
            }
        }
    }

    @Test
    fun theSkyFliesBirdsOnTheirWingsTheHelicopterAgainstTheRider() {
        val flights = scene.layers.filter { it.name.startsWith("bird") }
        assertEquals(setOf("sky"), flights.map { it.atlas }.toSet())
        // Birds and planes fly the rider's way (moving right: a negative speed); the helicopter
        // flies against the rider.
        assertTrue("one against the rider", flights.count { it.speed > 0 } >= 1)
        assertTrue("most the rider's way", flights.count { it.speed < 0 } > flights.size / 2)
        // Birds beat their wings and the helicopter turns its rotor; the planes fly still.
        val animated = flights.mapNotNull { it.sprites.single().anim }
        assertTrue("${animated.size} animated flights", animated.size >= 2)
        for (anim in animated) {
            assertEquals(3, anim.cells.size)
            assertEquals(
                listOf(0, 1, 2, 1),
                (0 until 4).map { anim.cells.indexOf(anim.cell(it / 8.0)) },
            )
        }
        assertTrue("a plane", flights.any { it.sprites.single().anim == null })
    }

    @Test
    fun rotorsTurnRoundAHubInsideThemAtATurbinesAMillsOrAWheelsPace() {
        val rotors = scene.layers.flatMap { it.sprites }.filter { it.spin != null }
        assertTrue("${rotors.size} rotors", rotors.size >= 10)
        for (sprite in rotors) {
            val spin = sprite.spin!!
            assertTrue(
                "pivot ${spin.pivotX},${spin.pivotY} in ${sprite.w}x${sprite.h}",
                spin.pivotX in 0..sprite.w && spin.pivotY in 0..sprite.h,
            )
            assertTrue("rate ${spin.rate}", spin.rate in setOf(20, 30, 60))
        }
    }

    private fun JsonObject.int(key: String): Int = getValue(key).jsonPrimitive.int

    /** A PNG's width and height, from its header. */
    private fun pngSize(file: File): Pair<Int, Int> = DataInputStream(file.inputStream()).use {
        it.skipBytes(16)
        it.readInt() to it.readInt()
    }

    private companion object {
        val RAW = File("src/main/res/raw")
        val DRAWABLES = File("src/main/res/drawable-nodpi")

        /**
         * Five loops: the cities take turns (two a loop), and so do the near row's buildings and
         * the cities' near pieces; the mountains, the cities' rows and their edge loop with them.
         * The far and middle rows too: their railway lines come in some loops only (KE-127).
         */
        const val LOOPS = 5
        val TURNS =
            setOf("hills", "cityrows-mid", "cityrows-front", "cityedge", "far", "mid", "near")
    }
}
