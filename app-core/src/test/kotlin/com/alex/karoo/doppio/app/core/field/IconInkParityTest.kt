package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The recording is current for the drawings of today's set: it holds the ink of each of them and
 * of nothing else, and that ink is the generated one. The field recorder stamps the code's ink
 * (KE-131), so a redrawn or a new drawing fails here until the field fixtures are recorded again.
 * The inks of the two legends ([HeaderIcons], [BaselineIcons]) are not stamped.
 */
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
        val noInk = drawings.filter { IconInkGen.of(it) == null }.map { it.value }
        assertEquals(NO_INK, listOf<String>(), noInk)
        assertEquals(STALE, drawings.map { it.value }.toSet(), recorded.keys)
        assertEquals(STALE, drawings.associate { it.value to IconInkGen.of(it) }, recorded)
    }

    @Test
    fun aChoiceIdHasNoInkOfItsOwn() {
        val choices = ids.filter { IconChoicesGen.of(it) != null }
        assertEquals(16, choices.size)
        choices.forEach { assertNull(it.value, IconInkGen.of(it)) }
    }

    private companion object {
        const val NO_INK = "IconInk.kt has no ink for these drawings: run the icons part"
        const val STALE = "The recorded field fixtures and IconInk.kt are not of one state. " +
            "Record the field fixtures again."
    }
}
