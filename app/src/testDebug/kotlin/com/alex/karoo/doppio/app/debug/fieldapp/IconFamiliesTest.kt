package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.HeaderIconIds
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconFamiliesTest {
    /** Every constant of IconIds. A value class constant is a static String field on the JVM. */
    private val ids: List<IconId> = IconIds::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        .map { field ->
            field.isAccessible = true
            IconId(field.get(null) as String)
        }

    @Test
    fun everyIconStandsInExactlyOneFamily() {
        val icons = ids.filter { IconChoicesGen.of(it) == null }.toSet()
        assertEquals(105, icons.size)
        assertEquals(107, IconFamilies.icons.size)
        assertEquals(icons + IconFamily.ZONES.keys, IconFamilies.icons.toSet())
    }

    /** Each sub-page shows its style's whole table and every plain drawing, and nothing else. */
    @Test
    fun theDrawingsAreTheStylesOwnAndThePlainOnes() {
        val plain = ids.filter { IconPathsGen.of(it) != null }.toSet()
        assertEquals(43, plain.size)
        assertEquals(
            plain + HeaderIconsGen.all.map { it.id },
            IconFamilies.icons.map(IconSet.HEADER::drawing).toSet(),
        )
        assertEquals(
            plain + BaselineIconsGen.all.map { it.id },
            IconFamilies.icons.map(IconSet.BASELINE::drawing).toSet(),
        )
    }

    @Test
    fun thirteenFamiliesInThePickersOrder() {
        assertEquals(
            listOf(
                "Speed", "Power", "Heart rate", "Cadence", "Elevation", "Climb",
                "Distance and places", "Time", "Sun", "Temperature", "Battery",
                "Workout and lap number", "Placeholder and wind",
            ),
            IconFamily.entries.map { it.title },
        )
        assertEquals(
            listOf(9, 13, 10, 8, 5, 16, 6, 12, 4, 16, 3, 3, 2),
            IconFamily.entries.map { it.icons.size },
        )
    }

    @Test
    fun eachFamilyStartsWithItsPlainIconAndEndsWithThoseNoValueUses() {
        val uses = IconUses(IconSet.BASELINE)
        for (family in IconFamily.entries - IconFamily.OTHER) {
            val icons = family.icons
            assertTrue(family.title, LegendMarks.kinds(icons.first()).isEmpty() ||
                family == IconFamily.WORKOUT)
            val used = icons.map { icon -> uses.of(icon).any { it.inCatalogue } }
            assertEquals(family.title, used.sortedDescending(), used)
        }
    }

    @Test
    fun theIconsAreNumberedFromOneInPageOrder() {
        assertEquals((1..107).toList(), IconFamilies.icons.map { IconFamilies.number(it) })
        assertEquals(1, IconFamilies.number(IconIds.SPEED))
        assertEquals(10, IconFamilies.number(IconIds.BOLT))
        assertEquals(11, IconFamilies.number(HeaderIconIds.ZONE_BOLT))
        assertEquals(107, IconFamilies.number(IconIds.WIND))
    }

    @Test
    fun anIdOffThePageHasNoFamilyAndNoNumber() {
        assertNull(IconFamilies.of(IconIds.MAX_SPEED))
        assertNull(IconFamilies.of(IconId("")))
        val failed = runCatching { IconFamilies.number(IconIds.MAX_SPEED) }.exceptionOrNull()
        assertTrue(failed is IllegalArgumentException)
    }
}
