package com.alex.karoo.doppio.app.core.model

import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/** The kinds of specialty field: what each needs in its cards, and the style it is drawn in. */
class SpecialConfigTest {
    private val catalogue = TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)

    private val rate = FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR)
    private val power = FieldConfig(ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.AVERAGE_POWER)
    private val single = FieldConfig(ValueIds.SPEED)

    private fun place(kind: SpecialId?, vararg cards: FieldConfig) =
        SpecialConfig(kind, cards.toList() + List(Specials.CARDS - cards.size) { FieldConfig() })

    private fun pours(kind: SpecialId?, vararg cards: FieldConfig) =
        place(kind, *cards).pours(catalogue)

    /** One card is enough: beside it an empty one, or one this build lacks, is blank (KE-221). */
    @Test
    fun aTrioNeedsAKnownValueInOneCard() {
        val glow = FieldConfig(ValueId("GLOW"))
        assertTrue(pours(SpecialIds.TRIO, single, rate, power))
        assertTrue(pours(SpecialIds.TRIO, single, rate))
        assertTrue(pours(SpecialIds.TRIO, glow, FieldConfig(), power))
        assertFalse(pours(SpecialIds.TRIO))
        assertFalse(pours(SpecialIds.TRIO, glow, FieldConfig(second = ValueIds.SPEED)))
        assertFalse(pours(null, single, rate, power))
        assertFalse(pours(SpecialId("dial"), single, rate, power))
    }

    /** A field of one value needs its first card alone (KE-206), whatever the others hold. */
    @Test
    fun aFieldOfOneValueNeedsAPairItsKindCanHave() {
        assertTrue(pours(SpecialIds.HEART_RATE, rate))
        assertTrue(pours(SpecialIds.HEART_RATE, rate, single, FieldConfig(ValueId("GLOW"))))
        assertEquals(3, ZoneFields.POWERS.distinct().size)
        for (value in ZoneFields.POWERS) {
            assertTrue(value.value, pours(SpecialIds.POWER, power.copy(main = value)))
            assertFalse(value.value, pours(SpecialIds.HEART_RATE, rate.copy(main = value)))
        }
        val wrong = listOf(
            FieldConfig(), rate.copy(second = null), rate.copy(second = ValueIds.HR_ZONE),
            rate.copy(main = ValueIds.MAX_HR_LAP), power, single,
        )
        for (pair in wrong) assertFalse("$pair", pours(SpecialIds.HEART_RATE, pair))
        for (pair in wrong - power + rate) assertFalse("$pair", pours(SpecialIds.POWER, pair))
    }

    /** A card that moves goes to its place and the ones on its way move up by one (KE-242). */
    @Test
    fun aCardThatMovesPushesTheOthersUp() {
        val abc = listOf("a", "b", "c")
        val moved = abc.indices.flatMap { from -> abc.indices.map { to -> abc.moved(from, to) } }
        val expected = listOf(
            "abc", "bac", "bca",
            "bac", "abc", "acb",
            "cab", "acb", "abc",
        )
        assertEquals(expected, moved.map { it.joinToString("") })
    }

    /** With a card go its values and Trim the peaks; the tap is the field's and stays (KE-242). */
    @Test
    fun aCardTakesItsValuesAlongAndLeavesTheTap() {
        val tap = FieldConfig(
            tap = TapIds.RING_BELL, tapIcon = true, bellVolume = 3, videoLength = 60,
            captureBeep = false,
        )
        val plain = place(
            SpecialIds.TRIO, single, FieldConfig(ValueIds.DOPPIO_AVG_TEMPERATURE, trimPeaks = true),
        )
        val trio = plain.withCard(0) { tap.copy(main = it.main) }
        for (from in 0..2) for (to in 0..2) {
            val at = "$from to $to"
            val moved = trio.moved(from, to)
            assertEquals(at, plain.cards.moved(from, to), moved.withCard(0) { card ->
                FieldConfig(card.main, card.second, trimPeaks = card.trimPeaks)
            }.cards)
            val left = moved.cards.first()
            val kept = left.copy(main = null, second = null, trimPeaks = false)
            assertEquals(at, tap, kept)
            assertEquals(at, trio, moved.moved(to, from))
            assertEquals(at, trio.copy(cards = moved.cards), moved)
        }
        val rate = place(SpecialIds.HEART_RATE, rate)
        assertEquals("one value has no cards to move", rate, rate.moved(0, 1))
    }

    /** A setting that is added to a pair has to say here whether it moves with a card (KE-242). */
    @Test
    fun everySettingOfAPairMovesOrStays() {
        val moves = setOf("main", "second", "trimPeaks")
        val fresh = FieldConfig()
        val full = FieldConfig(
            ValueIds.DOPPIO_AVG_TEMPERATURE, ValueIds.SPEED, TapIds.RING_BELL, tapIcon = true,
            tapIconColour = TapIconColour.entries.first { it != fresh.tapIconColour },
            bellVolume = fresh.bellVolume + 1, videoLength = fresh.videoLength + 15,
            captureBeep = false, trimPeaks = true,
            style = StylePatch(layout = Layout.BASELINE),
        )
        val cards = place(SpecialIds.TRIO, full).moved(0, 2).cards
        val settings = FieldConfig::class.java.declaredFields
            .filterNot { Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }
        assertTrue(settings.map { it.name }.containsAll(moves))
        for (setting in settings) {
            val (given, unset) = setting.get(full) to setting.get(fresh)
            assertNotEquals("${setting.name}: give it a value here", unset, given)
            val now = setting.get(cards[0]) to setting.get(cards[2])
            val expected = if (setting.name in moves) unset to given else given to unset
            assertEquals(setting.name, expected, now)
        }
    }

    @Test
    fun theCardsShownAndTheZonesFollowFromTheKind() {
        val cards = arrayOf(rate, power, single)
        for (kind in listOf(null, SpecialIds.TRIO, SpecialId("dial"))) {
            assertEquals("$kind", cards.toList(), place(kind, *cards).shown)
            assertEquals("$kind", null, place(kind, *cards).zoneKind)
        }
        assertEquals(listOf(rate), place(SpecialIds.HEART_RATE, *cards).shown)
        assertEquals(ZoneKind.HR, place(SpecialIds.HEART_RATE).zoneKind)
        assertEquals(listOf(rate), place(SpecialIds.POWER, *cards).shown)
        assertEquals(ZoneKind.POWER, place(SpecialIds.POWER).zoneKind)
    }

    /** One setting is forced per kind: Header for cards, the bar for one value. */
    @Test
    fun aKindForcesOneSettingOfTheStyle() {
        for (layout in Layout.entries) for (look in ZoneLook.entries) {
            val style = StyleSettings(layout = layout, zoneLook = look, zoneNumber = false)
            for (kind in listOf(SpecialIds.TRIO, null, SpecialId("dial"))) {
                assertEquals(style.copy(layout = Layout.HEADER), style.asSpecial(kind))
            }
            for (kind in listOf(SpecialIds.HEART_RATE, SpecialIds.POWER)) {
                assertEquals(style.copy(zoneLook = ZoneLook.BAR), style.asSpecial(kind))
            }
        }
    }
}
