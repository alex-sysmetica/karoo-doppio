package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageTableTest {
    private val sets = listOf(true, false)

    @Test
    fun theMapPagesHoldOneToFourFields() {
        sets.forEach { on ->
            assertEquals(
                listOf(1, 2, 3, 4),
                PageTable.MAP_PAGES.map { PageTable.cells(it, on, FieldTokensGen).size },
            )
        }
    }

    @Test
    fun theTableMatchesThePageLayouts() {
        sets.forEach { on ->
            val all = FieldTokensGen.page.layouts
            val layouts = if (on) all.on else all.off
            PageTable.MAP_PAGES.forEach { page ->
                val layout = requireNotNull(layouts[page])
                val rows = requireNotNull(PageTable.ROWS[page])
                assertEquals(page, layout.tops.size, rows.size)
                val cells = PageTable.cells(page, on, FieldTokensGen)
                assertEquals(page, layout.tops.toSet(), cells.map { it.y }.toSet())
                cells.forEach { cell ->
                    val m = requireNotNull(CellTableGen.byKey(cell.key)) { cell.key }
                    assertEquals(cell.key, layout.h, m.h)
                    val starts = layout.columns!!.map { it[0] } + layout.full!![0]
                    assertTrue(cell.key, cell.x in starts)
                }
            }
        }
    }

    @Test
    fun theMapPagesStayInsideTheScreenAndNeverOverlap() {
        sets.forEach { on ->
            PageTable.MAP_PAGES.forEach { page ->
                val rects = PageTable.cells(page, on, FieldTokensGen).map { cell ->
                    val m = requireNotNull(CellTableGen.byKey(cell.key))
                    intArrayOf(cell.x, cell.y, cell.x + m.w, cell.y + m.h)
                }
                rects.forEach {
                    assertTrue(page, it[0] >= 0 && it[1] >= 0)
                    assertTrue(page, it[2] <= PageTable.PAGE_W && it[3] <= PageTable.PAGE_H)
                }
                rects.forEachIndexed { i, a ->
                    rects.drop(i + 1).forEach { b ->
                        val apart = a[2] <= b[0] || b[2] <= a[0] || a[3] <= b[1] || b[3] <= a[1]
                        assertTrue("$page: cells overlap", apart)
                    }
                }
            }
        }
    }

    @Test
    fun theSizesPageHoldsEightCellsOfEachSetLargeToSmall() {
        sets.forEach { on ->
            val keys = PageTable.sizes(on)
            assertEquals(8, keys.size)
            val cells = keys.map { requireNotNull(CellTableGen.byKey(it)) }
            assertEquals(4, cells.count { it.w > 400 })
            assertEquals(cells.sortedByDescending { it.w * 1000 + it.valueSize }, cells)
        }
    }

    /** The page is headed "Every cell size", so a new cell must not be missing there (KE-188). */
    @Test
    fun theSizesPageAndTheMapPagesHoldEveryCell() {
        val shown = sets.flatMap { on ->
            val maps = PageTable.MAP_PAGES.flatMap { PageTable.cells(it, on, FieldTokensGen) }
            PageTable.sizes(on) + maps.map { it.key }
        }
        assertEquals(CellTableGen.all.map { it.key }.toSet(), shown.toSet())
    }
}
