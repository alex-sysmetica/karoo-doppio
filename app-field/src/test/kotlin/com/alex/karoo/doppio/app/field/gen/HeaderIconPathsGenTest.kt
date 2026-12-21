package com.alex.karoo.doppio.app.field.gen

import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.HeaderIconIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.IconOrigin
import com.alex.karoo.doppio.app.field.IconPaint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rows the part `icons` generates into HeaderIconPaths.kt (KE-141), and the table a field is
 * painted with: Header's drawings first, then Baseline's, then the plain ones.
 */
class HeaderIconPathsGenTest {
    /** One flat path: absolute moves, lines and cubics, every subpath closed. */
    private val flat = Regex("""^M[-0-9.,]+(?:[MLC][-0-9.,]+|Z)*Z$""")

    @Test
    fun everyHeaderDrawingHasOnePathAndNoOtherIdHasOne() {
        assertEquals(50, HeaderIconsGen.all.size)
        for (icon in HeaderIconsGen.all) {
            val path = checkNotNull(HeaderIconPathsGen.of(icon.id)) { icon.id.value }
            assertTrue(icon.id.value, flat.matches(path.d))
            assertTrue(icon.id.value, icon.id.value.startsWith("header_"))
        }
        assertNull(HeaderIconPathsGen.of(IconIds.SP_TR_MAX_SPEED))
        assertNull(HeaderIconPathsGen.of(IconId("")))
    }

    @Test
    fun aLegendIsEvenOddAsExportedAndAZonesIconNonZero() {
        for (icon in HeaderIconsGen.all) {
            val path = checkNotNull(HeaderIconPathsGen.of(icon.id))
            val zone = icon.id in listOf(HeaderIconIds.ZONE_HEART, HeaderIconIds.ZONE_BOLT)
            assertEquals(icon.id.value, IconPaint.Fill(evenOdd = !zone), path.paint)
        }
    }

    /**
     * The last-lap check, the arrows and the average bar of a lap icon start on one line: the top
     * of the first mark right of the shape is the same in every lap group.
     */
    @Test
    fun theLastLapCheckStartsOnTheLineOfTheArrowsAndTheAverageBar() {
        val groups = HeaderIconsGen.all.filter { it.check } + listOf(
            IconIds.LS_BADGE_AVG_SPEED, IconIds.LS_BADGE_MAX_SPEED, IconIds.LS_TOP_MAX_HEART,
        ).map { checkNotNull(HeaderIconsGen.of(it)) }
        assertEquals(9 + 3, groups.size)
        for (icon in groups) {
            val d = checkNotNull(HeaderIconPathsGen.of(icon.id)).d
            // The marks are the straight subpaths that reach into the legend's last 13 units.
            val tops = d.split("Z").filter { it.isNotEmpty() && 'C' !in it }
                .map { sub -> Regex("[-0-9.]+,[-0-9.]+").findAll(sub).map { it.value.split(",") } }
                .filter { points -> points.all { it[0].toDouble() > icon.width - 15 } }
                .map { points -> points.minOf { it[1].toDouble() } }
            assertEquals(icon.id.value, 5.112, tops.min(), 1e-9)
        }
    }

    @Test
    fun aHeaderDrawingKeepsTheOriginOfItsTwin() {
        val twin = checkNotNull(HeaderIconsGen.of(IconIds.SP_TRC_MAX_BOLT))
        assertEquals(IconOrigin.KAROO, HeaderIconPathsGen.of(twin.id)?.origin)
        assertEquals(IconOrigin.OWN, HeaderIconPathsGen.of(HeaderIconIds.ZONE_HEART)?.origin)
        assertEquals(IconOrigin.KAROO, HeaderIconPathsGen.of(HeaderIconIds.ZONE_BOLT)?.origin)
    }

    @Test
    fun theFieldsTableAnswersHeadersDrawingsThenThePlainOnes() {
        val twin = checkNotNull(HeaderIconsGen.of(IconIds.LS_BADGE_AVG_SPEED))
        assertSame(HeaderIconPathsGen.of(twin.id), FieldIconPaths.of(twin.id))
        assertSame(IconPathsGen.of(IconIds.SPEED), FieldIconPaths.of(IconIds.SPEED))
        assertNull(FieldIconPaths.of(IconIds.LS_BADGE_AVG_SPEED))
        assertNull(FieldIconPaths.of(IconId("")))
    }
}
