package com.alex.karoo.doppio.app.core.format

import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.UnitFamily
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Reading
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import java.time.ZoneOffset.UTC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A preview draws a sample where a ride draws a live value, so a sample is a text the value's own
 * formatter can produce: there is a raw number that gives it.
 */
class SampleFormatTest {
    private val metric = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC)
    private val imperial =
        UnitPrefs(UnitSystem.IMPERIAL, UnitSystem.IMPERIAL, UnitSystem.IMPERIAL)

    @Test
    fun everySampleOfAnOfferedValueIsATextOfItsFormatter() {
        val wrong = ValueTableGen.rows.filter { it.offered }
            .filterNot { fits(it, it.sample) }
            .map { "${it.id.value}: ${it.sample}" }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun everySampleOfAHouseBlendIsATextOfItsFormatter() {
        val wrong = HouseBlendTableGen.rows
            .flatMap { listOf(it.main to it.mainSample, it.second to it.secondSample) }
            .filterNot { (id, sample) -> fits(row(id), sample) }
            .map { (id, sample) -> "${id.value}: $sample" }
        assertEquals(emptyList<String>(), wrong)
    }

    /** A sample is drawn as it is in both unit systems, so its value must read alike in both. */
    @Test
    fun everySampleKeepsItsShapeInTheOtherUnitSystem() {
        val samples = ValueTableGen.rows.filter { it.offered }.map { it to it.sample } +
            HouseBlendTableGen.rows.flatMap {
                listOf(row(it.main) to it.mainSample, row(it.second) to it.secondSample)
            }
        for ((def, sample) in samples) {
            val text = when (sample) {
                is Sample.Text -> sample.text
                is Sample.Duration -> Formatter.durationText(sample.seconds)
                is Sample.Zone -> continue
            }
            val live = checkNotNull(liveOf(def, text)) { "${def.id.value}: $text" }
            val other = text(def, live, imperial)
            assertEquals("${def.id.value}: $text and $other", shape(text), shape(other))
        }
    }

    /** The text of a duration does not say its unit, so its sample is a length, and no text. */
    @Test
    fun aDurationHasALengthAsItsSampleAndNothingElseHas() {
        val samples = ValueTableGen.rows.map { it to it.sample } + HouseBlendTableGen.rows.flatMap {
            listOf(row(it.main) to it.mainSample, row(it.second) to it.secondSample)
        }
        for ((def, sample) in samples) {
            val duration = def.format == FormatId.DURATION
            assertEquals("${def.id.value}: $sample", duration, sample is Sample.Duration)
        }
    }

    /** One decimal and no %, a loss with its minus, minutes and seconds under one hour. */
    @Test
    fun theFieldsOwnFormsPass() {
        assertNotNull(liveOf(row(ValueIds.ELEVATION_GRADE), "6.0"))
        assertNotNull(liveOf(row(ValueIds.DOPPIO_DRAIN), "-9%/h"))
        assertNotNull(liveOf(row(ValueIds.TIME_TO_DESTINATION), "48:00"))
        assertNotNull(liveOf(row(ValueIds.PAUSED_TIME), "12:00"))
    }

    /** The check itself: a text in another form has no raw number that gives it. */
    @Test
    fun aTextInAnotherFormFails() {
        val wrong = listOf(
            ValueIds.ELEVATION_GRADE to "6%",
            ValueIds.ELEVATION_GRADE to "6",
            ValueIds.SPEED to "27,8",
            ValueIds.SPEED to "27.80",
            ValueIds.POWER to "251.0",
            ValueIds.POWER to "Z3",
            ValueIds.TEMPERATURE to "12",
            ValueIds.TEMPERATURE to "12.0°",
            ValueIds.CORE_TEMP to "38.4",
            ValueIds.CORE_TEMP to "38°",
            ValueIds.DOPPIO_DRAIN to "9%/h",
            ValueIds.DOPPIO_DRAIN to "−9%/h",
            ValueIds.BATTERY_PERCENT to "64",
            ValueIds.SUNRISE to "7:12",
            ValueIds.SUNRISE to "24:12",
            ValueIds.ELAPSED_TIME_LAP to "14:65",
            ValueIds.ELAPSED_TIME_LAP to "0:14:05",
            ValueIds.WORKOUT_INTERVAL_COUNT to "4 / 8",
        )
        for ((id, text) in wrong) {
            assertFalse("${id.value}: $text", fits(row(id), Sample.Text(text)))
        }
        assertFalse(fits(row(ValueIds.HR_ZONE), Sample.Text("ZONE 2")))
        assertFalse(fits(row(ValueIds.HEART_RATE), Sample.Zone(2)))
        assertTrue(fits(row(ValueIds.HR_ZONE), Sample.Zone(2)))
    }

    private fun fits(def: ValueDef, sample: Sample): Boolean = when (sample) {
        is Sample.Text -> liveOf(def, sample.text) != null
        is Sample.Duration -> liveOf(def, Formatter.durationText(sample.seconds)) != null
        is Sample.Zone -> {
            val kind = (def.source as? SourceDef.ZoneStream)?.kind
            val live = Reading.Live((sample.n - 1 + RawUnits.ZONE_BASE).toDouble())
            kind != null &&
                Formatter.format(def, live, metric, true, UTC) == Shown.Zone(sample.n, 0, kind)
        }
    }

    /** The live reading that [def] shows as [text] in metric units, if there is one. */
    private fun liveOf(def: ValueDef, text: String): Reading.Live? =
        bases(def, text)
            .map { (base, extra) -> Reading.Live(RawUnits.of(def).toRaw(base), extra) }
            .firstOrNull { text(def, it, metric) == text }

    /** The numbers, in the base unit, that [text] can stand for. The formatter has the say. */
    private fun bases(def: ValueDef, text: String): List<Pair<Double, Double?>> {
        val numbers = Regex("[0-9]+(\\.[0-9]+)?").findAll(text).map { it.value.toDouble() }.toList()
        val first = numbers.firstOrNull() ?: return emptyList()
        val second = numbers.getOrNull(1)
        val sign = if (text.startsWith("-")) -1 else 1
        return when (def.format) {
            FormatId.INT, FormatId.DEC_1, FormatId.DEC_2 ->
                listOf(sign * first * perShown(def.unit) to null)
            FormatId.PERCENT, FormatId.DRAIN -> listOf(first to null)
            FormatId.N_OF_TOTAL -> listOf(first to second)
            FormatId.CLOCK -> listOf((first * 60 + (second ?: 0.0)) * 60 to null)
            FormatId.DURATION -> listOf(first * 60 + (second ?: 0.0)).flatMap { short ->
                listOf(sign * short to null, sign * short * 60 to null)
            }
            FormatId.ZONE -> emptyList()
        }
    }

    /** Base units in one of the unit that a metric rider reads: m/s in a km/h, m in a km. */
    private fun perShown(family: UnitFamily): Double = when (family) {
        UnitFamily.NONE, UnitFamily.ELEVATION, UnitFamily.TEMPERATURE -> 1.0
        UnitFamily.SPEED -> 1 / 3.6
        UnitFamily.DISTANCE -> 1_000.0
    }

    private fun text(def: ValueDef, live: Reading.Live, units: UnitPrefs): String? =
        (Formatter.format(def, live, units, clock24h = true, zone = UTC) as? Shown.Text)?.text

    /** Digits before the point as one `n`, each decimal as a `d`: 8.1 and 12.4 read alike. */
    private fun shape(text: String?): String? =
        text?.replace(Regex("\\.[0-9]+|[0-9]+")) { found ->
            if (found.value.startsWith(".")) "." + "d".repeat(found.value.length - 1) else "n"
        }

    private fun row(id: ValueId): ValueDef = ValueTableGen.rows.first { it.id == id }
}
