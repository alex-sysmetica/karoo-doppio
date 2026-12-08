package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.field.gen.SameProbeSetsGen
import com.alex.karoo.doppio.app.core.model.IconId
import org.junit.Assert.assertEquals
import org.junit.Test

/** The engine's kept ink table answers as the generated one, the first time and every time. */
class KeptIconInkTest {
    @Test
    fun keptInkAnswersAsTheTable() {
        val kept = KeptIconInk(IconInkGen)
        val ids = SameProbeSetsGen.sets.flatMap { it.mainIcons + listOfNotNull(it.secondIcon) }
            .distinct() + IconId("no_such_drawing")
        repeat(2) {
            for (id in ids) {
                assertEquals(id.value, IconInkGen.of(id), kept.of(id))
                assertEquals(id.value, IconInkGen.shapeOf(id), kept.shapeOf(id))
            }
        }
    }
}
