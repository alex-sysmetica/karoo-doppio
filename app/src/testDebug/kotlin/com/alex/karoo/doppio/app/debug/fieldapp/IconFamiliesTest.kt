package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.OverlapFamily
import com.alex.karoo.doppio.app.field.gen.IconAnatomyGen
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconFamiliesTest {
    /** Every constant of IconIds. A value class constant is a static String field on the JVM. */
    private val ids: List<IconId> = IconIds::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        .map { field ->
            field.isAccessible = true
            IconId(field.get(null) as String)
        }

    /** The ids with a drawing. */
    private val drawings: List<IconId> = ids.filter { IconPathsGen.of(it) != null }

    @Test
    fun everyDrawingStandsInExactlyOneFamily() {
        assertEquals(98, drawings.size)
        assertEquals(98, IconFamilies.ids.size)
        assertEquals(IconFamilies.ids.size, IconFamilies.ids.toSet().size)
        assertEquals(drawings.toSet(), IconFamilies.ids.toSet())
        assertEquals(IconAnatomyGen.ids.toSet(), IconFamilies.ids.toSet())
    }

    @Test
    fun twelveFamiliesInThePickersOrder() {
        assertEquals(
            listOf(
                "Speed", "Power", "Heart rate", "Cadence", "Elevation", "Climb",
                "Distance and places", "Time", "Sun", "Battery", "Workout and lap number",
                "Placeholder and wind",
            ),
            IconFamily.entries.map { it.title },
        )
        assertEquals(
            listOf(10, 15, 11, 10, 5, 15, 6, 12, 6, 3, 3, 2),
            IconFamily.entries.map { it.ids.size },
        )
    }

    @Test
    fun eachFamilyStartsWithItsPlainDrawing() {
        val firsts = IconFamily.entries.map { it.ids.first() }
        assertEquals(
            listOf(
                IconIds.SPEED, IconIds.BOLT, IconIds.HR_HEART, IconIds.CD_CRANK,
                IconIds.SG_ELEV_SEA, IconIds.CL_GRADE, IconIds.NV_DISTANCE, IconIds.TIMER,
                IconIds.NV_SUNRISE, IconIds.BT_BAT_LEVEL, IconIds.WK_IV_BARS, IconIds.DP_GLYPH,
            ),
            firsts,
        )
    }

    @Test
    fun theNewestDrawingsSitBesideTheirSiblings() {
        val climb = IconFamily.CLIMB.ids
        assertEquals(climb.indexOf(IconIds.TT_ASCENT_REM) + 1, climb.indexOf(IconIds.TT_ASCENT_POI))
        assertEquals(
            climb.indexOf(IconIds.TT_DESCENT_REM) + 1,
            climb.indexOf(IconIds.TT_DESCENT_POI),
        )
        val time = IconFamily.TIME.ids
        assertEquals(time.indexOf(IconIds.NV_CLOCK) + 1, time.indexOf(IconIds.NV_MTN_CLOCK))
        assertEquals(IconFamily.CLIMB, IconFamilies.of(IconIds.TT_DESCENT_REM))
        assertEquals(IconFamily.TIME, IconFamilies.of(IconIds.NV_MTN_CLOCK))
    }

    @Test
    fun theIconsAreNumberedOneToNinetyEightInPageOrder() {
        assertEquals((1..98).toList(), IconFamilies.ids.map { IconFamilies.number(it) })
        assertEquals(1, IconFamilies.number(IconIds.SPEED))
        assertEquals(11, IconFamilies.number(IconIds.BOLT))
        assertEquals(98, IconFamilies.number(IconIds.WIND))
    }

    @Test
    fun anIdOffThePageHasNoFamilyAndNoNumber() {
        assertNull(IconFamilies.of(IconIds.MAX_SPEED))
        assertNull(IconFamilies.of(IconId("")))
        val failed = runCatching { IconFamilies.number(IconIds.MAX_SPEED) }.exceptionOrNull()
        assertTrue(failed is IllegalArgumentException)
    }

    @Test
    fun onlyTheDistanceFamilyIsDrawnOnOneBoxInTheTablesOrder() {
        assertEquals(
            listOf(IconFamily.DISTANCE),
            IconFamily.entries.filter { it.overlap != null },
        )
        val group = IconAnatomyGen.overlaps.single { it.family == OverlapFamily.DISTANCE }
        assertEquals(IconFamily.DISTANCE.ids, group.icons.map { it.id })
    }
}
