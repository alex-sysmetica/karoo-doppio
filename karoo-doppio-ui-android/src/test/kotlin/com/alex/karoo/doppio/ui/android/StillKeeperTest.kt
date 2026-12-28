package com.alex.karoo.doppio.ui.android

import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.PictureRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which stills are kept, and when one is made or looked for again. */
class StillKeeperTest {
    private val keeper = StillKeeper<String>()
    private val asked = mutableListOf<String>()

    /** The still of [picture], made from parts, or [files] alone. */
    private fun still(
        picture: PictureRef,
        makes: Boolean = true,
        files: Boolean = false,
        alone: Boolean = false,
        found: String? = null,
        look: String? = null,
    ): String? {
        val make: () -> String? = {
            asked += "make ${picture.version} ${picture.tint?.name}"
            "${picture.version} in ${picture.tint?.name}".takeIf { makes }
        }
        return keeper.get(Asked(picture, look), alone, make.takeUnless { files }) {
            asked += "find ${picture.name}"
            found
        }
    }

    @Test
    fun everyVersionOnAPageIsKept() {
        repeat(3) {
            assertEquals("road in forest", still(ROAD))
            assertEquals("gravel in forest", still(GRAVEL))
        }
        assertEquals(listOf("make road forest", "make gravel forest"), asked)
    }

    @Test
    fun aNewColourTakesThePlaceOfTheOldInItsVersionAlone() {
        still(ROAD)
        still(GRAVEL)
        assertEquals("road in honey", still(ROAD.copy(tint = ColourRef("honey"))))
        still(GRAVEL)
        still(ROAD)
        assertEquals(
            listOf(
                "make road forest", "make gravel forest", "make road honey", "make road forest",
            ),
            asked,
        )
    }

    /** When the night falls the page is drawn again, and by day once more in the morning. */
    @Test
    fun anotherLookTakesThePlaceOfTheOldInEveryVersion() {
        still(ROAD)
        still(GRAVEL)
        repeat(2) {
            still(ROAD, look = "night")
            still(GRAVEL, look = "night")
        }
        still(ROAD)
        assertEquals(
            listOf(
                "make road forest", "make gravel forest", "make road forest", "make gravel forest",
                "make road forest",
            ),
            asked,
        )
    }

    /** As Home's: its page shows one rider at a time, so the one before is let go. */
    @Test
    fun ofAPictureAloneOnItsPageTheLastVersionIsKept() {
        for (picture in listOf(ROAD, ROAD, GRAVEL, GRAVEL, ROAD)) still(picture, alone = true)
        assertEquals(listOf("make road forest", "make gravel forest", "make road forest"), asked)
    }

    @Test
    fun aStillThatCouldNotBeMadeIsTriedAgain() {
        assertEquals("the file", still(ROAD, makes = false, found = "the file"))
        assertEquals("road in forest", still(ROAD))
        assertEquals("road in forest", still(ROAD))
        assertEquals(listOf("make road forest", "find card", "make road forest"), asked)
    }

    /** A picture of files alone: a file that is not there will not be there next time either. */
    @Test
    fun aFileIsLookedForOnce() {
        assertNull(still(ROAD, files = true))
        assertNull(still(ROAD, files = true))
        assertEquals(listOf("find card"), asked)
    }

    private companion object {
        val ROAD = PictureRef("card", ColourRef("forest"), "road")
        val GRAVEL = PictureRef("card", ColourRef("forest"), "gravel")
    }
}
