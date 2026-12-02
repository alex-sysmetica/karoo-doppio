package com.alex.karoo.doppio.app.field.gen

import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.IconOrigin
import com.alex.karoo.doppio.app.field.IconPaint
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rows the part `icons` generates into IconPaths.kt. */
class IconPathsGenTest {
    /** Every constant of IconIds. A value class constant is a static String field on the JVM. */
    private val ids: List<IconId> = IconIds::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        .map { field ->
            field.isAccessible = true
            IconId(field.get(null) as String)
        }

    /** One flat path: absolute moves, lines and cubics, every subpath closed. */
    private val flat = Regex("""^M[-0-9.,]+(?:[MLC][-0-9.,]+|Z)*Z$""")

    @Test
    fun everyDrawingHasAPathAndNoChoiceIdHasOne() {
        assertEquals(98, ids.count { IconPathsGen.of(it) != null })
        for (id in ids) {
            assertEquals(id.value, IconChoicesGen.of(id) == null, IconPathsGen.of(id) != null)
        }
    }

    @Test
    fun theGlyphHasItsOwnPath() {
        val glyph = IconPathsGen.of(IconIds.DP_GLYPH)
        assertNotNull(glyph)
        assertEquals(IconOrigin.OWN, glyph!!.origin)
    }

    @Test
    fun anUnknownIdHasNoPath() {
        assertNull(IconPathsGen.of(IconId("")))
    }

    @Test
    fun everyPathIsOneNonZeroFillOfMovesLinesAndCubics() {
        for (id in ids) {
            val path = IconPathsGen.of(id) ?: continue
            assertEquals(id.value, IconPaint.Fill(evenOdd = false), path.paint)
            assertTrue(id.value, flat.matches(path.d))
        }
    }

    @Test
    fun theKaroosShapesAndDoppiosOwnAreMarked() {
        val karoo = listOf(IconIds.BOLT, IconIds.SPEED, IconIds.TIMER, IconIds.CD_CRANK)
        val own = listOf(IconIds.WIND, IconIds.NV_ROUTE_PIN, IconIds.NV_SUNSET, IconIds.HR_HEART)
        for (id in karoo) assertEquals(id.value, IconOrigin.KAROO, IconPathsGen.of(id)!!.origin)
        for (id in own) assertEquals(id.value, IconOrigin.OWN, IconPathsGen.of(id)!!.origin)
    }
}
