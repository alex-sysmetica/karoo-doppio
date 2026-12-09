package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import java.util.zip.GZIPInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The generated ink of every drawing is the one the recording was made with, but the drawings
 * redrawn after the field mock froze (2026-12-07), which no recorded plan draws.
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
        assertEquals(recorded.keys, drawings.map { it.value }.toSet())
        val kept = drawings.filter { it.value !in REDRAWN }
        assertEquals(
            recorded.filterKeys { it !in REDRAWN },
            kept.associate { it.value to IconInkGen.of(it) },
        )
    }

    /** A redrawn icon's ink left the recording's, so no recorded plan may draw it. */
    @Test
    fun noRecordedPlanDrawsARedrawnIcon() {
        val drawn = FieldFixtures.read(FieldFixtures.PLANS) { gz ->
            GZIPInputStream(gz).bufferedReader().readText()
        }
        REDRAWN.forEach { assertFalse(it, drawn.contains("\"$it\"")) }
    }

    private companion object {
        /**
         * Redrawn after the field mock froze, so the recording keeps their old ink: LAP MIN and
         * MAX ELEVATION's triangle 2 units lower, LAST LAP ASCENT's check 3 right and 3 down
         * (owner, 2026-12-08). W/KG moved sideways only, so its ink, top and bottom, is the
         * recording's.
         */
        val REDRAWN = setOf("ls_badge_max_elev", "ls_badge_min_elev", "ls_last_ascent")
    }

    @Test
    fun aChoiceIdHasNoInkOfItsOwn() {
        val choices = ids.filter { IconChoicesGen.of(it) != null }
        assertEquals(16, choices.size)
        choices.forEach { assertNull(it.value, IconInkGen.of(it)) }
    }
}
