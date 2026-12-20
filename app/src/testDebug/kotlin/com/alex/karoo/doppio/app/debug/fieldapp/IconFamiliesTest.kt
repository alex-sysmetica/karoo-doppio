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
    fun everyIconStandsInExactlyOneFamilyOfEachStyle() {
        val icons = ids.filter { IconChoicesGen.of(it) == null }.toSet()
        assertEquals(87, icons.size)
        val baseline = IconFamilies.icons(IconSet.BASELINE)
        assertEquals(87, baseline.size)
        assertEquals(icons, baseline.toSet())
        val header = IconFamilies.icons(IconSet.HEADER)
        assertEquals(88, header.size)
        assertEquals(icons + HeaderIconIds.ZONE_HEART, header.toSet())
    }

    /** Each sub-page shows its style's whole table and every plain drawing, and nothing else. */
    @Test
    fun theDrawingsAreTheStylesOwnAndThePlainOnes() {
        val plain = ids.filter { IconPathsGen.of(it) != null }.toSet()
        assertEquals(39, plain.size)
        assertEquals(
            plain + HeaderIconsGen.all.map { it.id },
            IconFamilies.icons(IconSet.HEADER).map(IconSet.HEADER::drawing).toSet(),
        )
        assertEquals(
            plain + BaselineIconsGen.all.map { it.id },
            IconFamilies.icons(IconSet.BASELINE).map(IconSet.BASELINE::drawing).toSet(),
        )
    }

    @Test
    fun twelveFamiliesInThePickersOrder() {
        assertEquals(
            listOf(
                "Speed", "Power", "Heart rate", "Cadence", "Elevation", "Climb",
                "Distance and places", "Time", "Sun", "Battery", "Workout and lap number",
                "Placeholder and wind",
            ),
            IconFamily.entries.map { it.title },
        )
        assertEquals(
            listOf(8, 12, 10, 8, 5, 15, 6, 12, 4, 3, 3, 2),
            IconFamily.entries.map { it.ids(IconSet.HEADER).size },
        )
        assertEquals(9, IconFamily.HEART_RATE.ids(IconSet.BASELINE).size)
    }

    @Test
    fun eachFamilyStartsWithItsPlainIconAndEndsWithThoseNoValueUses() {
        val uses = IconUses(IconSet.BASELINE)
        for (family in IconFamily.entries - IconFamily.OTHER) {
            val icons = family.ids(IconSet.BASELINE)
            assertTrue(family.title, LegendMarks.kinds(icons.first()).isEmpty() ||
                family == IconFamily.WORKOUT)
            val used = icons.map { icon -> uses.of(icon).any { it.inCatalogue } }
            assertEquals(family.title, used.sortedDescending(), used)
        }
    }

    /** One number for one icon in both styles; Baseline leaves out the zone heart's. */
    @Test
    fun theIconsAreNumberedFromOneInPageOrder() {
        val header = IconFamilies.icons(IconSet.HEADER)
        assertEquals((1..88).toList(), header.map { IconFamilies.number(it) })
        assertEquals(1, IconFamilies.number(IconIds.SPEED))
        assertEquals(9, IconFamilies.number(IconIds.BOLT))
        assertEquals(88, IconFamilies.number(IconIds.WIND))
        val zone = IconFamilies.number(HeaderIconIds.ZONE_HEART)
        assertEquals(
            (1..88) - zone,
            IconFamilies.icons(IconSet.BASELINE).map { IconFamilies.number(it) },
        )
    }

    @Test
    fun anIdOffThePageHasNoFamilyAndNoNumber() {
        assertNull(IconFamilies.of(IconIds.MAX_SPEED))
        assertNull(IconFamilies.of(IconId("")))
        val failed = runCatching { IconFamilies.number(IconIds.MAX_SPEED) }.exceptionOrNull()
        assertTrue(failed is IllegalArgumentException)
    }
}
