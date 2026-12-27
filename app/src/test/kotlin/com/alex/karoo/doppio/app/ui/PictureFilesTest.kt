package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.NightGeometry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The files of the app's pictures, `pic_<name>`. */
class PictureFilesTest {
    private val pictures = File("src/main/res").listFiles().orEmpty()
        .filter { it.name.startsWith("drawable") }
        .flatMap { it.listFiles().orEmpty().asList() }
        .filter { it.name.startsWith("pic_") }

    /** Home's still at night is two layers: the scene, and the rider in one colour. */
    private val layered = pictures.filter { it.extension == "xml" }
    private val drawn = pictures - layered.toSet()

    /** The same pixels as PNG, at a bit over half the size. */
    @Test
    fun everyPictureIsLosslessWebp() {
        assertTrue("the pictures are found", drawn.size > 100)
        assertEquals(emptyList<String>(), drawn.filterNot(LosslessWebp::isOne).map { it.name })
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
        val byName = drawn.associateBy { it.nameWithoutExtension }
        val sheet = Regex("pic_home_(world|pack)_.*")
        val other = byName.filterKeys { it.endsWith(NIGHT) && !sheet.matches(it) }
            .mapNotNull { (name, night) ->
                val day = byName[name.removeSuffix(NIGHT)] ?: return@mapNotNull null
                val (w, h) = LosslessWebp.sizeOf(night)
                if (w to h == LosslessWebp.sizeOf(day)) null else "$name is $w x $h"
            }
        assertEquals(emptyList<String>(), other)
    }

    /** Light or dark app? has its three pictures in each rider colour, at the size it draws. */
    @Test
    fun thePicturesOfLightAndDarkAreThereInEveryColour() {
        val byName = drawn.associateBy { it.nameWithoutExtension }
        val size = NightGeometry.PICTURE_W.toInt() to NightGeometry.PICTURE_H.toInt()
        val pictures = listOf(PictureIds.LOOK_AUTO, PictureIds.LOOK_LIGHT, PictureIds.LOOK_DARK)
        for (picture in pictures) for (colour in ColourTableGen.rows.filter { it.offered }) {
            val name = "pic_${picture.value}_${colour.id.value}"
            assertEquals(name, size, byName[name]?.let(LosslessWebp::sizeOf))
        }
    }

    @Test
    fun everyLayerIsAPicture() {
        val names = drawn.map { it.nameWithoutExtension }.toSet()
        for (file in layered) {
            val layers = Regex("""@drawable/(\w+)""").findAll(file.readText())
                .map { it.groupValues[1] }.toList()
            assertTrue("${file.name} has layers", layers.isNotEmpty())
            assertEquals(file.name, emptyList<String>(), layers.filter { it !in names })
        }
    }

    /** [WelcomeFloat] places a prop by its middle: an odd side would put it off by half a pixel. */
    @Test
    fun theWelcomePropsHaveEvenSides() {
        for (prop in WelcomeFloat.PROPS) for (look in listOf("", NIGHT)) {
            val name = "pic_welcome_${prop.name}$look"
            val (w, h) = LosslessWebp.sizeOf(drawn.single { it.nameWithoutExtension == name })
            assertTrue("$name is $w x $h", w % 2 == 0 && h % 2 == 0)
        }
    }

    private companion object {
        const val NIGHT = "_night"
        val AS_THEY_ARE = listOf("pic_whats_new_", "pic_look_")
    }
}
