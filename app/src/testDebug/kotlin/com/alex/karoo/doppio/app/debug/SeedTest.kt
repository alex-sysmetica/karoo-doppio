package com.alex.karoo.doppio.app.debug

import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.ZoneFields
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** `SeedReceiver`'s writes, through its part that takes no `Context`, read back from the store. */
class SeedTest {
    private val config = ConfigStore(MemoryKeyValue(), newestRelease = "1.0.0")
    private val shippedCatalogue =
        TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)

    @Test
    fun aPairIsSeeded() {
        assertTrue(Seed.write(config, 1, "SPEED", "AVERAGE_SPEED"))
        assertEquals(
            FieldConfig(main = ValueIds.SPEED, second = ValueIds.AVERAGE_SPEED),
            config.field(Slot(1)).value,
        )
    }

    @Test
    fun noSecondIsASingleShot() {
        Seed.write(config, 2, "SPEED", "AVERAGE_SPEED")
        assertTrue(Seed.write(config, 2, "HEART_RATE", null))
        assertEquals(FieldConfig(main = ValueIds.HEART_RATE), config.field(Slot(2)).value)
    }

    @Test
    fun noMainClearsTheBlend() {
        Seed.write(config, 10, "SPEED", "AVERAGE_SPEED")
        assertTrue(Seed.write(config, 10, null, "AVERAGE_SPEED"))
        assertEquals(FieldConfig(), config.field(Slot(10)).value)
    }

    @Test
    fun anUnknownValueIsKeptAsGivenAndOtherSlotsStay() {
        Seed.write(config, 3, "SPEED", null)
        assertTrue(Seed.write(config, 4, "NOT_A_VALUE", null))
        assertEquals(FieldConfig(main = ValueId("NOT_A_VALUE")), config.field(Slot(4)).value)
        assertEquals(FieldConfig(main = ValueIds.SPEED), config.field(Slot(3)).value)
    }

    /** A field of one value (KE-206) needs its kind alone; Power takes the value of its switch. */
    @Test
    fun aFieldOfOneValueIsSeededWithItsAverage() {
        val rest = listOf(FieldConfig(), FieldConfig())
        assertTrue(Seed.special(config, 1, "heart_rate", emptyList()))
        val rate = FieldConfig(ValueIds.HEART_RATE, ValueIds.AVERAGE_HR)
        assertEquals(SpecialConfig(SpecialIds.HEART_RATE, listOf(rate) + rest), special(1))
        val three = FieldConfig(ValueIds.SMOOTHED_3S_AVERAGE_POWER, ValueIds.AVERAGE_POWER)
        assertTrue(Seed.special(config, 2, "power", emptyList()))
        assertEquals(SpecialConfig(SpecialIds.POWER, listOf(three) + rest), special(2))
        for (main in ZoneFields.POWERS) {
            assertTrue(Seed.special(config, 2, "power", listOf(main.value to null)))
            val pair = three.copy(main = main)
            assertEquals(SpecialConfig(SpecialIds.POWER, listOf(pair) + rest), special(2))
            assertTrue(special(2).pours(shippedCatalogue))
        }
    }

    @Test
    fun aTrioIsSeededCardByCardAndNoKindClearsThePlace() {
        val cards = listOf("SPEED" to "AVERAGE_SPEED", "CADENCE" to null, "HEART_RATE" to "HR_ZONE")
        assertTrue(Seed.special(config, 3, "trio", cards))
        val expected = SpecialConfig(
            SpecialIds.TRIO,
            listOf(
                FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED),
                FieldConfig(ValueIds.CADENCE),
                FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE),
            ),
        )
        assertEquals(expected, special(3))
        assertTrue(Seed.special(config, 3, null, cards))
        assertEquals(SpecialConfig(), special(3))
        for (place in listOf(0, Specials.COUNT + 1)) {
            assertFalse(Seed.special(config, place, "power", emptyList()))
        }
    }

    private fun special(n: Int): SpecialConfig = config.special(SpecialSlot(n)).value

    @Test
    fun aSlotThatDoesNotExistWritesNothing() {
        assertFalse(Seed.write(config, 0, "SPEED", null))
        assertFalse(Seed.write(config, Blends.COUNT + 1, "SPEED", null))
        assertEquals(List(Blends.COUNT) { FieldConfig() }, config.fields.value)
    }
}
