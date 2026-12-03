package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The generated ink of every drawing is the one the recording was made with. */
class IconInkParityTest {
    /** Every icon id there is: the drawings and the choice ids. */
    private val ids: List<IconId> = IconIds::class.java.declaredFields
        .filter { it.type == String::class.java }
        .onEach { it.isAccessible = true }
        .map { IconId(it.get(null) as String) }

    @Test
    fun everyDrawingHasTheRecordedInk() {
        val recorded = FieldFixtures.metrics().iconInk
        val drawings = ids.filter { IconChoicesGen.of(it) == null }
        assertEquals(recorded.keys, drawings.map { it.value }.toSet())
        assertEquals(recorded, drawings.associate { it.value to IconInkGen.of(it) })
    }

    @Test
    fun aChoiceIdHasNoInkOfItsOwn() {
        val choices = ids.filter { IconChoicesGen.of(it) != null }
        assertEquals(16, choices.size)
        choices.forEach { assertNull(it.value, IconInkGen.of(it)) }
    }
}
