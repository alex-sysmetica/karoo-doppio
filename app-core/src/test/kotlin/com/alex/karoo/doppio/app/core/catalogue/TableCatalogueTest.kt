package com.alex.karoo.doppio.app.core.catalogue

import com.alex.karoo.doppio.app.core.catalogue.gen.GroupIds
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.model.GroupId
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.ValueId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The queries over the catalogue's tables, and over small tables with rows those do not have. */
class TableCatalogueTest {
    private val shipped = TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)

    // The small tables: one speed value for every role, and one that is not offered.

    private val both = row("BOTH", Role.BOTH, tags = listOf(GroupIds.TIME))
    private val mainOnly = row("MAIN_ONLY", Role.MAIN_ONLY, tags = listOf(GroupIds.TIME))
    private val secondOnly = row("SECOND_ONLY", Role.SECOND_ONLY, tags = listOf(GroupIds.TIME))
    private val retired = row("RETIRED", Role.BOTH, tags = listOf(GroupIds.TIME), offered = false)
    private val ownTag = row("OWN_TAG", Role.BOTH, tags = listOf(GroupIds.SPEED))
    private val small = TableCatalogue(
        object : ValueTable {
            override val rows = listOf(secondOnly, both, retired, mainOnly, ownTag)
        },
        GroupTableGen,
        object : HouseBlendTable {
            override val rows = listOf(
                blend(both, retired),
                blend(mainOnly, secondOnly),
                blend(retired, both),
                blend(both, secondOnly),
            )
        },
    )

    @Test
    fun theValuesAreTheOfferedRowsInTableOrder() {
        assertEquals(listOf(secondOnly, both, mainOnly, ownTag), small.values)
        assertEquals(ValueTableGen.rows.filter { it.offered }, shipped.values)
    }

    @Test
    fun aStoredIdThatIsNotOfferedIsStillFound() {
        assertSame(retired, small.byId(retired.id))
        for (row in ValueTableGen.rows) assertSame(row, shipped.byId(row.id))
    }

    @Test
    fun anIdOfAnotherBuildIsNotFound() {
        assertNull(shipped.byId(ValueId("doppio:NOT_YET_INVENTED")))
    }

    @Test
    fun aPickerGroupHoldsWhatMayFillTheRole() {
        assertEquals(listOf(both, mainOnly, ownTag), small.inGroup(GroupIds.SPEED, PickRole.MAIN))
        assertEquals(
            listOf(secondOnly, both, ownTag),
            small.inGroup(GroupIds.SPEED, PickRole.SECOND),
        )
        assertEquals(emptyList<ValueDef>(), small.inGroup(GroupIds.POWER, PickRole.MAIN))
    }

    @Test
    fun aZoneIsOfferedAsTheSecondValueOnly() {
        val power = shipped.inGroup(GroupIds.POWER, PickRole.SECOND).map { it.id }
        assertTrue(ValueIds.POWER_ZONE in power)
        assertEquals(
            power - ValueIds.POWER_ZONE,
            shipped.inGroup(GroupIds.POWER, PickRole.MAIN).map { it.id },
        )
    }

    @Test
    fun theGroupsTogetherHoldEveryValueOnce() {
        val byGroup = shipped.groups.flatMap { shipped.inGroup(it.id, PickRole.SECOND) }
        assertEquals(shipped.values, byGroup)
    }

    @Test
    fun aTagFindsWhatMayFillTheRoleInTheOtherGroups() {
        assertEquals(listOf(both, mainOnly), small.tagged(GroupIds.TIME, PickRole.MAIN))
        assertEquals(listOf(secondOnly, both), small.tagged(GroupIds.TIME, PickRole.SECOND))
        assertEquals(
            "a value tagged with its own group is in that group already",
            emptyList<ValueDef>(),
            small.tagged(GroupIds.SPEED, PickRole.MAIN),
        )
    }

    /** Every filter chip that finds values of other groups, in the order it shows them. */
    @Test
    fun theTagsOfTheShippedValues() {
        val expected = mapOf(
            GroupIds.SPEED to listOf(
                ValueIds.DOPPIO_CLIMB_AVG_SPEED,
                ValueIds.AVERAGE_SPEED_LAP, ValueIds.MAX_SPEED_LAP, ValueIds.AVERAGE_SPEED_LAST_LAP,
            ),
            GroupIds.POWER to listOf(
                ValueIds.POWER_LAP, ValueIds.MAX_POWER_LAP, ValueIds.NORMALIZED_POWER_LAP,
                ValueIds.POWER_TO_WEIGHT_LAP, ValueIds.AVERAGE_POWER_LAST_LAP,
                ValueIds.NORMALIZED_POWER_LAST_LAP, ValueIds.POWER_TO_WEIGHT_LAST_LAP,
            ),
            GroupIds.HEART_RATE to listOf(
                ValueIds.AVERAGE_LAP_HR, ValueIds.MAX_HR_LAP, ValueIds.AVERAGE_HR_LAST_LAP,
            ),
            GroupIds.CADENCE to listOf(
                ValueIds.CADENCE_LAP, ValueIds.MAX_CADENCE_LAP, ValueIds.AVERAGE_CADENCE_LAST_LAP,
            ),
            GroupIds.CLIMB to listOf(
                ValueIds.DOPPIO_AUTO_CLIMB_TO_POI_OR_DEST, ValueIds.DOPPIO_AUTO_CLIMB_TO_POI,
                ValueIds.DOPPIO_ASCENT_TO_POI, ValueIds.DOPPIO_DESCENT_TO_POI,
                ValueIds.AVERAGE_VERTICAL_SPEED_LAP, ValueIds.ELEVATION_GAIN_LAP,
                ValueIds.ELEVATION_LOSS_LAP, ValueIds.MIN_ELEVATION_LAP, ValueIds.MAX_ELEVATION_LAP,
                ValueIds.AVERAGE_ELEVATION_LAP, ValueIds.ELEVATION_GAIN_LAST_LAP,
                ValueIds.ELEVATION_LOSS_LAST_LAP,
            ),
            GroupIds.DISTANCE to listOf(
                ValueIds.DOPPIO_AUTO_TO_POI_OR_DEST, ValueIds.DISTANCE_TO_DESTINATION,
                ValueIds.DOPPIO_TO_POI, ValueIds.DISTANCE_LAP, ValueIds.DISTANCE_LAP_LAST_LAP,
            ),
            GroupIds.NAVIGATION to listOf(
                ValueIds.DOPPIO_AUTO_CLIMB_LEFT, ValueIds.ELEVATION_REMAINING,
                ValueIds.DESCENT_REMAINING,
            ),
            GroupIds.TIME to listOf(
                ValueIds.DOPPIO_ETA_AT_TOP, ValueIds.TIME_TO_DESTINATION, ValueIds.TIME_OF_ARRIVAL,
                ValueIds.DOPPIO_TIME_TO_POI, ValueIds.DOPPIO_ETA_AT_POI, ValueIds.ELAPSED_TIME_LAP,
                ValueIds.ELAPSED_TIME_LAST_LAP,
            ),
            GroupIds.LAP to listOf(
                ValueIds.AVERAGE_CORE_TEMP_LAP, ValueIds.MAX_CORE_TEMP_LAP,
                ValueIds.AVERAGE_SKIN_TEMP_LAP, ValueIds.MAX_SKIN_TEMP_LAP,
            ),
        )
        for (group in shipped.groups) {
            assertEquals(
                group.id.value,
                expected[group.id].orEmpty(),
                shipped.tagged(group.id, PickRole.MAIN).map { it.id },
            )
        }
    }

    @Test
    fun theGroupsAndTheBlendCategoriesAreTheTables() {
        assertEquals(GroupTableGen.groups, shipped.groups)
        assertEquals(GroupTableGen.blendCategories, shipped.blendCategories)
    }

    /** The filter Auto-switch (KE-184) finds the values and the blends that switch. */
    @Test
    fun theFilterAutoSwitchFindsWhatSwitches() {
        val chip = shipped.autoSwitch
        assertEquals(GroupTableGen.autoSwitch, chip)
        val autos = listOf(
            ValueIds.DOPPIO_AUTO_CLIMB_LEFT, ValueIds.DOPPIO_AUTO_SUN,
            ValueIds.DOPPIO_AUTO_TIME_TO_SUN, ValueIds.DOPPIO_AUTO_TO_POI_OR_DEST,
            ValueIds.DOPPIO_AUTO_CLIMB_TO_POI_OR_DEST, ValueIds.DOPPIO_AUTO_CLIMB_TO_POI,
        )
        for (role in PickRole.entries) {
            assertEquals("$role", autos, shipped.tagged(chip.id, role).map { it.id })
        }
        assertEquals(
            listOf(
                ValueIds.DOPPIO_AUTO_CLIMB_LEFT to ValueIds.ELEVATION_GAIN,
                ValueIds.DOPPIO_AUTO_CLIMB_LEFT to ValueIds.DISTANCE_TO_TOP,
                ValueIds.DOPPIO_AUTO_TO_POI_OR_DEST to ValueIds.DISTANCE,
                ValueIds.DOPPIO_TO_POI to ValueIds.DOPPIO_AUTO_CLIMB_TO_POI,
                ValueIds.DOPPIO_AUTO_CLIMB_TO_POI to ValueIds.DOPPIO_AUTO_CLIMB_LEFT,
                ValueIds.TIME_OF_ARRIVAL to ValueIds.DOPPIO_AUTO_SUN,
                ValueIds.DOPPIO_AUTO_TIME_TO_SUN to ValueIds.TIME_TO_DESTINATION,
            ),
            shipped.blends.filter(shipped::isAuto).map { it.main to it.second },
        )
    }

    /** The filters Workout and Lap find the blends with a value of that picker group. */
    @Test
    fun theFiltersOfTheBlendsFindTheirGroups() {
        assertEquals(listOf(GroupIds.WORKOUT, GroupIds.LAP), shipped.blendFilters.map { it.id })
        val found = shipped.blendFilters.associate { filter ->
            filter.id to shipped.blends.withIndex()
                .filter { shipped.finds(filter, it.value) }.map { it.index }
        }
        assertEquals(
            mapOf(
                GroupIds.WORKOUT to listOf(10, 14, 44),
                GroupIds.LAP to listOf(1, 2, 7, 8, 13, 16, 38, 39),
            ),
            found,
        )
        for (category in shipped.blendCategories) {
            assertTrue(shipped.blends.none { shipped.finds(category, it) })
        }
    }

    /** One field takes no auto-switch value beside one of its two sides, whichever is first. */
    @Test
    fun anAutoSwitchValueOverlapsItsTwoSides() {
        val sun = ValueIds.DOPPIO_AUTO_SUN
        val pairs = listOf(sun to ValueIds.SUNRISE, sun to ValueIds.SUNSET, sun to sun)
        for ((a, b) in pairs) assertTrue("$a $b", shipped.overlap(a, b) && shipped.overlap(b, a))
        val free = listOf(ValueIds.TIME_TO_SUNSET, ValueIds.DOPPIO_AUTO_TIME_TO_SUN, ValueIds.SPEED)
        for (id in free) assertFalse("$id", shipped.overlap(sun, id) || shipped.overlap(id, sun))
        assertFalse(shipped.overlap(ValueIds.SUNRISE, ValueIds.SUNSET))
        for (blend in shipped.blends) {
            assertFalse("$blend", shipped.overlap(blend.main, blend.second))
        }
    }

    /** A side that switches itself counts with its own sides: the field may show any of them. */
    @Test
    fun anAutoSwitchValueOverlapsTheSidesOfItsSides() {
        val climb = ValueIds.DOPPIO_AUTO_CLIMB_TO_POI_OR_DEST
        val way = ValueIds.DOPPIO_AUTO_TO_POI_OR_DEST
        val climbs = setOf(
            ValueIds.DOPPIO_ASCENT_TO_POI, ValueIds.DOPPIO_DESCENT_TO_POI,
            ValueIds.ELEVATION_REMAINING, ValueIds.DESCENT_REMAINING,
        )
        assertEquals(climbs, shipped.shownBy(climb))
        val ways = setOf(ValueIds.DOPPIO_TO_POI, ValueIds.DISTANCE_TO_DESTINATION)
        assertEquals(ways, shipped.shownBy(way))
        assertEquals(setOf(ValueIds.SPEED), shipped.shownBy(ValueIds.SPEED))
        val taken = mapOf(
            climb to climbs + climb + ValueIds.DOPPIO_AUTO_CLIMB_TO_POI +
                ValueIds.DOPPIO_AUTO_CLIMB_LEFT,
            way to ways + way,
        )
        for ((id, others) in taken) for (row in shipped.values) {
            assertEquals("$id ${row.id}", row.id in others, shipped.overlap(id, row.id))
            assertEquals("${row.id} $id", row.id in others, shipped.overlap(row.id, id))
        }
    }

    @Test
    fun aBlendOfAValueThatIsNotOfferedIsNotOffered() {
        assertEquals(listOf(blend(mainOnly, secondOnly), blend(both, secondOnly)), small.blends)
        assertNull(small.blendOf(both.id, retired.id))
        assertEquals(HouseBlendTableGen.rows, shipped.blends)
    }

    @Test
    fun everyHouseBlendIsFoundByItsPair() {
        for (blend in shipped.blends) assertSame(blend, shipped.blendOf(blend.main, blend.second))
    }

    @Test
    fun aFieldWithOneValueIsNoHouseBlend() {
        assertNull(shipped.blendOf(ValueIds.SPEED, null))
        assertNull(shipped.blendOf(null, ValueIds.AVERAGE_SPEED))
        assertNull(shipped.blendOf(null, null))
    }

    @Test
    fun aReversedPairIsAnotherBlendOrNone() {
        assertNull(shipped.blendOf(ValueIds.AVERAGE_SPEED, ValueIds.SPEED))
        val there = blend(both, mainOnly)
        val back = blend(mainOnly, both)
        val two = TableCatalogue(
            object : ValueTable {
                override val rows = listOf(both, mainOnly)
            },
            GroupTableGen,
            object : HouseBlendTable {
                override val rows = listOf(there, back)
            },
        )
        assertSame(there, two.blendOf(both.id, mainOnly.id))
        assertSame(back, two.blendOf(mainOnly.id, both.id))
    }

    private fun row(id: String, role: Role, tags: List<GroupId>, offered: Boolean = true) =
        ValueTableGen.rows.first { it.id == ValueIds.SPEED }
            .copy(id = ValueId(id), role = role, tags = tags, offered = offered)

    private fun blend(main: ValueDef, second: ValueDef) =
        HouseBlendTableGen.rows.first().copy(main = main.id, second = second.id)
}
