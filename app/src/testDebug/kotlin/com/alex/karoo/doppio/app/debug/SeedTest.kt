package com.alex.karoo.doppio.app.debug

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.MemoryKeyValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** `SeedReceiver`'s writes, through its part that takes no `Context`, read back from the store. */
class SeedTest {
    private val config = ConfigStore(MemoryKeyValue(), newestRelease = "1.0.0")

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

    @Test
    fun aSlotThatDoesNotExistWritesNothing() {
        assertFalse(Seed.write(config, 0, "SPEED", null))
        assertFalse(Seed.write(config, Blends.COUNT + 1, "SPEED", null))
        assertEquals(List(Blends.COUNT) { FieldConfig() }, config.fields.value)
    }
}
