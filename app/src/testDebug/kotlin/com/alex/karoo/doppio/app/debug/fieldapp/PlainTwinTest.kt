package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlainTwinTest {
    @Test
    fun theFourMainFamiliesStandOnTheirPlainDrawing() {
        assertEquals(IconIds.SPEED, PlainTwin.of(IconIds.SP_TR_MAX_SPEED))
        assertEquals(IconIds.SPEED, PlainTwin.of(IconIds.LS_PAST_CHECK_SPEED))
        assertEquals(IconIds.BOLT, PlainTwin.of(IconIds.WK_TGT_MOD_14_TR_BOLT))
        assertEquals(IconIds.HR_HEART, PlainTwin.of(IconIds.LS_TOP_MAX_HEART))
        assertEquals(IconIds.CD_CRANK, PlainTwin.of(IconIds.LS_LAST_CADENCE))
    }

    @Test
    fun aPlainDrawingHasNoTwinBehindItself() {
        PlainTwin.PLAIN.forEach { assertNull(it.value, PlainTwin.of(it)) }
        assertNull(PlainTwin.of(IconIds.NV_CLOCK))
        assertNull(PlainTwin.of(IconIds.CL_GRADE))
    }

    @Test
    fun theLapNumberWindAndWkgStandOnNothing() {
        assertNull(PlainTwin.of(IconIds.LS_NO_HASH))
        assertNull(PlainTwin.of(IconIds.WIND))
        assertNull(PlainTwin.of(IconIds.DP_GLYPH))
        assertNull(PlainTwin.of(IconIds.SG_WKG))
        assertNull(PlainTwin.of(IconIds.LS_LAST_WKG_WEIGHT))
        assertNull(PlainTwin.of(IconIds.NV_SUNSET))
        assertNull(PlainTwin.of(IconIds.TT_DESCENT_REM))
        assertNull(PlainTwin.of(IconIds.NV_MTN_CLOCK))
    }

    @Test
    fun ascentsVamsWatchesAndRoutesStandOnTheirShape() {
        assertEquals(IconIds.LS_ASCENT, PlainTwin.of(IconIds.TT_ASCENT_REM))
        assertEquals(IconIds.LS_ASCENT, PlainTwin.of(IconIds.TT_ASCENT_POI))
        assertEquals(IconIds.LS_ASCENT, PlainTwin.of(IconIds.LS_LAST_ASCENT))
        assertEquals(IconIds.SPEED, PlainTwin.of(IconIds.CL_VAM_NEEDLE))
        assertEquals(IconIds.SPEED, PlainTwin.of(IconIds.LS_BADGE_VAM))
        assertEquals(IconIds.SPEED, PlainTwin.of(IconIds.CL_BADGE_AVG_SPEED))
        assertEquals(IconIds.TIMER, PlainTwin.of(IconIds.NV_TSUN_ARR_TR))
        assertEquals(IconIds.TIMER, PlainTwin.of(IconIds.BT_LEFT_WATCH))
        assertEquals(IconIds.TIMER, PlainTwin.of(IconIds.WK_WATCH_WEDGE))
        assertEquals(IconIds.NV_DISTANCE, PlainTwin.of(IconIds.TT_ROUTE_SUMMIT))
        assertEquals(IconIds.NV_DISTANCE, PlainTwin.of(IconIds.LS_LAST_DISTANCE))
    }

    @Test
    fun everyTwinIsAPlainDrawingWithoutMarks() {
        val twins = IconFamilies.icons.mapNotNull { PlainTwin.of(it) }
        assertEquals(55, twins.size)
        assertEquals(PlainTwin.PLAIN.toSet(), twins.toSet())
        PlainTwin.PLAIN.forEach { plain ->
            assertTrue(plain.value, plain in IconFamilies.icons)
            assertTrue(plain.value, LegendMarks.kinds(plain).isEmpty())
        }
    }
}
