package com.alex.karoo.doppio.app.core.catalogue

import com.alex.karoo.doppio.app.core.catalogue.gen.GroupIds
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.IconChoice
import com.alex.karoo.doppio.app.core.field.LegendInk
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.place
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.GroupId
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.derived.DerivedIds
import com.alex.karoo.doppio.app.core.values.derived.DerivedTable
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every offered value has a name and a field name in every language, one icon that has ink with
 * and without the lap average bar, a format and a sample, and the groups and the house blends fit
 * the values.
 */
class CatalogueCompletenessTest {
    /** The ink of every drawing a field is painted with. */
    private val ink = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen)

    private val offered = ValueTableGen.rows.filter { it.offered }
    private val groups = GroupTableGen.groups
    private val categories = GroupTableGen.blendCategories

    @Test
    fun theCatalogueHoldsTheOfferedSet() {
        assertEquals("offered values", 103, offered.size)
        assertEquals("picker groups", 12, groups.size)
        assertEquals("blend categories", 10, categories.size)
        assertEquals("house blends", 57, HouseBlendTableGen.rows.size)
    }

    @Test
    fun everyValueIsNamedInEveryLanguage() {
        for (lang in StringTables.langs) {
            val strings = StringTables.strings(lang)
            val names = StringTables.fieldNames(lang)
            for (row in offered) {
                val where = "${lang.value} ${row.id.value}"
                assertTrue("$where: the name", strings[row.name].isNotBlank())
                assertTrue("$where: the field name", names.name(row.fieldName).full.isNotBlank())
            }
        }
    }

    /** An auto-switch value has its own name in the lists, and none of its own on a field. */
    @Test
    fun noTwoValuesShareANameOrAFieldName() {
        assertEquals(offered.size, offered.map { it.name }.toSet().size)
        val own = offered.filterNot { it.auto }
        assertEquals(own.size, own.map { it.fieldName }.toSet().size)
    }

    /**
     * An auto-switch value (KE-184) is drawn as its first side until it has a number, so its row
     * says what that side's row says. Both sides are offered values of the same kind and group,
     * and none of them is an auto-switch value. Only [AutoRule.POI_FIRST] takes sides of two
     * groups, and sides that switch themselves: one level deep, or no field could be drawn.
     */
    @Test
    fun anAutoSwitchValueIsItsFirstSide() {
        val byId = offered.associateBy { it.id }
        val autos = offered.filter { it.auto }
        assertEquals(
            listOf(
                ValueIds.DOPPIO_AUTO_CLIMB_LEFT, ValueIds.DOPPIO_AUTO_SUN,
                ValueIds.DOPPIO_AUTO_TIME_TO_SUN, ValueIds.DOPPIO_AUTO_TO_POI_OR_DEST,
                ValueIds.DOPPIO_AUTO_CLIMB_TO_POI_OR_DEST, ValueIds.DOPPIO_AUTO_CLIMB_TO_POI,
            ),
            autos.map { it.id },
        )
        for (row in autos) {
            val source = row.source as SourceDef.Auto
            val first = byId.getValue(source.first)
            val second = byId.getValue(source.second)
            assertEquals(
                row.id.value,
                first.copy(id = row.id, name = row.name, source = source, trust = row.trust),
                row,
            )
            val byStops = source.rule == AutoRule.POI_FIRST
            for (side in listOf(first, second).filter { it.auto }) {
                val inner = side.source as SourceDef.Auto
                assertTrue("${row.id.value}: a side that switches", byStops)
                val deeper = listOf(inner.first, inner.second).map(byId::getValue)
                assertTrue("${row.id.value}: one level deep", deeper.none { it.auto })
            }
            val alike = listOf(ValueDef::format, ValueDef::unit, ValueDef::role) +
                listOf(ValueDef::group).filterNot { byStops }
            for (field in alike) {
                assertEquals("${row.id.value}: ${field.name}", field(first), field(second))
            }
            val clocks = source.rule == AutoRule.NEXT_EVENT
            val timed = row.format == FormatId.CLOCK || row.format == FormatId.DURATION
            assertEquals("${row.id.value}: the rule", timed, clocks)
        }
    }

    /** One icon, as main and as second, that both styles can draw: plain, or by their twins. */
    @Test
    fun everyValueHasOneIconWithInkWithAndWithoutTheBar() {
        for (row in offered) {
            val where = row.id.value
            assertEquals("$where: one main icon", 1, row.icons.size)
            val icon = row.icons.single()
            assertEquals("$where: the second icon", icon, row.secondIcon)
            for (bar in listOf(false, true)) {
                for (drawing in listOf(
                    HeaderIconsGen.place(IconChoicesGen, icon, bar),
                    BaselineIconsGen.place(IconChoicesGen, icon, bar),
                )) {
                    assertNotNull("$where, bar $bar: ${drawing.value}", ink.of(drawing))
                }
            }
        }
    }

    /** A lap value names its icon itself; only lap averages take the bar. */
    @Test
    fun noLapValueHasAMarkChoiceAndOnlyLapValuesTakeTheBar() {
        for (row in offered) {
            val choice = IconChoicesGen.of(row.icons.single())
            val lap = row.group == GroupIds.LAP || GroupIds.LAP in row.tags
            val where = row.id.value
            assertFalse("$where: a lap value's mark", lap && choice is IconChoice.Mark)
            assertFalse("$where: the bar off a lap", !lap && choice is IconChoice.Bar)
        }
        val placed = offered.filter { IconChoicesGen.of(it.icons.single()) != null }.map { it.id }
        assertEquals(
            listOf(
                ValueIds.MAX_SPEED, ValueIds.MAX_POWER, ValueIds.DOPPIO_AUTO_TIME_TO_SUN,
                ValueIds.TIME_TO_SUNRISE, ValueIds.TIME_TO_SUNSET,
                ValueIds.AVERAGE_CORE_TEMP_LAP, ValueIds.AVERAGE_SKIN_TEMP_LAP,
                ValueIds.WORKOUT_POWER_TARGET,
                ValueIds.AVERAGE_SPEED_LAP, ValueIds.POWER_LAP, ValueIds.AVERAGE_LAP_HR,
                ValueIds.CADENCE_LAP, ValueIds.AVERAGE_ELEVATION_LAP,
            ),
            placed,
        )
    }

    @Test
    fun theFormatTheSourceTheSampleAndTheRoleOfAValueAgree() {
        for (row in offered) {
            val zone = row.source as? SourceDef.ZoneStream
            val where = row.id.value
            assertEquals("$where: format", zone != null, row.format == FormatId.ZONE)
            assertEquals("$where: sample", zone != null, row.sample is Sample.Zone)
            assertEquals("$where: role", zone != null, row.role == Role.SECOND_ONLY)
            val pair = row.source is SourceDef.StreamPair
            assertEquals("$where: n of total", pair, row.format == FormatId.N_OF_TOTAL)
            val drain = row.source == SourceDef.Derived(DerivedIds.DRAIN)
            assertEquals("$where: drain", drain, row.format == FormatId.DRAIN)
            assertSample(where, row.sample, zone?.kind)
        }
    }

    @Test
    fun theNoDataFieldsAgreeWithTheGate() {
        for (row in offered) {
            val where = row.id.value
            // The gate alone says that no lap is done: after it a sensor or nothing is missing.
            val lap = row.needs == Need.SENSOR || row.needs == Need.NONE
            assertTrue("$where: lap", row.gate != Gate.LAP_DONE || lap)
            assertEquals("$where: workout", row.gate == Gate.WORKOUT, row.needs == Need.WORKOUT)
            val way = row.gate == Gate.ROUTE || row.gate == Gate.CLIMB
            assertEquals("$where: route", way, row.needs == Need.ROUTE)
            assertTrue("$where: a live zone", row.format != FormatId.ZONE || !row.keepsLast)
        }
    }

    /** What a rider who stops no longer makes. A heart beats on, and a zone has no 0. */
    @Test
    fun speedPowerAndCadenceRestAtZero() {
        val rows = ValueTableGen.rows.filter { it.restsAtZero }
        val expected = setOf(
            ValueIds.SPEED,
            ValueIds.POWER,
            ValueIds.SMOOTHED_3S_AVERAGE_POWER,
            ValueIds.SMOOTHED_10S_AVERAGE_POWER,
            ValueIds.POWER_TO_WEIGHT,
            ValueIds.CADENCE,
        )
        assertEquals(expected, rows.map { it.id }.toSet())
        for (row in rows) {
            val where = row.id.value
            assertTrue("$where: a stream of one number", row.source is SourceDef.Stream)
            assertFalse("$where: 0 is its number, so there is none to keep", row.keepsLast)
        }
    }

    @Test
    fun everyDerivedValueReadsOneCalculationAndKeepsItsLastNumber() {
        val derived = offered.mapNotNull { row ->
            (row.source as? SourceDef.Derived)?.let { row to it.calc }
        }
        assertEquals(15, derived.size)
        assertEquals("a calculation is read twice", 15, derived.map { it.second }.toSet().size)
        for ((row, calc) in derived) {
            assertNotNull(row.id.value, DerivedTable.of(calc))
            assertTrue("${row.id.value}: the id", row.id.value.startsWith("doppio:"))
            assertTrue("${row.id.value} keeps its last number", row.keepsLast)
        }
        val others = offered.filterNot { it.auto } - derived.map { it.first }.toSet()
        assertTrue("a stream's id", others.none { it.id.value.startsWith("doppio:") })
    }

    @Test
    fun everyValueSitsInAGroupAndInItsOrder() {
        val order = groups.map { it.id }
        val places = ValueTableGen.rows.map { order.indexOf(it.group) }
        assertFalse("a value is in no picker group", -1 in places)
        assertEquals("the rows follow the groups", places.sorted(), places)
        assertEquals("a group without a value", order.toSet(), offered.map { it.group }.toSet())
    }

    @Test
    fun aTagIsAnotherPickerGroup() {
        val order = groups.map { it.id }
        for (row in offered) {
            assertTrue("${row.id.value}: ${row.tags}", order.containsAll(row.tags))
            assertFalse("${row.id.value} is tagged with its group", row.group in row.tags)
            assertEquals("${row.id.value}: a tag twice", row.tags.distinct(), row.tags)
        }
    }

    @Test
    fun theGroupsAndTheCategoriesAreInListOrder() {
        assertEquals(
            listOf(
                GroupIds.SPEED, GroupIds.POWER, GroupIds.HEART_RATE, GroupIds.CADENCE,
                GroupIds.CLIMB, GroupIds.DISTANCE, GroupIds.TIME, GroupIds.NAVIGATION,
                GroupIds.TEMPERATURE, GroupIds.BATTERY, GroupIds.WORKOUT, GroupIds.LAP,
            ),
            groups.map { it.id },
        )
        assertEquals(
            listOf(
                GroupIds.SPEED, GroupIds.POWER, GroupIds.HEART_RATE, GroupIds.CADENCE,
                GroupIds.CLIMB, GroupIds.TRIP, GroupIds.POI, GroupIds.TIME,
                GroupIds.TEMPERATURE, GroupIds.BATTERY,
            ),
            categories.map { it.id },
        )
    }

    @Test
    fun everyGroupIsNamedInEveryLanguageAndHasItsIconSlot() {
        for (group in groups + categories + GroupTableGen.autoSwitch) {
            assertEquals(IconSlot("cat_${group.id.value}"), group.iconSlot)
            assertNamed("the group ${group.id.value}", group.name)
        }
    }

    @Test
    fun theConstantsHoldEachIdOnce() {
        val valueIds = constants(ValueIds::class.java).map(::ValueId)
        assertEquals("a value twice", valueIds.size, valueIds.toSet().size)
        assertEquals(ValueTableGen.rows.map { it.id }.toSet(), valueIds.toSet())
        assertEquals("a row twice", ValueTableGen.rows.size, valueIds.size)
        val groupIds = constants(GroupIds::class.java).map(::GroupId)
        assertEquals("a group twice", groupIds.size, groupIds.toSet().size)
        val used = groups + categories + GroupTableGen.autoSwitch
        assertEquals(used.map { it.id }.toSet(), groupIds.toSet())
        assertFalse("a filter with a section", GroupTableGen.autoSwitch in groups + categories)
        val filters = GroupTableGen.blendFilters
        assertTrue("a filter of the blends that is no group", groups.containsAll(filters))
        assertTrue("a filter that is a category", filters.none { it in categories })
    }

    @Test
    fun everyHouseBlendPoursTwoOfferedValues() {
        val byId = offered.associateBy { it.id }
        for (blend in HouseBlendTableGen.rows) {
            val where = "${blend.main.value} / ${blend.second.value}"
            assertTrue("$where: the category", categories.any { it.id == blend.category })
            assertNotEquals(where, blend.main, blend.second)
            val main = byId.getValue(blend.main)
            val second = byId.getValue(blend.second)
            assertNotEquals("$where: a zone as the main", Role.SECOND_ONLY, main.role)
            assertNamed("$where: the line", blend.line)
            assertSample(where, blend.mainSample, (main.source as? SourceDef.ZoneStream)?.kind)
            assertSample(where, blend.secondSample, (second.source as? SourceDef.ZoneStream)?.kind)
        }
        val pairs = HouseBlendTableGen.rows.map { it.main to it.second }
        assertEquals("a pair twice", pairs.size, pairs.toSet().size)
        val order = categories.map { it.id }
        val places = HouseBlendTableGen.rows.map { order.indexOf(it.category) }
        assertEquals("the blends follow the categories", places.sorted(), places)
    }

    private fun assertNamed(what: String, id: StringId) {
        for (lang in StringTables.langs) {
            assertTrue("$what in ${lang.value}", StringTables.strings(lang)[id].isNotBlank())
        }
    }

    private fun assertSample(where: String, sample: Sample, kind: ZoneKind?) {
        when (sample) {
            is Sample.Text -> {
                assertTrue("$where: no text", sample.text.isNotBlank())
                assertEquals("$where: a text of a zone", null, kind)
            }
            is Sample.Duration -> {
                assertTrue("$where: no length", sample.seconds > 0)
                assertTrue("$where: ${sample.min} min", sample.min in 0..59)
                assertTrue("$where: ${sample.s} s", sample.s in 0..59)
                assertEquals("$where: a duration of a zone", null, kind)
            }
            is Sample.Zone -> {
                assertNotNull("$where: a zone of no zone", kind)
                val count = if (kind == ZoneKind.HR) 5 else 7
                assertTrue("$where: zone ${sample.n} of $count", sample.n in 1..count)
            }
        }
    }

    /** The constants of an ids object: a value class constant is a static String on the JVM. */
    private fun constants(ids: Class<*>): List<String> = ids.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        .map { field ->
            field.isAccessible = true
            field.get(null) as String
        }
}
