package com.alex.karoo.doppio.app.debug

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.format.Shown
import com.alex.karoo.doppio.app.core.model.ZoneFields
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.RidePhase
import com.alex.karoo.doppio.app.core.values.StreamSample
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import com.alex.karoo.doppio.app.core.values.ZoneRule
import com.alex.karoo.doppio.app.karoo.EventKind
import com.alex.karoo.doppio.app.karoo.PortEvent
import java.io.File
import java.time.ZoneOffset.UTC
import kotlin.math.roundToInt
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

    private fun numbers(typeId: String): List<Pair<Long, StreamSample>> =
        samples.filter { it.typeId == typeId }.map { it.t to it.sample }

    private fun number(sample: StreamSample): Double? =
        (sample as? StreamSample.Streaming)?.values?.values?.single()

    /**
     * A zone stream says what the Karoo would (KE-206): with each number the zone it is in and how
     * far, by the limits of the trace's own profile. So a field that works its zone out from the
     * number and a Blend with the zone beside it agree on the emulator.
     */
    @Test
    fun theZonesAgreeWithTheNumbersBesideThem() {
        val profile = trace.lines.filterIsInstance<DemoTrace.Line.Event>()
            .firstNotNullOf { it.event as? PortEvent.Profile }.p
        assertEquals(ZoneCounts(hr = 5, power = 7), profile.zones)
        for ((kind, valueType, zoneType) in listOf(
            Triple(ZoneKind.HR, "TYPE_HEART_RATE_ID", "TYPE_HR_ZONE_ID"),
            Triple(ZoneKind.POWER, "TYPE_POWER_ID", "TYPE_POWER_ZONE_ID"),
        )) {
            val limits = profile.limits.of(kind)
            assertTrue(ZoneRule.usable(limits))
            val def = ValueTableGen.rows.first { row ->
                (row.source as? SourceDef.ZoneStream)?.typeId == zoneType
            }
            val values = numbers(valueType)
            val zones = numbers(zoneType)
            assertEquals("$kind", values.map { it.first }, zones.map { it.first })
            for ((value, zone) in values.zip(zones)) {
                val shown = number(value.second)
                if (shown == null) {
                    assertEquals("$kind at ${value.first}", value.second, zone.second)
                    continue
                }
                val spot = ZoneRule.spot(shown.roundToInt(), limits)
                // The Karoo's own zone stops at the last tenth of the last zone.
                val expected = Shown.Zone(spot.n, spot.tenth.coerceAtMost(9), kind)
                val raw = Reading.Live(checkNotNull(number(zone.second)))
                val told = Formatter.format(def, raw, profile.units, clock24h = true, UTC)
                assertEquals("$kind at ${value.first}", expected, told)
            }
        }
    }

    /** Power comes after a while: every zone, over 1000 W, a stop, and a sensor that drops. */
    @Test
    fun thePowerGoesThroughItsStates() {
        val power = numbers("TYPE_POWER_ID").map { it.second }
        assertEquals(StreamSample.NotAvailable, power.first())
        assertTrue(StreamSample.Idle in power)
        assertTrue(power.lastIndexOf(StreamSample.NotAvailable) > power.indexOf(StreamSample.Idle))
        assertTrue(power.last() is StreamSample.Streaming)
        val watts = power.mapNotNull(::number)
        assertTrue("${watts.max()} W", watts.max() >= 1_000)
        val zones = numbers("TYPE_POWER_ZONE_ID").mapNotNull { number(it.second)?.toInt() }
        assertEquals((1..7).toSet(), zones.toSet())
        for (type in ZoneFields.POWERS + ValueIds.AVERAGE_POWER) {
            val source = ValueTableGen.rows.first { it.id == type }.source as SourceDef.Stream
            assertTrue(type.value, numbers(source.typeId).any { number(it.second) != null })
        }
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
