package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.model.HomeRider
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.NightGeometry
import java.io.File
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The files of the app's pictures, `pic_<name>`. */
class PictureFilesTest {
    private val pictures = File("src/main/res").listFiles().orEmpty()
        .filter { it.name.startsWith("drawable") }
        .flatMap { it.listFiles().orEmpty().asList() }
        .filter { it.name.startsWith("pic_") }

    /** The same pixels as PNG, at a bit over half the size. */
    @Test
    fun everyPictureIsLosslessWebp() {
        assertTrue("the pictures are found", pictures.size > 100)
        assertEquals(emptyList<String>(), pictures.filterNot(LosslessWebp::isOne).map { it.name })
    }

    /**
     * A missing one would show its day picture, a white one on a dark page. Not the pictures of
     * Light or dark app?: each shows the light it stands for, whatever the page wears.
     */
    @Test
    fun everyPictureHasItsNight() {
        val names = pictures.map { it.nameWithoutExtension }.toSet()
        val day = names.filterNot { name ->
            NIGHT in name || AS_THEY_ARE.any(name::startsWith)
        }
        assertTrue("the day's pictures are found", day.size > 80)
        assertEquals(emptyList<String>(), day.filter { it + NIGHT !in names }.sorted())
    }

    /**
     * A picture keeps its place on the page when the night falls. The pages of the Home ride are no
     * pictures but sheets of pieces, and the night's pieces take more room.
     */
    @Test
    fun aNightPictureIsAsLargeAsTheDays() {
        val byName = pictures.associateBy { it.nameWithoutExtension }
        val sheet = Regex("pic_home_(world|pack)_.*")
        val other = byName.filterKeys { it.endsWith(NIGHT) && !sheet.matches(it) }
            .mapNotNull { (name, night) ->
                val day = byName[name.removeSuffix(NIGHT)] ?: return@mapNotNull null
                val (w, h) = LosslessWebp.sizeOf(night)
                if (w to h == LosslessWebp.sizeOf(day)) null else "$name is $w x $h"
            }
        assertEquals(emptyList<String>(), other)
    }

    /**
     * The table of the pictures of Light or dark app? against its two sheets, the riders of the
     * setting and the colours a rider can pick: [LookStills] cuts them by it, and one that does not
     * fit would leave a card without its picture.
     */
    @Test
    fun thePicturesOfLightAndDarkHaveEveryRider() {
        val table = LookRiders.parse(File("src/main/res/raw/pic_look_riders.json").readText())
        val looks = listOf(PictureIds.LOOK_AUTO, PictureIds.LOOK_LIGHT, PictureIds.LOOK_DARK)
        assertEquals(looks.map { it.value }, table.rows.map { it.id })
        assertEquals(HomeRider.entries.map { it.id }, table.riders)
        val cell = table.cell
        val size = NightGeometry.PICTURE_W.toInt() to NightGeometry.PICTURE_H.toInt()
        assertEquals("drawn at its own size", size, cell.w to cell.h)
        val jersey = table.jersey
        assertTrue("the jersey is in its cell", jersey.x >= 0 && jersey.x + jersey.w <= cell.w)
        assertTrue("the jersey is in its cell", jersey.y >= 0 && jersey.y + jersey.h <= cell.h)
        val (cols, rows) = table.riders.size to table.rows.size
        assertEquals(cols * cell.w to rows * cell.h, sizeOf(LookRiders.NAME))
        assertEquals(cols * jersey.w to rows * jersey.h, sizeOf(LookRiders.JERSEYS))
        // Automatic's rider rides by day, as the one of Light does.
        val light = listOf(riders(""), riders(""), riders(NIGHT))
        for ((row, home) in table.rows.zip(light)) for (colour in offered) {
            val tones = row.tones.getValue(colour.id.value).toList()
            assertEquals("${row.id} $colour", home.tones(colour.id.value)?.toList(), tones)
        }
    }

    /** [WelcomeFloat] places a prop by its middle: an odd side would put it off by half a pixel. */
    @Test
    fun theWelcomePropsHaveEvenSides() {
        for (prop in WelcomeFloat.PROPS) for (look in listOf("", NIGHT)) {
            val name = "pic_welcome_${prop.name}$look"
            val (w, h) = LosslessWebp.sizeOf(pictures.single { it.nameWithoutExtension == name })
            assertTrue("$name is $w x $h", w % 2 == 0 && h % 2 == 0)
        }
    }

