package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.FormatId
import com.alex.karoo.doppio.app.core.catalogue.Gate
import com.alex.karoo.doppio.app.core.catalogue.GroupDef
import com.alex.karoo.doppio.app.core.catalogue.HouseBlend
import com.alex.karoo.doppio.app.core.catalogue.Need
import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.Trust
import com.alex.karoo.doppio.app.core.catalogue.UnitFamily
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.GroupId
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.known
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A stored value id this build's catalogue does not know is kept, and the field says so. */
class UnknownValueTest {
    private val kv = MemoryKeyValue(
        "field.1" to """{"main":"SPEED","second":"doppio:RISTRETTO"}""",
        "field.2" to """{"main":"doppio:RISTRETTO"}""",
        "field.3" to """{"main":"SPEED"}""",
    )
    private val ristretto = ValueId("doppio:RISTRETTO")

    @Test
    fun theIdSurvivesDecodeAndTheFieldIsNotKnown() {
        val store = ConfigStore(kv, "1.0.0")
        assertEquals(FieldConfig(ValueId("SPEED"), ristretto), store.field(Slot(1)).value)
        assertEquals(FieldConfig(ristretto), store.field(Slot(2)).value)
        assertFalse(store.field(Slot(1)).value.known(SpeedOnly))
        assertFalse(store.field(Slot(2)).value.known(SpeedOnly))
        assertTrue(store.field(Slot(3)).value.known(SpeedOnly))
        assertTrue(store.field(Slot(4)).value.known(SpeedOnly))
    }

    @Test
    fun theIdSurvivesTheWritesOfOtherRecords() {
        val before = kv.values
        val store = ConfigStore(kv, "1.0.0")
        store.edit {
            field(Slot(3)) { it.copy(second = ValueId("CADENCE")) }
            style { it.copy(headerLapAvgBar = false) }
            app { it.copy(dataIcons = false) }
            state { it.copy(introDone = true) }
        }
        for (key in listOf("field.1", "field.2")) assertEquals(before[key], kv.values[key])
        assertEquals(FieldConfig(ristretto), ConfigStore(kv, "1.0.0").field(Slot(2)).value)
    }

    @Test
    fun theIdSurvivesAnEditOfTheOtherValueOfItsField() {
        ConfigStore(kv, "1.0.0").edit { field(Slot(1)) { it.copy(main = ValueId("CADENCE")) } }
        assertEquals("""{"main":"CADENCE","second":"doppio:RISTRETTO"}""", kv.values["field.1"])
    }

    /** A catalogue of one value. */
    private object SpeedOnly : Catalogue {
        private val speed = ValueDef(
            id = ValueId("SPEED"),
            group = GroupId("speed"),
            role = Role.BOTH,
            tags = emptyList(),
            name = StringId("speed"),
            fieldName = FieldNameId("speed"),
            icons = emptyList(),
            secondIcon = null,
            source = SourceDef.Stream("type", "field"),
            format = FormatId.DEC_1,
            unit = UnitFamily.SPEED,
            keepDecimals = false,
            gate = Gate.NONE,
            sample = Sample.Text("30.1"),
            offered = true,
            trust = Trust.SDK,
            keepsLast = false,
            needs = Need.NONE,
        )

        override val values: List<ValueDef> = listOf(speed)
        override fun byId(id: ValueId): ValueDef? = values.firstOrNull { it.id == id }
        override val groups: List<GroupDef> = emptyList()
        override fun inGroup(group: GroupId, role: PickRole): List<ValueDef> = emptyList()
        override fun tagged(group: GroupId, role: PickRole): List<ValueDef> = emptyList()
        override val blends: List<HouseBlend> = emptyList()
        override val blendCategories: List<GroupDef> = emptyList()
        override val blendFilters: List<GroupDef> = emptyList()
        override val autoSwitch = GroupTableGen.autoSwitch
        override fun isAuto(blend: HouseBlend): Boolean = false
        override fun finds(filter: GroupDef, blend: HouseBlend): Boolean = false
        override fun shownBy(id: ValueId): Set<ValueId> = setOf(id)
        override fun overlap(a: ValueId, b: ValueId): Boolean = a == b
        override fun blendOf(main: ValueId?, second: ValueId?): HouseBlend? = null
    }
}
