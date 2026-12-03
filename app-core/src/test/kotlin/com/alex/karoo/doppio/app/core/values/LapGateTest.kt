package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.Gate
import com.alex.karoo.doppio.app.core.catalogue.Need
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A last-lap value has no number before lap 2. */
class LapGateTest {
    @Test
    fun theGateOpensWithLapTwo() {
        for (lap in listOf(null, 0.0, 1.0, Double.NaN)) assertFalse("lap $lap", LapGate.open(lap))
        for (lap in listOf(2.0, 3.0, 5.0)) assertTrue("lap $lap", LapGate.open(lap))
    }

    /** The gate is data of the row, so a new last-lap value needs no code. */
    @Test
    fun theGateCoversEveryLastLapValue() {
        val gated = ValueTableGen.rows.filter { it.gate == Gate.LAP_DONE }
        assertEquals("the last-lap values", 10, gated.size)
        val lastLap = ValueTableGen.rows.filter { it.id.value.endsWith("_LAST_LAP") }
        assertEquals(lastLap, gated)
        assertTrue(gated.all { it.needs == Need.LAP && it.keepsLast })
    }
}
