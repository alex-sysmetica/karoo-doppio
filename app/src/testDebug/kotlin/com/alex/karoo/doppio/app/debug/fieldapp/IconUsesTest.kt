package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesEn
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconUsesTest {
    private val uses = IconUses()

    /** Every constant of IconIds. A value class constant is a static String field on the JVM. */
    private val ids: List<IconId> = IconIds::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        .map { field ->
            field.isAccessible = true
            IconId(field.get(null) as String)
        }

    private fun use(name: String, tag: String = "") = IconUse(name, tag, inCatalogue = true)

    @Test
    fun maxSpeedDrawsItsTopIconPerCategoryAndAtTheTop() {
        assertEquals(
            listOf(use("MAX SPEED", "Per category and Top")),
            uses.of(IconIds.SP_TR_MAX_SPEED),
        )
        assertEquals(listOf(use("MAX SPEED", "Bottom")), uses.of(IconIds.SP_BRC75_MAX_SPEED))
        assertEquals(
            listOf(use("TIME TO SUNSET", "Per category and Bottom")),
            uses.of(IconIds.NV_TSUN_ARR_BR),
        )
        assertEquals(listOf(use("TIME TO SUNSET", "Top")), uses.of(IconIds.NV_TSUN_ARR_TR))
    }

    @Test
    fun theBoltListsEveryValueThatDrawsIt() {
        assertEquals(
            listOf(use("POWER"), use("3S POWER"), use("10S POWER"), use("POWER ZONE")),
            uses.of(IconIds.BOLT),
        )
        assertEquals(listOf(use("HR"), use("HR ZONE")), uses.of(IconIds.HR_HEART))
        assertEquals("POWER; 3S POWER; 10S POWER; POWER ZONE", uses.text(IconIds.BOLT))
    }

    @Test
    fun theLapAverageBarNamesBarOffAndBarOn() {
        assertEquals(
            listOf(use("LAP AVG POWER", "bar off"), use("LAP NP")),
            uses.of(IconIds.LS_BADGE_BOLT),
        )
        assertEquals(listOf(use("LAP AVG SPEED", "bar on")), uses.of(IconIds.LS_BADGE_AVG_SPEED))
        assertEquals("LAP AVG POWER, bar off; LAP NP", uses.text(IconIds.LS_BADGE_BOLT))
    }

    @Test
    fun aValueDrawnInEveryPlaceNeedsNoTag() {
        assertEquals(listOf(use("TARGET HR")), uses.of(IconIds.WK_TGT_MOD_14_BR_HEART))
        assertEquals(
            listOf(use("TARGET POWER", "Per category and Top")),
            uses.of(IconIds.WK_TGT_MOD_14_TR_BOLT),
        )
    }

    @Test
    fun aChoiceNoValueUsesYetIsNamedByItsWords() {
        assertEquals(
            listOf(IconUse("MIN SPEED", "Per category and Top", inCatalogue = false)),
            uses.of(IconIds.SP_TR_MIN_SPEED),
        )
        assertEquals(
            listOf(IconUse("MAX HR", "Per category and Bottom", inCatalogue = false)),
            uses.of(IconIds.SP_BR_MAX_HEART),
        )
        assertEquals(
            listOf(IconUse("MAX HR", "Top", inCatalogue = false)),
            uses.of(IconIds.SP_TR_MAX_HEART),
        )
    }

    @Test
    fun theWordsOfAChoiceAreItsFieldNameWhereItHasOne() {
        for (choice in IconUses.CHOICES) {
            val name = runCatching { FieldNamesEn.name(FieldNameId(choice.value)).full }
            if (name.isSuccess) {
                assertEquals(choice.value, name.getOrThrow(), IconUses.words(choice))
            }
        }
        assertEquals("MAX CADENCE", IconUses.words(IconIds.MAX_CADENCE))
    }

    @Test
    fun thePlaceholderAndWindHaveTheirOwnWords() {
        assertEquals(
            listOf(IconUse("Doppio glyph", "a field with no value yet", inCatalogue = false)),
            uses.of(IconIds.DP_GLYPH),
        )
        assertEquals(
            listOf(IconUse("wind", "used by no value", inCatalogue = false)),
            uses.of(IconIds.WIND),
        )
    }

    @Test
    fun everyOtherDrawingIsDrawnByAValueOrAChoice() {
        for (id in IconFamilies.ids - setOf(IconIds.DP_GLYPH, IconIds.WIND)) {
            val caption = uses.of(id)
            assertTrue(id.value, caption.isNotEmpty())
            assertTrue(id.value, caption.none { it.tag == IconUses.NO_VALUE })
        }
        val outside = IconFamilies.ids.filter { id -> uses.of(id).none { it.inCatalogue } }
        assertEquals(14, outside.size)
    }

    @Test
    fun theChoicesAreEveryChoiceIdOfTheTables() {
        val choices = ids.filter { IconChoicesGen.of(it) != null }
        assertEquals(choices, IconUses.CHOICES)
    }

    @Test
    fun theCatalogueOrderComesFirst() {
        val named = ValueTableGen.rows.map { FieldNamesEn.name(it.fieldName).full }
        val pastCheck = uses.of(IconIds.LS_PAST_CHECK_BOLT).map { it.name }
        assertEquals(listOf("LAST LAP POWER", "LAST LAP NP"), pastCheck)
        assertTrue(named.indexOf(pastCheck[0]) < named.indexOf(pastCheck[1]))
        assertFalse(uses.of(IconIds.LS_PAST_CHECK_BOLT).any { it.tag.isNotEmpty() })
    }

    @Test
    fun theNameOfAnExampleIsItsFirstValue() {
        assertEquals("AVG SPEED", uses.name(IconIds.AC_AVG_TIPS_SPEED))
        assertEquals("LAP AVG SPEED", uses.name(IconIds.LS_BADGE_SPEED))
        assertEquals("LAP #", uses.name(IconIds.LS_NO_HASH))
    }
}
