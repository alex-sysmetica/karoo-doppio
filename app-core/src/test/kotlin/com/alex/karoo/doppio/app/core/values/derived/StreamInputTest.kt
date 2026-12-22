package com.alex.karoo.doppio.app.core.values.derived

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.format.RawUnit
import com.alex.karoo.doppio.app.core.values.NavKind
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The one reader of the climb, POI and battery calculations. */
class StreamInputTest {
    private val stream = SourceDef.Stream("TYPE", "KEY")
    private val input = StreamInput(stream, RawUnit("thousandths", perBase = 1_000.0))

    @Test
    fun aNumberIsReadByItsKeyInTheBaseUnit() {
        val i = inputs(StreamSample.Streaming(mapOf("OTHER" to 7.0, "KEY" to 2_500.0)))
        assertEquals(2.5, input.read(i)!!, 0.0)
        assertEquals(2_500.0, input.raw(i, "KEY")!!, 0.0)
        assertEquals(7.0, input.raw(i, "OTHER")!!, 0.0)
    }

    @Test
    fun whateverIsNoNumberNowIsNone() {
        val samples = listOf(
            null,
            StreamSample.Searching,
            StreamSample.Idle,
            StreamSample.NotAvailable,
            StreamSample.Streaming(emptyMap()),
            StreamSample.Streaming(mapOf("OTHER" to 7.0)),
            StreamSample.Streaming(mapOf("KEY" to Double.NaN)),
            StreamSample.Streaming(mapOf("KEY" to Double.NEGATIVE_INFINITY)),
        )
        for (sample in samples) {
            assertNull("$sample", input.read(inputs(sample)))
            assertNull("$sample", input.raw(inputs(sample), "KEY"))
        }
    }

    /** A finite raw number whose base number is not. */
    @Test
    fun aNumberThatOverflowsInTheBaseUnitIsNone() {
        val tiny = StreamInput(stream, RawUnit("a tiny part", perBase = 1e-300))
        assertNull(tiny.read(inputs(StreamSample.Streaming(mapOf("KEY" to 1e300)))))
    }

    @Test
    fun aCatalogueValueIsReadFromItsRow() {
        val time = StreamInput.of(ValueIds.RIDE_TIME)
        assertEquals(rowOf(ValueIds.RIDE_TIME).source, time.stream)
        val point = StreamSample.Streaming(mapOf(time.stream.fieldId to 90_000.0))
        val i = inputs(null).copy(samples = mapOf(time.stream.typeId to point))
        assertEquals(90.0, time.read(i)!!, 0.0)
    }

    private fun inputs(sample: StreamSample?) = DerivedInputs(
        samples = listOfNotNull(sample?.let { stream.typeId to it }).toMap(),
        nav = NavSnapshot(NavKind.IDLE, null, reversed = false, poiDistancesM = emptyList()),
        ride = RidePhase.RECORDING,
        memory = null,
        nowMs = 0,
        sinceBoot = null,
    )
}
