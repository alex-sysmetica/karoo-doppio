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
    fun eighteenChoiceIdsElevenOfThemMarksAndSevenBars() {
        assertEquals(18, choices.size)
        assertEquals(11, choices.count { it.second is IconChoice.Mark })
        assertEquals(7, choices.count { it.second is IconChoice.Bar })
    }

    @Test
    fun everyChoiceStandsForMarkedIconsBothStylesDraw() {
        for ((id, choice) in choices) {
            val icons = when (choice) {
                is IconChoice.Mark -> listOf(choice.icon)
                is IconChoice.Bar -> listOf(choice.off, choice.on)
            }
            for (icon in icons) {
                assertNotNull("${id.value}: ${icon.value}", HeaderIconsGen.of(icon))
                assertNotNull("${id.value}: ${icon.value}", BaselineIconsGen.of(icon))
                assertNull("${id.value}: ${icon.value}", IconChoicesGen.of(icon))
            }
        }
    }

    /** Every mark has one place, so MAX HR has one icon (KE-145). */
    @Test
    fun maxHrIsOneIcon() {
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
