package com.alex.karoo.doppio.app.core.field.gen

import com.alex.karoo.doppio.app.core.field.InkBox
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ids of IconIds.kt and the ink of IconInk.kt, both written by the part `icons`. */
class IconInkGenTest {
    /** Every constant of IconIds. A value class constant is a static String field on the JVM. */
    private val ids: List<IconId> = IconIds::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        .map { field ->
            field.isAccessible = true
            IconId(field.get(null) as String)
        }

    /** The ids with a drawing: every id but the choice ids. */
    private val drawings: List<IconId> = ids.filter { IconChoicesGen.of(it) == null }

    @Test
    fun iconIdsHoldNinetyEightDrawingsAndSixteenChoiceIds() {
        assertEquals(114, ids.size)
        assertEquals(114, ids.toSet().size)
        assertEquals(98, drawings.size)
        assertTrue(IconIds.DP_GLYPH in drawings)
    }

    @Test
    fun theGlyphHasTheInkOfItsDrawing() {
        assertEquals(InkBox(7.25, 30.25), IconInkGen.of(IconIds.DP_GLYPH))
    }

    @Test
    fun everyDrawingHasInkThatAMarkTakesUpToTwoAboveAndOneBelowTheBox() {
        for (id in drawings) {
            val ink = IconInkGen.of(id)
            assertNotNull(id.value, ink)
            assertTrue(id.value, ink!!.top >= -2.0 && ink.top < ink.bottom && ink.bottom <= 39.0)
        }
        assertEquals(InkBox(-2.0, 39.0), IconInkGen.of(IconIds.LS_BADGE_AVG_SPEED))
    }

    @Test
    fun aChoiceIdAndAnUnknownIdHaveNoInk() {
        assertNull(IconInkGen.of(IconIds.MAX_SPEED))
        assertNull(IconInkGen.of(IconIds.LAP_AVG_POWER))
        assertNull(IconInkGen.of(IconId("")))
    }
}
