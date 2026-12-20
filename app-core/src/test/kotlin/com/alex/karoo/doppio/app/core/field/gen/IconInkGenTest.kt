package com.alex.karoo.doppio.app.core.field.gen

import com.alex.karoo.doppio.app.core.field.InkBox
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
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

    /** The ids with a drawing of their own: the plain icons. */
    private val drawings: List<IconId> = ids.filter { IconInkGen.of(it) != null }

    @Test
    fun iconIdsHoldThePlainIconsTheMarkedOnesAndTheChoiceIds() {
        assertEquals(103, ids.size)
        assertEquals(103, ids.toSet().size)
        assertEquals(39, drawings.size)
        val marked = ids.filter { HeaderIconsGen.of(it) != null }
        assertEquals(48, marked.size)
        assertEquals(16, ids.count { IconChoicesGen.of(it) != null })
        assertTrue(marked.none { it in drawings || IconChoicesGen.of(it) != null })
        assertTrue(IconIds.DP_GLYPH in drawings)
    }

    @Test
    fun theGlyphHasTheInkOfItsDrawing() {
        assertEquals(InkBox(7.25, 30.25), IconInkGen.of(IconIds.DP_GLYPH))
    }

    @Test
    fun aPlainDrawingStaysInItsBoxAndIsAllShape() {
        for (id in drawings) {
            val ink = IconInkGen.of(id)!!
            assertTrue(id.value, ink.top >= 0.0 && ink.top < ink.bottom && ink.bottom <= 38.0)
            assertEquals(id.value, ink, IconInkGen.shapeOf(id))
        }
    }

    @Test
    fun aMarkedIconAChoiceIdAndAnUnknownIdHaveNoInk() {
        assertNull(IconInkGen.of(IconIds.LS_BADGE_AVG_SPEED))
        assertNull(IconInkGen.of(IconIds.MAX_SPEED))
        assertNull(IconInkGen.of(IconIds.LAP_AVG_POWER))
        assertNull(IconInkGen.of(IconId("")))
    }
}
