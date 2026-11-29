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

    @Test
    fun iconIdsHoldsTheEighteenDrawingsGearAndDoppio() {
        assertEquals(20, ids.size)
        assertEquals(20, ids.toSet().size)
        assertTrue(IconIds.GEAR in ids)
        assertTrue(IconIds.DOPPIO in ids)
    }

    @Test
    fun gearHasTheStandInsInk() {
        assertEquals(InkBox(4.0, 34.0), IconInkGen.of(IconIds.GEAR))
    }

    @Test
    fun everyIdHasInkInsideTheBox() {
        for (id in ids) {
            val ink = IconInkGen.of(id)
            assertNotNull(id.value, ink)
            assertTrue(id.value, ink!!.top >= 0.0 && ink.bottom <= 38.0 && ink.top < ink.bottom)
        }
    }

    @Test
    fun anUnknownIdHasNoInk() {
        assertNull(IconInkGen.of(IconId("")))
    }
}
