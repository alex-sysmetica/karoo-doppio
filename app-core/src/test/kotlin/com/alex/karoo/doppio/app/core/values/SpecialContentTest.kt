package com.alex.karoo.doppio.app.core.values

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.AverageColour
import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.RowSign
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneBar
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.field.ZoneSpot
import com.alex.karoo.doppio.app.core.format.RawUnits
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.CardNames
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.ZoneFields
import com.alex.karoo.doppio.app.core.model.barOf
import com.alex.karoo.doppio.app.core.model.firstPoured
import com.alex.karoo.doppio.app.core.model.isThere
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.core.model.shown
import com.alex.karoo.doppio.app.core.model.withCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        look: ZoneLook = ZoneLook.TEXT,
    ): FieldContent = FieldAssembler.special(
        place, config, config.shown, readings, assembleCtx(), units, preview, look,
    )

    /** The cards of [content], none of them empty. */
    private fun cards(content: FieldContent) =
        (content as FieldContent.Cards).cards.map(::checkNotNull)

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

    /** Empty, a kind of a later build, or not one card with values this build knows. */
    @Test
    fun aPlaceWithoutAnyValueIsThePlaceholder() {
        val unknown = FieldConfig(ValueId("SPEED_OF_LIGHT"))
        val none = listOf(
            SpecialConfig(),
            SpecialConfig(SpecialIds.TRIO),
            trio.copy(kind = SpecialId("dial")),
            trio.copy(cards = listOf(FieldConfig(second = ValueIds.SPEED), unknown, FieldConfig())),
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

    /** An empty card, or one with a value this build lacks, is none beside the others (KE-221). */
    @Test
    fun aCardWithoutAValueIsEmptyBesideTheOthers() {
        val readings = listOf(
            Reading.Live(7.9), Reading.Live(6.0), Reading.Live(88.0), null, duration(31), null,
        )
        val whole = cards(live(readings = readings))
        val samples = cards(FieldAssembler.specialSample(place, trio, assembleCtx()))
        val unknown = FieldConfig(ValueId("SPEED_OF_LIGHT"), ValueIds.SPEED)
        for (i in 0 until Specials.CARDS) for (empty in listOf(FieldConfig(), unknown)) {
            val config = trio.withCard(i) { empty }
            assertTrue(config.pours(shipped))
            assertEquals(if (i == 0) 1 else 0, config.firstPoured(shipped))
            fun expected(all: List<FieldContent.Values>) =
                all.mapIndexed { n, card -> card.takeIf { n != i } }
            val now = live(config, readings) as FieldContent.Cards
            assertEquals("$i", expected(whole), now.cards)
            assertEquals(config.firstPoured(shipped), now.first)
            val sample = FieldAssembler.specialSample(place, config, assembleCtx())
            assertEquals("$i", expected(samples), (sample as FieldContent.Cards).cards)
        }
    }

    /** In the app a Trio is there with three empty cards, and on a ride it is not (KE-221). */
    @Test
    fun aTrioWithoutValuesIsThereInTheApp() {
        val empty = SpecialConfig(SpecialIds.TRIO)
        assertTrue(empty.isThere(shipped))
        assertFalse(empty.pours(shipped))
        assertNull(empty.firstPoured(shipped))
        for (none in listOf(SpecialConfig(), SpecialConfig(SpecialIds.POWER))) {
            assertFalse(none.isThere(shipped))
        }
        val shown = FieldAssembler.emptyTrio(assembleCtx(), focus = 1, RowSign.Look.STRIPE)
            as FieldContent.Cards
        assertEquals(List(Specials.CARDS) { null }, shown.cards)
        assertEquals(1, shown.focus)
    }

    @Test
    fun aSampledCardHasTheSamplesOfItsBlend() {
        val content = FieldAssembler.specialSample(place, trio, assembleCtx(), focus = 1)
            as FieldContent.Cards
        assertEquals(1, content.focus)
        trio.cards.zip(cards(content)) { config, card ->
            assertEquals(sampleOf(config), card.copy(name = sampleOf(config).name))
        }
    }

    /** Zone look is the field's (KE-206): every card with a zone has it, live and as a sample. */
    @Test
    fun everyCardWithAZoneHasTheZoneLookOfTheField() {
        val zone = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val zones = trio.copy(cards = listOf(zone, speed, zone))
        val readings = listOf(142.0, 3.5, 7.9, 6.0, 142.0, 3.5).map(Reading::Live)
        for (look in ZoneLook.entries) {
            val sample = FieldAssembler.specialSample(place, zones, assembleCtx(), look = look)
            for (content in listOf(live(zones, readings, look = look), sample)) {
                val tenths = cards(content).map { (it.second as? Second.Zone)?.tenth != null }
                val shown = look != ZoneLook.TEXT
                assertEquals("$look", listOf(shown, false, shown), tenths)
                val widest = if (look == ZoneLook.BAR) "000" else null
                assertEquals(listOf(widest, null, widest), cards(content).map { it.widest })
            }
        }
    }

    // A field of one value (KE-206).

    private fun ofOne(kind: SpecialId, main: ValueId, second: ValueId) = SpecialConfig(
        kind, listOf(FieldConfig(main, second), FieldConfig(), FieldConfig()),
    )

    private val rate = ofOne(SpecialIds.HEART_RATE, ValueIds.HEART_RATE, ValueIds.AVERAGE_HR)
    private val power =
        ofOne(SpecialIds.POWER, ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.AVERAGE_POWER)

    /**
     * It is what a Blend of its pair is, under the same name and never as cards, and says how wide
     * its number can get whatever its readings are.
     */
    @Test
    fun aFieldOfOneValueIsWhatABlendOfItsPairIs() {
        for ((config, widest) in listOf(rate to "000", power to "0000")) {
            val pair = config.cards.first()
            fun FieldContent.plain() = (this as FieldContent.Values).copy(bar = null)
            for (readings in listOf(
                listOf(Reading.Live(142.4), Reading.Live(136.2)),
                listOf(Reading.NoSensor, Reading.Live(136.2)), listOf(null, null),
            )) for (look in ZoneLook.entries) {
                val blend = contentOf(pair, readings[0], readings[1])
                assertEquals(
                    blend.copy(widest = widest), live(config, readings, look = look).plain(),
                )
            }
            val sample = FieldAssembler.specialSample(place, config, assembleCtx())
            assertEquals(sampleOf(pair).copy(widest = widest), sample.plain())
        }
    }

    /** The bar of [config] with these readings, and these limits of the rider's zones. */
    private fun bar(
        config: SpecialConfig,
        main: Reading?,
        average: Reading?,
        limits: ZoneLimits? = LIMITS,
    ): ZoneBar? = (
        FieldAssembler.special(
            place, config, config.shown, listOf(main, average), assembleCtx(limits = limits),
            List(Specials.CARDS) { PairUnit() },
        ) as FieldContent.Values
        ).bar

    /** Number and average stand in the rider's zones, each as it is shown: whole. */
    @Test
    fun theBarSaysWhereTheNumberAndTheAverageStand() {
        assertEquals(
            ZoneBar(ZoneKind.HR, 5, ZoneSpot(2, 7), ZoneSpot(2, 5)),
            bar(rate, Reading.Live(142.4), Reading.Live(136.2)),
        )
        for (main in ZoneFields.POWERS) {
            val config = ofOne(SpecialIds.POWER, main, ValueIds.AVERAGE_POWER)
            assertEquals(
                ZoneBar(ZoneKind.POWER, 7, ZoneSpot(7, 10), ZoneSpot(2, 9)),
                bar(config, Reading.Live(1084.0), Reading.Live(198.0)),
            )
        }
        // Zero watts is a number. 119.6 is shown as 120, the first of zone 2.
        assertEquals(ZoneSpot(1, 0), bar(power, Reading.Live(0.0), null)?.now)
        assertEquals(ZoneSpot(2, 0), bar(rate, Reading.Live(119.6), null)?.now)
        val heart = Reading.Live(142.0)
        val same = listOf(136.6, 137.0, 137.4).map { bar(rate, heart, Reading.Live(it)) }
        assertEquals("what is not shown moves nothing", 1, same.distinct().size)
    }

    /** Without a number its place is empty and the bar stays, with an average that is kept. */
    @Test
    fun theBarStaysWithoutANumber() {
        val average = Reading.Live(136.0)
        val kept = ZoneBar(ZoneKind.HR, 5, null, ZoneSpot(2, 5))
        val lost = Reading.Held(Reading.Live(142.0), Reading.Searching, null)
        for (main in listOf(Reading.NoSensor, Reading.Searching, lost, null)) {
            assertEquals(kept, bar(rate, main, average))
        }
        assertEquals(kept.copy(average = null), bar(rate, Reading.NoSensor, Reading.NoSensor))
    }

    /** Nobody knows the zones before the profile is there: the empty bar of a sample waits. */
    @Test
    fun aBarWaitsForTheProfileAndGoesWithoutZones() {
        val heart = Reading.Live(142.0)
        val waits = bar(rate, heart, null, limits = null)
        assertEquals(ZoneBar(ZoneKind.HR, 5, null, null), waits)
        assertEquals(7, bar(power, Reading.Live(245.0), null, limits = null)?.of)
        val none = listOf(ZoneLimits.NONE, ZoneLimits(hr = List(5) { 0..0 }, power = emptyList()))
        for (limits in none) {
            assertNull(bar(rate, heart, null, limits))
            val content = FieldAssembler.special(
                place, rate, rate.shown, listOf(heart, null), assembleCtx(limits = limits),
                List(Specials.CARDS) { PairUnit() }, look = ZoneLook.BAR,
            )
            assertEquals("a plain pair", contentOf(rate.cards.first(), heart, null), content)
        }
    }

    /** A sample has made-up zones of its own, whatever the rider's are. */
    @Test
    fun aSampleHasTheZonesOfASample() {
        val expected = mapOf(
            rate to ZoneBar(ZoneKind.HR, 5, ZoneSpot(2, 6), ZoneSpot(2, 4)),
            power to ZoneBar(ZoneKind.POWER, 7, ZoneSpot(3, 9), ZoneSpot(2, 8)),
        )
        for ((config, bar) in expected) for (limits in listOf(null, LIMITS, ZoneLimits.NONE)) {
            val ctx = assembleCtx(ZoneCounts(hr = 3, power = 3), limits = limits)
            val sample = FieldAssembler.specialSample(place, config, ctx) as FieldContent.Values
            assertEquals(bar, sample.bar)
        }
    }

    /** A pair of another field, or none, is no Heart rate and no Power: the placeholder. */
    @Test
    fun aFieldOfOneValueWithoutItsPairIsThePlaceholder() {
        val wrong = listOf(
            SpecialConfig(SpecialIds.POWER), power.copy(kind = SpecialIds.HEART_RATE),
            power.withCard(0) { it.copy(second = null) },
        )
        for (config in wrong) {
            val content = live(config) as FieldContent.Unset
            assertEquals("Specialty No. 2", content.name.full)
        }
    }

    /** In the rider's own layout, always a bar, and as large as the others under Same for all. */
    @Test
    fun theStyleOfAFieldOfOneValueIsABlendsWithABar() {
        val text = StyleSettings(mainSize = MainSize.SAME, zoneLook = ZoneLook.TEXT)
        val kinds = listOf(SpecialIds.HEART_RATE, SpecialIds.POWER)
        for (kind in kinds) for (layout in Layout.entries) {
            val all = text.copy(layout = layout)
            val drawn = FieldAssembler.specialStyle(all, AppSettings(), kind = kind)
            val bar = FieldAssembler.style(all.copy(zoneLook = ZoneLook.BAR), AppSettings())
            assertEquals("$layout", bar.copy(zonesAlike = true), drawn)
            assertTrue(drawn.zoneBar)
        }
        val own = text.copy(secondarySize = SecondarySize.PLUS_3)
        val drawn = FieldAssembler.specialStyle(own, AppSettings(), text, SpecialIds.POWER)
        val others = FieldAssembler.style(text.copy(zoneLook = ZoneLook.BAR), AppSettings())
        assertEquals(others, drawn.ofAll)
    }

    /** The rider's style, laid out as Header whatever theirs is, and theirs as it is in rows. */
    @Test
    fun theStyleIsTheRidersInHeader() {
        val baseline = StyleSettings(layout = Layout.BASELINE)
        val header = baseline.copy(layout = Layout.HEADER)
        val drawn = FieldAssembler.specialStyle(baseline, AppSettings())
        assertEquals(
            FieldAssembler.style(header, AppSettings()).copy(zonesAlike = true),
            drawn.copy(inRows = null),
        )
        val rows = FieldAssembler.style(baseline, AppSettings()).copy(zonesAlike = true)
        assertEquals(rows, drawn.inRows)
        assertNull(FieldAssembler.specialStyle(header, AppSettings()).inRows)
    }

    /** A row is as a Blend, so Same for all holds for one in a style of its own too (KE-209). */
    @Test
    fun aRowInAStyleOfItsOwnIsAsLargeAsTheOthers() {
        val all = StyleSettings(mainSize = MainSize.SAME)
        val own = all.copy(secondarySize = SecondarySize.PLUS_3)
        val rows = checkNotNull(FieldAssembler.specialStyle(own, AppSettings(), all).inRows)
        val blend = FieldAssembler.style(own, AppSettings(), all)
        assertEquals(blend.copy(zonesAlike = true), rows)
        assertEquals(FieldAssembler.style(all, AppSettings()), rows.ofAll)
    }

    /**
     * With the average as the title a card of heart rate or power reads the average in the place of
     * its zone, and Doppio works the zone out of the number: so the bar of 3 seconds is that of 3
     * seconds. Any other card stays as it is.
     */
    @Test
    fun theAverageAsTheTitleTakesThePlaceOfTheZone() {
        val cards = listOf(
            FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE),
            FieldConfig(ValueIds.SPEED, ValueIds.POWER_ZONE),
            FieldConfig(ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.POWER_ZONE),
        )
        val off = SpecialConfig(SpecialIds.TRIO, cards)
        assertEquals(cards, off.shown)
        assertEquals(listOf(null, null, null), cards.indices.map(off::barOf))
        for (title in listOf(AverageTitle.BAR_BELOW, AverageTitle.BAR_ABOVE)) {
            val on = off.copy(averageTitle = title)
            val seconds = listOf(ValueIds.AVERAGE_HR, ValueIds.POWER_ZONE, ValueIds.AVERAGE_POWER)
            assertEquals(seconds, on.shown.map { it.second })
            assertEquals(listOf(ZoneKind.HR, null, ZoneKind.POWER), cards.indices.map(on::barOf))
            val averages = cards.map { ZoneFields.withAverage(it) }
            assertEquals(averages, on.copy(cards = averages).shown)
        }
        // A field of one value has its own bar, whatever is stored with it.
        val pair = FieldConfig(ValueIds.POWER, ValueIds.AVERAGE_POWER)
        val one = SpecialConfig(
            SpecialIds.POWER, listOf(pair, FieldConfig(), FieldConfig()),
            averageTitle = AverageTitle.BAR_ABOVE,
        )
        assertNull(one.barOf(0))
    }

    /** The settings of a Trio's cards reach its style, side by side and in rows, and no other's. */
    @Test
    fun aTriosOwnSettingsAreInItsStyle() {
        val all = StyleSettings(layout = Layout.BASELINE)
        for (kind in SpecialIds.OFFERED) {
            val config = SpecialConfig(
                kind, secondIcon = false, averageTitle = AverageTitle.BAR_ABOVE,
                averageColour = AverageColour.NAME,
            )
            val drawn = FieldAssembler.specialStyle(config, all, AppSettings())
            val plain = FieldAssembler.specialStyle(all, AppSettings(), kind = kind)
            if (kind != SpecialIds.TRIO) {
                assertEquals(plain, drawn)
                continue
            }
            for (one in listOfNotNull(drawn, drawn.inRows)) {
                assertEquals(
                    listOf(false, AverageTitle.BAR_ABOVE, true),
                    listOf(one.secondIcon, one.averageTitle, one.averageAsName),
                )
            }
        }
    }

    /** Bars alone are in the colours of a bar whatever Zone look says: bright without a number. */
    @Test
    fun theBarsOverAveragesHaveTheColoursOfABar() {
        val heart = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val apart = FieldConfig(ValueIds.SPEED, ValueIds.POWER_ZONE)
        fun lastZones(cards: List<FieldConfig>, title: AverageTitle, number: Boolean): Boolean {
            val config = SpecialConfig(SpecialIds.TRIO, cards, averageTitle = title)
            val style = StyleSettings(zoneLook = ZoneLook.TEXT, zoneNumber = number)
            return FieldAssembler.specialPalette(config, style, Theme.DARK, shipped).lastZones
        }
        val alone = listOf(heart, heart, FieldConfig(ValueIds.CADENCE))
        val mixed = listOf(heart, apart, heart)
        assertEquals(false, lastZones(alone, AverageTitle.BAR_BELOW, number = false))
        assertEquals(true, lastZones(alone, AverageTitle.BAR_BELOW, number = true))
        assertEquals(true, lastZones(alone, AverageTitle.OFF, number = false))
        assertEquals(true, lastZones(mixed, AverageTitle.BAR_BELOW, number = false))
    }

    /** A card's house blend is drawn as the card will be: its average in the name's place. */
    @Test
    fun aSampleOfACardHasItsBar() {
        val zone = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)
        val average = FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR)
        val speed = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)
        val off = SpecialConfig(SpecialIds.TRIO, listOf(speed, speed, speed))
        fun sample(config: SpecialConfig, card: FieldConfig) = FieldAssembler
            .cardSample(config, card, Slot(1), assembleCtx(), ZoneLook.BAR)
        for (card in listOf(zone, average, speed)) {
            val plain = FieldAssembler.sample(Slot(1), card, assembleCtx(), ZoneLook.BAR)
            assertEquals(plain, sample(off, card))
        }
        val on = off.copy(averageTitle = AverageTitle.BAR_ABOVE)
        assertEquals(sample(on, average), sample(on, zone))
        assertEquals(ZoneKind.HR, (sample(on, zone) as FieldContent.Values).bar?.kind)
        assertEquals(sample(off, speed), sample(on, speed))
    }

    /**
     * Until the rider picks a colour an average as the title is as the name on the name's line, and
     * as a second value under it or while Highlight is on that: so it gets the theme colour the
     * way every field does. A pick holds in both places, and without such a title nothing is said.
     */
    @Test
    fun anAverageAsTheTitleFollowsHighlight() {
        val config = SpecialConfig(SpecialIds.TRIO)
        fun asName(title: AverageTitle, colour: AverageColour, highlight: Highlight): Boolean {
            val trio = config.copy(averageTitle = title, averageColour = colour)
            val style = StyleSettings(highlight = highlight)
            val drawn = FieldAssembler.specialStyle(trio, style, AppSettings())
            assertEquals(drawn.averageAsName, drawn.inRows?.averageAsName ?: drawn.averageAsName)
            return drawn.averageAsName
        }
        for (highlight in Highlight.entries) {
            val main = highlight == Highlight.MAIN
            assertEquals(main, asName(AverageTitle.BAR_BELOW, AverageColour.AUTO, highlight))
            assertEquals(false, asName(AverageTitle.BAR_ABOVE, AverageColour.AUTO, highlight))
            for (title in listOf(AverageTitle.BAR_BELOW, AverageTitle.BAR_ABOVE)) {
                assertEquals(true, asName(title, AverageColour.NAME, highlight))
                assertEquals(false, asName(title, AverageColour.SECOND, highlight))
            }
            for (colour in AverageColour.entries) {
                assertEquals(false, asName(AverageTitle.OFF, colour, highlight))
            }
        }
    }
}
