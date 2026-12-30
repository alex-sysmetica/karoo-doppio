package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.ZoneFields
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.Why
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatePlanTest {
    private val context = FieldAppContext("en")
    private val catalogue = context.catalogue
    private val ctx = context.assemble(FieldAppState())
    private val slot = Slot(1)
    private val kept = catalogue.values.first { it.keepsLast && it.role == Role.BOTH }.id
    private val live = catalogue.values.first { !it.keepsLast && it.role == Role.BOTH }.id

    @Test
    fun dataStopsKeepsAKeptValueAndStopsALiveOne() {
        val stops = MainState.DATA_STOPS
        assertNull(StatePlan.mainReading(SlotPick(kept, null, mainState = stops), catalogue))
        val liveStops = SlotPick(live, null, mainState = stops)
        assertEquals(StatePlan.STOPPED, StatePlan.mainReading(liveStops, catalogue))
        val second = SecondState.DATA_STOPS
        assertNull(StatePlan.secondReading(SlotPick(live, kept, secondState = second), catalogue))
        val liveSecond = SlotPick(kept, live, secondState = second)
        assertEquals(StatePlan.STOPPED, StatePlan.secondReading(liveSecond, catalogue))
    }

    @Test
    fun theCaptionSaysWhatTheValueDoesWhenItsDataStops() {
        val searching = "data stops: Searching... "
        val zero = "data stops: 0 while the rider stands, else Searching... "
        assertTrue("data stops: keeps its last number " in StatePlan.caption(kept, ctx))
        assertTrue(searching in StatePlan.caption(ValueIds.HEART_RATE, ctx))
        assertTrue(zero in StatePlan.caption(ValueIds.SPEED, ctx))
        assertTrue(zero in StatePlan.caption(ValueIds.POWER, ctx))
        val warming = "before a number: -- while it warms up, else No Sensor"
        assertTrue(warming in StatePlan.caption(ValueIds.NORMALIZED_POWER, ctx))
    }

    @Test
    fun eachStateGivesItsReading() {
        val never = MainState.NEVER_HAD_ONE
        assertNull(StatePlan.mainReading(SlotPick(live, null), catalogue))
        assertEquals(
            Reading.Searching,
            StatePlan.mainReading(SlotPick(live, null, mainState = never), catalogue),
        )
        val cause = SlotPick(live, null, mainState = MainState.CAUSE, cause = Why.NO_ROUTE)
        assertEquals(Reading.NoData(Why.NO_ROUTE), StatePlan.mainReading(cause, catalogue))
        val none = SecondState.NEVER_HAD_ONE
        val pair = SlotPick(live, kept, secondState = none)
        assertEquals(Reading.Searching, StatePlan.secondReading(pair, catalogue))
        assertNull(StatePlan.secondReading(SlotPick(live, null, secondState = none), catalogue))
    }

    @Test
    fun liveIsTheSampleAndTheStatesComeFromTheAssembler() {
        val pick = SlotPick(live, kept)
        val sample = FieldAssembler.sample(slot, FieldConfig(live, kept), ctx)
        assertEquals(sample, StatePlan.content(slot, pick, ctx))
        val stopped = StatePlan.content(slot, pick.copy(mainState = MainState.DATA_STOPS), ctx)
        val config = FieldConfig(live, kept)
        val read = FieldAssembler.content(slot, config, StatePlan.STOPPED, Reading.Searching, ctx)
        stopped as FieldContent.Values
        read as FieldContent.Values
        assertEquals(read.main, stopped.main)
        assertEquals((sample as FieldContent.Values).second, stopped.second)
        val none = pick.copy(secondState = SecondState.NEVER_HAD_ONE)
        val missing = StatePlan.content(slot, none, ctx)
        assertTrue((missing as FieldContent.Values).second is Second.Missing)
        assertTrue(missing.main is MainText.Text)
    }

    /** Heart rate and Power (KE-206): a side without a number has no place in the zones either. */
    @Test
    fun aPairOfASpecialtyFieldIsDrawnAsThatField() {
        fun values(pick: SlotPick, special: Boolean = true) =
            StatePlan.content(slot, pick, ctx, special = special) as FieldContent.Values
        for (main in ZoneFields.POWERS + ValueIds.HEART_RATE) {
            val heart = main == ValueIds.HEART_RATE
            val pick = SlotPick(main, if (heart) ValueIds.AVERAGE_HR else ValueIds.AVERAGE_POWER)
            val bar = checkNotNull(values(pick).bar)
            assertEquals(if (heart) 5 else 7, bar.of)
            assertNotNull(bar.now)
            assertNotNull(bar.average)
            assertNull(values(pick, special = false).bar)
            val stopped = values(pick.copy(mainState = MainState.DATA_STOPS))
            assertTrue(stopped.main is MainText.Words)
            assertEquals(bar.copy(now = null), stopped.bar)
            val without = values(pick.copy(secondState = SecondState.NEVER_HAD_ONE))
            assertEquals(bar.copy(average = null), without.bar)
        }
        assertNull(values(SlotPick(live, kept)).bar)
        assertNull(StatePlan.specialOf(SlotPick(ValueIds.HEART_RATE, ValueIds.HR_ZONE)))
    }

    @Test
    fun noMainGivesTheUnsetTile() {
        val unset = StatePlan.content(slot, SlotPick(live, kept, mainState = MainState.UNSET), ctx)
        assertTrue(unset is FieldContent.Unset)
    }

    @Test
    fun theFillShowsAValueInEveryState() {
        val partner = FieldAppState.FIRST_SLOT
        assertEquals(7, StatePlan.fill(live, partner, catalogue).size)
        val zone = StatePlan.fill(ValueIds.HR_ZONE, partner, catalogue)
        assertEquals(4, zone.size)
        assertTrue(zone.take(3).all { it.pick.second == ValueIds.HR_ZONE })
        assertEquals(MainState.UNSET, zone.last().pick.mainState)
    }
}
