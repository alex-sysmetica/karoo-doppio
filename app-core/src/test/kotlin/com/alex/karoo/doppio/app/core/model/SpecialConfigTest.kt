package com.alex.karoo.doppio.app.core.model

import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
