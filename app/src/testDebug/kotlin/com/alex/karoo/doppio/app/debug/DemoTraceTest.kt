package com.alex.karoo.doppio.app.debug

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.karoo.EventKind
import com.alex.karoo.doppio.app.karoo.PortEvent
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The demo trace that `DemoFeed` replays: it reads, and it holds what the emulator run needs. */
class DemoTraceTest {
    private val trace = DemoTrace.parse(File("src/debug/assets/${DemoTrace.ASSET}").readText())
    private val samples = trace.lines.filterIsInstance<DemoTrace.Line.Sample>()

    @Test
    fun itLoopsLongerThanAMinute() {
        assertTrue(trace.periodMs >= 60_000)
        assertTrue(trace.lines.all { it.t < trace.periodMs })
    }

    /** Type ids and keys as the catalogue's sources give them. */
    @Test
    fun everyStreamAndKeyIsTheCatalogues() {
        val keys = HashMap<String, MutableSet<String>>()
        ValueTableGen.rows.map { it.source }.forEach { source ->
            when (source) {
                is SourceDef.Stream -> keys.getOrPut(source.typeId) { HashSet() } += source.fieldId
                is SourceDef.ZoneStream ->
                    keys.getOrPut(source.typeId) { HashSet() } += source.fieldId
                is SourceDef.StreamPair ->
                    keys.getOrPut(source.typeId) { HashSet() } += listOf(source.aId, source.bId)
                is SourceDef.Derived, is SourceDef.Auto -> Unit
            }
        }
        samples.forEach { line ->
            val known = keys[line.typeId]
            assertTrue("unknown type ${line.typeId}", known != null)
            val values = (line.sample as? StreamSample.Streaming)?.values ?: return@forEach
            assertTrue("${line.typeId} $values", known!!.containsAll(values.keys))
        }
    }

    /** Every stream state, a point without the key, a sensor drop, a pause and the profile. */
    @Test
    fun itHoldsEveryStateADropAPauseAndTheProfile() {
        val states = samples.map { it.sample }
        assertTrue(states.any { it is StreamSample.Streaming && it.values.isNotEmpty() })
        assertTrue(states.any { it is StreamSample.Streaming && it.values.isEmpty() })
        listOf(StreamSample.Searching, StreamSample.Idle, StreamSample.NotAvailable).forEach {
            assertTrue("$it", it in states)
        }
        // The strap drops after live numbers: NotAvailable after a live value.
        val hr = samples.filter { it.typeId == "TYPE_HEART_RATE_ID" }.map { it.sample }
        val drop = hr.indexOf(StreamSample.NotAvailable)
        assertTrue(drop > 0 && hr.subList(0, drop).all { it is StreamSample.Streaming })
        assertTrue(hr.subList(drop, hr.size).any { it is StreamSample.Streaming })

        val events = trace.lines.filterIsInstance<DemoTrace.Line.Event>()
        val phases = events.mapNotNull { (it.event as? PortEvent.Ride)?.phase }
        assertEquals(listOf(RidePhase.RECORDING, RidePhase.PAUSED, RidePhase.RECORDING), phases)
        assertTrue(events.any { it.kind == EventKind.PROFILE })
        assertTrue(events.any { it.kind == EventKind.NAV })
    }

    @Test
    fun aBrokenTraceIsRefused() {
        val end = """{"t":1000,"end":true}"""
        assertThrows(IllegalArgumentException::class.java) { DemoTrace.parse("") }
        assertThrows(IllegalArgumentException::class.java) {
            DemoTrace.parse("""{"t":5,"type":"T","state":"Lost"}""" + "\n" + end)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DemoTrace.parse("""{"t":5,"type":"T","state":"Idle"}""" + "\n" +
                """{"t":4,"type":"T","state":"Idle"}""" + "\n" + end)
        }
        assertEquals(1_000L, DemoTrace.parse(end).periodMs)
    }
}