    /**
     * The table of the riders on Home (KE-204) against their pictures, the setting's riders and the
     * colours a rider can pick, by day and at night: [HomeRide] and [HomeStills] cut the pictures
     * by it, and one that does not fit would leave Home without a rider.
     */
    @Test
    fun theRidersOfHomeFitTheirPictures() {
        for (look in listOf("", NIGHT)) {
            val table = riders(look)
            val raw = File("src/main/res/raw/pic_home_art$look.json")
            val art = HomeArt.parse(raw.readText()).rider
            val cell = table.cell
            val jersey = table.jersey
            assertEquals(HomeRider.entries.map { it.id }, table.riders.map { it.id })
            assertEquals(listOf(art.x, art.y, art.w, art.h), listOf(cell.x, cell.y, cell.w, cell.h))
            assertTrue("the jersey is in its cell", jersey.x >= 0 && jersey.x + jersey.w <= cell.w)
            assertTrue("the jersey is in its cell", jersey.y >= 0 && jersey.y + jersey.h <= cell.h)
            val rows = (art.frames + art.cols - 1) / art.cols
            for (rider in table.riders) {
                val bodies = sizeOf(rider.bodies + look)
                assertEquals(rider.id, art.cols * cell.w to rows * cell.h, bodies)
                val jerseys = sizeOf(rider.jerseys + look)
                assertEquals(rider.id, art.cols * jersey.w to rows * jersey.h, jerseys)
            }
            // Each rider's first frame, then the one of the card.
            val standing = table.riders.flatMap { listOf(it.still, it.card) }
            assertEquals(standing.indices.toList(), standing)
            assertEquals(standing.size * cell.w to cell.h, sizeOf(HomeRiders.NAME + look))
            assertEquals(standing.size * jersey.w to jersey.h, sizeOf(HomeRiders.JERSEYS + look))
            val (stillW, stillH) = sizeOf(HomeRiders.GROUND + look)
            assertTrue(cell.x + cell.w <= stillW && cell.y + cell.h <= stillH)
            val (cardW, cardH) = sizeOf(HomeRiders.CARD_GROUND + look)
            assertTrue(table.cardX + cell.w <= cardW && table.cardY + cell.h <= cardH)
        }
    }

    /**
     * By day a jersey is the colour the rider picked. At night it is a darker one of the same hue,
     * then the same in the shade, then its grain. Noir's is a dark grey by day, as its grain is
     * black, and a lighter one at night, or it would be gone.
     */
    @Test
    fun everyJerseyHasTheTonesOfItsColour() {
        for (colour in offered) {
            val id = colour.id.value
            val day = checkNotNull(riders("").tones(id)) { id }.toList()
            assertEquals("$id: one tone by day", 1, day.size)
            val night = checkNotNull(riders(NIGHT).tones(id)) { id }.toList()
            assertEquals(id, 3, night.size)
            assertEquals("$id: each darker than the last", night.sortedByDescending(::sum), night)
            if (colour.id == ColourIds.NOIR) {
                assertTrue("a dark grey", channels(day.first()).all { it in 0x20..0x38 })
                assertTrue("a lighter one", sum(night.first()) > sum(day.first()))
            } else {
                assertEquals(id, rgb(colour.light), day.first())
                assertTrue("$id is darker at night", sum(night.first()) < sum(day.first()))
                assertEquals("$id keeps its hue", strongest(day.first()), strongest(night.first()))
            }
        }
    }

    private fun channels(rgb: Int) = listOf(16, 8, 0).map { rgb shr it and 255 }
    private fun sum(rgb: Int) = channels(rgb).sum()
    private fun strongest(rgb: Int) = channels(rgb).let { it.indexOf(it.max()) }
    private fun rgb(hex: String): Int = hex.removePrefix("#").toInt(16)

    /** A pixel takes its red's share of the first tone, its green's of the second, and so on. */
    @Test
    fun aPixelMixesTheTonesByItsShares() {
        val matrix = RiderPen.mixed(intArrayOf(0x336699, 0x102030, 0x000000))
        fun mixed(vararg shares: Int) = (0..3).map { row ->
            (0..3).sumOf { matrix[row * 5 + it] * shares[it].toDouble() }.roundToInt()
        }
        assertEquals(listOf(0x33, 0x66, 0x99, 255), mixed(255, 0, 0, 255))
        assertEquals(listOf(0x10, 0x20, 0x30, 255), mixed(0, 255, 0, 255))
        assertEquals("the grain is black", listOf(0, 0, 0, 255), mixed(0, 0, 255, 255))
        assertEquals("outside the jersey", listOf(0, 0, 0, 255), mixed(0, 0, 0, 255))
        val one = RiderPen.mixed(intArrayOf(0x336699))
        assertEquals("one tone", 0f, one[1] + one[2] + one[6] + one[7] + one[11] + one[12], 0f)
    }

    /** Home's still has a rider's first frame where the ride draws it, a card its own frame. */
    @Test
    fun aRiderStandsInHomesStillAsOnTheRideAndOnACardAsItsOwn() {
        for (table in listOf(riders(""), riders(NIGHT))) {
            val gravel = checkNotNull(table.of(HomeRider.GRAVEL.id))
            val home = table.stand(gravel, onCard = false)
            assertEquals(listOf(2, 68, 73), listOf(home.column, home.x, home.y))
            val card = table.stand(gravel, onCard = true)
            assertEquals(listOf(3, 27, 22), listOf(card.column, card.x, card.y))
        }
    }

    private val offered = ColourTableGen.rows.filter { it.offered }

    private fun riders(look: String) =
        HomeRiders.parse(File("src/main/res/raw/pic_home_riders$look.json").readText())

    private fun sizeOf(name: String): Pair<Int, Int> =
        LosslessWebp.sizeOf(pictures.single { it.name == "pic_$name.webp" })

    private companion object {
        const val NIGHT = "_night"
        val AS_THEY_ARE = listOf("pic_whats_new_", "pic_look_")
    }
}
