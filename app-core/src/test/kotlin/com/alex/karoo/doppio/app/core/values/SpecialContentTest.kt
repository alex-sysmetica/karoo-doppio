package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.ZoneDetail
import com.alex.karoo.doppio.app.core.model.withCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** The content of a specialty field (KE-201): a Trio's three cards, live and with samples. */
class SpecialContentTest {
    private val place = SpecialSlot(2)
    private val speed = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)
    private val cadence = FieldConfig(ValueIds.CADENCE)
    private val times = FieldConfig(ValueIds.RIDE_TIME, ValueIds.TIME_TO_DESTINATION)
    private val trio = SpecialConfig(SpecialIds.TRIO, listOf(speed, cadence, times))

    private fun live(
        config: SpecialConfig = trio,
        readings: List<Reading?> = List(6) { null },
        units: List<PairUnit> = List(Specials.CARDS) { PairUnit() },
        preview: Boolean = false,
    ): FieldContent = FieldAssembler.special(
        place, config, config.cards, readings, assembleCtx(), units, preview,
    )

    private fun cards(content: FieldContent) = (content as FieldContent.Cards).cards

    private fun duration(min: Int) = Reading.Live(RawUnits.DURATION.toRaw(min * 60.0))

    /** Each card is what a Blend of the same pair and the same readings is, but for its name. */
    @Test
    fun aCardIsWhatABlendOfItsPairIs() {
        val readings = listOf(
            Reading.Live(7.9), Reading.Live(6.0), Reading.Live(88.0), null, duration(31), null,
        )
        val cards = cards(live(readings = readings))
        assertEquals(3, cards.size)
        trio.cards.forEachIndexed { i, config ->
            val blend = contentOf(config, readings[2 * i], readings[2 * i + 1])
            assertEquals("card $i", blend, cards[i].copy(name = blend.name))
        }
        assertEquals(listOf(true, false, true), cards.map { it.second != null })
    }

    @Test
    fun theUnitOfTwoDurationsIsTheCardsOwn() {
        val config = trio.withCard(0) { times }
        val readings = listOf(duration(31), duration(20), null, null, duration(31), duration(90))
        val (first, _, last) = cards(live(config, readings))
        assertEquals("31:00", (first.main as MainText.Text).text)
        assertEquals("0:31", (last.main as MainText.Text).text)
        assertEquals("1:30", (last.second as Second.Text).text)
    }

    /** Long names: a short one made for a card, or the whole name and no short one. */
    @Test
    fun theNamesAreTheOnesOfACard() {
        val names = assembleCtx().names
        val id = row(ValueIds.SPEED).fieldName
        assertEquals(names.card(id), cards(live()).first().name)
        val whole = cards(live(trio.copy(names = CardNames.SMALLER))).first().name
        assertEquals(FieldName(names.name(id).full, emptyList()), whole)
    }

    /** Empty, a kind of a later build, a card without a value or with one this build lacks. */
    @Test
    fun aPlaceThatCannotBeDrawnWholeIsThePlaceholder() {
        val none = listOf(
            SpecialConfig(),
            trio.copy(kind = SpecialId("dial")),
            trio.withCard(1) { FieldConfig() },
            trio.withCard(2) { FieldConfig(ValueId("SPEED_OF_LIGHT")) },
        )
        for (config in none) {
            val content = live(config) as FieldContent.Unset
            assertEquals("Specialty No. 2", content.name.full)
            val sample = FieldAssembler.specialSample(place, config, assembleCtx())
            assertEquals("Specialty No. 2", (sample as FieldContent.Unset).name.full)
            // The hint of a preview does not say that a tap opens anything.
            assertEquals(sample, live(config, preview = true))
        }
    }

    @Test
    fun aSampledCardHasTheSamplesOfItsBlend() {
        val content = FieldAssembler.specialSample(place, trio, assembleCtx(), focus = 1)
            as FieldContent.Cards
        assertEquals(1, content.focus)
        trio.cards.zip(content.cards) { config, card ->
            assertEquals(sampleOf(config), card.copy(name = sampleOf(config).name))
        }
    }

    /** Zone detail is the card's own (KE-202): its tenths, or its bars, and never both. */
    @Test
    fun whatStandsBesideAZoneIsTheCardsOwn() {
        fun zone(detail: ZoneDetail) =
            FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE, zoneDetail = detail)
        fun tenths(content: FieldContent) =
            cards(content).map { (it.second as? Second.Zone)?.tenth != null }

        val zones = trio.copy(
            cards = listOf(ZoneDetail.TENTHS, ZoneDetail.METER, ZoneDetail.NONE).map(::zone),
        )
        val readings = List(3) { listOf(Reading.Live(142.0), Reading.Live(3.5)) }.flatten()
        for (content in listOf(
            live(zones, readings), FieldAssembler.specialSample(place, zones, assembleCtx()),
        )) {
            assertEquals(listOf(true, false, false), tenths(content))
            assertEquals(setOf(1), (content as FieldContent.Cards).meters)
        }
        val both = live(zones.withCard(2) { zone(ZoneDetail.BOTH) }, readings)
        assertEquals(listOf(true, false, true), tenths(both))
        assertEquals(setOf(1), (both as FieldContent.Cards).meters)
    }

    /** The rider's style, laid out as Header whatever theirs is, and theirs as it is in rows. */
    @Test
    fun theStyleIsTheRidersInHeader() {
        val baseline = StyleSettings(layout = Layout.BASELINE)
        val header = baseline.copy(layout = Layout.HEADER)
        val drawn = FieldAssembler.specialStyle(baseline, AppSettings())
        assertEquals(
            FieldAssembler.style(header, AppSettings()), drawn.copy(inRows = null),
        )
        assertEquals(FieldAssembler.style(baseline, AppSettings()), drawn.inRows)
        assertFalse(drawn.zoneMeter)
        assertNull(FieldAssembler.specialStyle(header, AppSettings()).inRows)
    }

    /** A row is as a Blend, so Same for all holds for one in a style of its own too (KE-209). */
    @Test
    fun aRowInAStyleOfItsOwnIsAsLargeAsTheOthers() {
        val all = StyleSettings(mainSize = MainSize.SAME)
        val own = all.copy(secondarySize = SecondarySize.PLUS_3)
        val rows = checkNotNull(FieldAssembler.specialStyle(own, AppSettings(), all).inRows)
        assertEquals(FieldAssembler.style(own, AppSettings(), all), rows)
        assertEquals(FieldAssembler.style(all, AppSettings()), rows.ofAll)
    }
}
