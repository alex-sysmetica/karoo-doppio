package com.alex.karoo.doppio.app.field.gen

import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.IconPaint
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun eighteenIconsHaveADrawing() {
        assertEquals(18, ids.count { IconPathsGen.of(it) != null })
    }

    @Test
    fun gearAndDoppioHaveNoPath() {
        assertNull(IconPathsGen.of(IconIds.GEAR))
        assertNull(IconPathsGen.of(IconIds.DOPPIO))
    }

    @Test
    fun anUnknownIdHasNoPath() {
        assertNull(IconPathsGen.of(IconId("")))
    }

    @Test
    fun everyPathIsOneLineOfSvgPathData() {
        for (id in ids) {
            val path = IconPathsGen.of(id) ?: continue
            assertTrue(id.value, path.d.startsWith("M"))
            assertFalse(id.value, path.d.contains('\n'))
        }
    }

    @Test
    fun aUnionPathIsAbsoluteWithAnMAtEverySubpath() {
        val unions = ids.filter { IconPathsGen.of(it)?.paint == IconPaint.Union }
        assertTrue(unions.isNotEmpty())
        for (id in unions) {
            val d = IconPathsGen.of(id)!!.d
            assertFalse(id.value, d.any { it in "mlhvcsqtaz" })
            assertFalse(id.value, Regex("Z\\s*[^M\\s]").containsMatchIn(d))
        }
    }

    @Test
    fun aStrokeHasAPositiveWidth() {
        for (id in ids) {
            val paint = IconPathsGen.of(id)?.paint
            if (paint is IconPaint.Stroke) assertTrue(id.value, paint.width > 0.0)
        }
    }
}
