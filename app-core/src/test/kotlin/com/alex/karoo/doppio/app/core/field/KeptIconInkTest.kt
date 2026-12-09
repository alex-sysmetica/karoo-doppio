package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The engine's kept ink table answers as the generated one, the first time and every time. */
class KeptIconInkTest {
    /** Every constant of IconIds, the choice ids among them. Each is a static String field. */
    private val ids: List<IconId> = IconIds::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        .map { field ->
            field.isAccessible = true
            IconId(field.get(null) as String)
        }

    @Test
    fun keptInkAnswersAsTheTable() {
        assertTrue("a drawing and a choice id", IconIds.SPEED in ids && IconIds.MAX_SPEED in ids)
        val kept = KeptIconInk(IconInkGen)
        repeat(2) {
            for (id in ids + IconId("no_such_drawing")) {
                assertEquals(id.value, IconInkGen.of(id), kept.of(id))
                assertEquals(id.value, IconInkGen.shapeOf(id), kept.shapeOf(id))
            }
        }
    }
}
