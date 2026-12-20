package com.alex.karoo.doppio.app.core.field.gen

import com.alex.karoo.doppio.app.core.field.IconChoice
import com.alex.karoo.doppio.app.core.field.place
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** The rows the part `icons` generates into IconChoices.kt. */
class IconChoicesGenTest {
    /** Every constant of IconIds. A value class constant is a static String field on the JVM. */
    private val ids: List<IconId> = IconIds::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        .map { field ->
            field.isAccessible = true
            IconId(field.get(null) as String)
        }

    private val choices: List<Pair<IconId, IconChoice>> =
        ids.mapNotNull { id -> IconChoicesGen.of(id)?.let { id to it } }

    @Test
    fun sixteenChoiceIdsElevenOfThemMarksAndFiveBars() {
        assertEquals(16, choices.size)
        assertEquals(11, choices.count { it.second is IconChoice.Marks })
        assertEquals(5, choices.count { it.second is IconChoice.Bar })
    }

    @Test
    fun everyChoiceStandsForDrawingsWithInkAndHasNoInkItself() {
        for ((id, choice) in choices) {
            val drawn = when (choice) {
                is IconChoice.Marks -> listOf(choice.perCategory, choice.top, choice.bottom)
                is IconChoice.Bar -> listOf(choice.off, choice.on)
            }
            for (d in drawn) {
                assertNotNull("${id.value}: ${d.value}", IconInkGen.of(d))
                assertNull("${id.value}: ${d.value}", IconChoicesGen.of(d))
            }
            assertNull(id.value, IconInkGen.of(id))
        }
    }

    /** Every mark has one place (KE-145): MAX HR's drawing at the top, never the one below. */
    @Test
    fun maxHrIsItsTopDrawing() {
        for (bar in listOf(false, true)) {
            assertEquals(IconIds.SP_TR_MAX_HEART, IconChoicesGen.place(IconIds.MAX_HR, bar))
        }
    }

    @Test
    fun lapAvgPowerTakesTheBarOnlyWhenItIsOn() {
        val icon = IconIds.LAP_AVG_POWER
        assertEquals(IconIds.LS_BADGE_AVG_BOLT, IconChoicesGen.place(icon, lapAvgBar = true))
        assertEquals(IconIds.LS_BADGE_BOLT, IconChoicesGen.place(icon, lapAvgBar = false))
    }

    @Test
    fun aDrawingIsNoChoiceTargetHrIncluded() {
        assertNull(IconChoicesGen.of(IconIds.SPEED))
        assertNull(IconChoicesGen.of(IconIds.WK_TGT_MOD_14_BR_HEART))
        assertNull(IconChoicesGen.of(IconId("")))
    }
}
