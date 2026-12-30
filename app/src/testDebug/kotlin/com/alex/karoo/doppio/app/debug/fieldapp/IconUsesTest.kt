package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesEn
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.HeaderIconIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconUsesTest {
    private val header = IconUses(IconSet.HEADER)
    private val baseline = IconUses(IconSet.BASELINE)
    private val both = listOf(header, baseline)

    private fun use(name: String, tag: String = "") = IconUse(name, tag, inCatalogue = true)

    private fun unused(name: String) = IconUse(name, "no value yet", inCatalogue = false)

    @Test
    fun aMarkIsNamedByItsValueAlone() {
        for (uses in both) {
            assertEquals(listOf(use("MAX SPEED")), uses.of(IconIds.SP_TR_MAX_SPEED))
            assertEquals(listOf(use("TIME TO SUNSET")), uses.of(IconIds.NV_TSUN_ARR_TR))
            assertEquals(listOf(use("TARGET HR")), uses.of(IconIds.WK_TGT_MOD_14_BR_HEART))
        }
    }

    @Test
    fun theBoltListsEveryValueThatDrawsIt() {
        val power = listOf(use("POWER"), use("3S POWER"), use("10S POWER"), use("NP"))
        for (uses in both) assertEquals(power, uses.of(IconIds.BOLT))
        assertEquals("POWER; 3S POWER; 10S POWER; NP", header.text(IconIds.BOLT))
    }

    @Test
    fun aZoneHasAnIconOfItsOwnInBothStyles() {
        for (uses in both) {
            assertEquals(listOf(use("HR ZONE")), uses.of(HeaderIconIds.ZONE_HEART))
            assertEquals(listOf(use("POWER ZONE")), uses.of(HeaderIconIds.ZONE_BOLT))
            assertEquals(listOf(use("HR")), uses.of(IconIds.HR_HEART))
        }
    }

    @Test
    fun theLapAverageBarNamesBarOffAndBarOn() {
        for (uses in both) {
            assertEquals(
                listOf(use("LAP AVG POWER", "bar off"), use("LAP NP")),
                uses.of(IconIds.LS_BADGE_BOLT),
            )
            assertEquals(
                listOf(use("LAP AVG SPEED", "bar on")),
                uses.of(IconIds.LS_BADGE_AVG_SPEED),
            )
        }
        assertEquals("LAP AVG POWER, bar off; LAP NP", header.text(IconIds.LS_BADGE_BOLT))
    }

    @Test
    fun anIconNoValueUsesYetIsNamedByItsChoice() {
        for (uses in both) {
            assertEquals(listOf(unused("MIN SPEED")), uses.of(IconIds.SP_TR_MIN_SPEED))
            assertEquals(listOf(unused("MAX HR")), uses.of(IconIds.SP_TR_MAX_HEART))
            assertEquals(listOf(unused("WIND")), uses.of(IconIds.WIND))
        }
        for (uses in both) {
            val outside = IconFamilies.icons
                .filter { icon -> uses.of(icon).none { it.inCatalogue } }
            assertEquals(8, outside.size)
            assertTrue(outside.containsAll(listOf(IconIds.DP_GLYPH, IconIds.WIND)))
        }
    }

    @Test
    fun theWordsOfAChoiceAreItsFieldNameWhereItHasOne() {
        for (choice in IconUses.CHOICES) {
            val name = runCatching { FieldNamesEn.name(FieldNameId(choice.value)).full }
            val words = header.of(IconId(choice.value.let { header.drawn(it) })).single().name
            assertEquals(choice.value.replace('_', ' ').uppercase(), words)
            if (name.isSuccess) assertEquals(name.getOrThrow(), words)
        }
    }

    /** The icon of the page a choice id stands for. */
    private fun IconUses.drawn(choice: String): String = IconFamilies.icons
        .single { IconSet.HEADER.drawing(it) == IconSet.HEADER.place(IconId(choice), false) }.value

    @Test
    fun thePlaceholderHasItsOwnWordsAndItsField() {
        val glyph = IconUse("Doppio glyph", "a field with no value yet", inCatalogue = false)
        for (uses in both) {
            assertEquals(listOf(glyph), uses.of(IconIds.DP_GLYPH))
            assertEquals(MainState.UNSET, uses.example(IconIds.DP_GLYPH)!!.pick.mainState)
        }
    }

    @Test
    fun anIconIsTheMainValueOfItsFieldAndAZonesTheSecond() {
        val max = header.example(IconIds.SP_TR_MAX_SPEED)!!
        assertEquals(SlotPick(ValueIds.MAX_SPEED, ValueIds.HEART_RATE), max.pick)
        val plain = header.example(IconIds.BOLT)!!
        assertEquals(SlotPick(ValueIds.POWER, ValueIds.SPEED), plain.pick)
        for (uses in both) {
            val heart = uses.example(HeaderIconIds.ZONE_HEART)!!
            assertEquals(SlotPick(ValueIds.SPEED, ValueIds.HR_ZONE), heart.pick)
            val bolt = uses.example(HeaderIconIds.ZONE_BOLT)!!
            assertEquals(SlotPick(ValueIds.SPEED, ValueIds.POWER_ZONE), bolt.pick)
        }
    }

    @Test
    fun theFieldOfALapAverageHasItsBarAsTheIconDoes() {
        assertTrue(baseline.example(IconIds.LS_BADGE_AVG_SPEED)!!.lapAvgBar)
        assertFalse(baseline.example(IconIds.LS_BADGE_SPEED)!!.lapAvgBar)
        assertNull(baseline.example(IconIds.SP_TR_MIN_SPEED))
    }
}
