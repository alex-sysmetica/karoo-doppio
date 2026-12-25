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
        assertEquals("offered values", 80, offered.size)
        assertEquals("picker groups", 11, groups.size)
        assertEquals("blend categories", 9, categories.size)
        assertEquals("house blends", 44, HouseBlendTableGen.rows.size)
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

    @Test
    fun noTwoValuesShareANameOrAFieldName() {
        assertEquals(offered.size, offered.map { it.name }.toSet().size)
        assertEquals(offered.size, offered.map { it.fieldName }.toSet().size)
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
            val lap = row.group == GroupIds.LAP
            val where = row.id.value
            assertFalse("$where: a lap value's mark", lap && choice is IconChoice.Mark)
            assertFalse("$where: the bar off a lap", !lap && choice is IconChoice.Bar)
        }
        val placed = offered.filter { IconChoicesGen.of(it.icons.single()) != null }.map { it.id }
        assertEquals(
            listOf(
                ValueIds.MAX_SPEED, ValueIds.MAX_POWER, ValueIds.TIME_TO_SUNRISE,
                ValueIds.TIME_TO_SUNSET, ValueIds.WORKOUT_POWER_TARGET, ValueIds.AVERAGE_SPEED_LAP,
                ValueIds.POWER_LAP, ValueIds.AVERAGE_LAP_HR, ValueIds.CADENCE_LAP,
                ValueIds.AVERAGE_ELEVATION_LAP,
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
            assertFalse("$where keeps its decimals", row.keepDecimals)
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

    /** The one value whose silent stream was seen as 0 on the Karoo's own field. */
    @Test
    fun speedAloneRestsAtZero() {
        val row = ValueTableGen.rows.single { it.restsAtZero }
        assertEquals(ValueIds.SPEED, row.id)
        assertTrue("a stream of one number", row.source is SourceDef.Stream)
        assertFalse("0 is its number, so there is none to keep", row.keepsLast)
    }

    @Test
    fun everyDerivedValueReadsOneCalculationAndKeepsItsLastNumber() {
        val derived = offered.mapNotNull { row ->
            (row.source as? SourceDef.Derived)?.let { row to it.calc }
        }
        assertEquals(11, derived.size)
        assertEquals("a calculation is read twice", 11, derived.map { it.second }.toSet().size)
        for ((row, calc) in derived) {
            assertNotNull(row.id.value, DerivedTable.of(calc))
            assertTrue("${row.id.value}: the id", row.id.value.startsWith("doppio:"))
            assertTrue("${row.id.value} keeps its last number", row.keepsLast)
        }
        val others = offered - derived.map { it.first }.toSet()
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
                GroupIds.BATTERY, GroupIds.WORKOUT, GroupIds.LAP,
            ),
            groups.map { it.id },
        )
        assertEquals(
            listOf(
                GroupIds.SPEED, GroupIds.POWER, GroupIds.HEART_RATE, GroupIds.CADENCE,
                GroupIds.CLIMB, GroupIds.TRIP, GroupIds.POI, GroupIds.TIME, GroupIds.BATTERY,
            ),
            categories.map { it.id },
        )
    }

    @Test
    fun everyGroupIsNamedInEveryLanguageAndHasItsIconSlot() {
        for (group in groups + categories) {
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
        assertEquals((groups + categories).map { it.id }.toSet(), groupIds.toSet())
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
