package com.alex.karoo.doppio.app.core.field.gen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rows the part `tokens` generates into CellTable.kt: one per Karoo cell. */
class CellTableGenTest {
    @Test
    fun holdsTheNineteenCells() {
        assertEquals(19, CellTableGen.all.size)
        assertEquals(19, CellTableGen.all.map { it.key }.toSet().size)
    }

    @Test
    fun byKeyFindsEveryRowAndNoOtherKey() {
        for (row in CellTableGen.all) assertSame(row.key, row, CellTableGen.byKey(row.key))
        assertNull(CellTableGen.byKey(""))
        assertNull(CellTableGen.byKey("0x0"))
    }

    @Test
    fun noGeneratedRowIsDerived() {
        for (row in CellTableGen.all) {
            assertFalse(row.key, row.derived)
            assertTrue(row.key, row.w > 0 && row.h > 0)
        }
    }
}
