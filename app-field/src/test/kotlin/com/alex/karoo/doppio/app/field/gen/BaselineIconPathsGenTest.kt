package com.alex.karoo.doppio.app.field.gen

import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.BaselineIconIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.IconPaint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rows the part `icons` generates into BaselineIconPaths.kt (KE-145), and their place in the
 * table a field is painted with.
 */
class BaselineIconPathsGenTest {
    /** One flat path: absolute moves, lines and cubics, every subpath closed. */
    private val flat = Regex("""^M[-0-9.,]+(?:[MLC][-0-9.,]+|Z)*Z$""")

    @Test
    fun everyBaselineDrawingHasOneEvenOddPathAndNoOtherIdHasOne() {
        assertEquals(64, BaselineIconsGen.all.size)
        for (icon in BaselineIconsGen.all) {
            val path = checkNotNull(BaselineIconPathsGen.of(icon.id)) { icon.id.value }
            assertTrue(icon.id.value, flat.matches(path.d))
            assertEquals(icon.id.value, IconPaint.Fill(evenOdd = true), path.paint)
        }
        assertNull(BaselineIconPathsGen.of(IconIds.SP_TR_MAX_SPEED))
        assertNull(BaselineIconPathsGen.of(IconId("")))
    }

    /**
     * The ink of each row is its path's, and its marks end on one line: the arrows' tips, the
     * checks, the badges and a zone's bars 3.12 units right of the box, the average bar inside it.
     */
    @Test
    fun theMarksEndOnOneLineRightOfTheBox() {
        for (icon in BaselineIconsGen.all) {
            val name = icon.id.value
            val d = checkNotNull(BaselineIconPathsGen.of(icon.id)).d
            // The zone heart alone has curves, the plain heart's: they end on its outermost points.
            assertEquals("$name: a curve", icon.id == BaselineIconIds.ZONE_HEART, 'C' in d)
            val points = points(d)
            assertEquals(name, icon.ink.top, points.minOf { it.second }, 0.01)
            assertEquals(name, icon.ink.bottom, points.maxOf { it.second }, 0.01)
            val right = points.maxOf { it.first }
            if (name.startsWith("baseline_ac_avg_") || name.startsWith("baseline_tp_avg_")) {
                assertTrue("$name ends at $right", right < 38.0)
            } else {
                assertEquals(name, 41.121, right, 1e-9)
            }
        }
    }

    @Test
    fun aBaselineDrawingHasTheOriginOfHeadersTwinOfTheSameIcon() {
        for (drawing in BaselineIconsGen.all) {
            val icon = IconId(drawing.id.value.removePrefix("baseline_"))
            val header = HeaderIconsGen.of(icon)?.id ?: IconId("header_${icon.value}")
            val origin = checkNotNull(HeaderIconPathsGen.of(header)) { header.value }.origin
            assertEquals(icon.value, origin, BaselineIconPathsGen.of(drawing.id)?.origin)
        }
    }

    @Test
    fun theFieldsTableAnswersBaselinesDrawings() {
        val id = BaselineIconIds.LS_BADGE_AVG_SPEED
        assertSame(BaselineIconPathsGen.of(id), FieldIconPaths.of(id))
    }

    /** The points of [d]: its corners, and of a curve its end and the two that bend it. */
    private fun points(d: String): List<Pair<Double, Double>> =
        Regex("(-?[0-9.]+),(-?[0-9.]+)").findAll(d)
            .map { it.groupValues[1].toDouble() to it.groupValues[2].toDouble() }.toList()
}
