package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * From what the Karoo says about a view to a cell, step by step.
 *
 * The text sizes of the table follow the reported rule. The views logged on a Karoo are cases
 * here: [theViewsLoggedOnAKarooKeepTheNumberClearOfTheName] and
 * [theHalfWidthViewOfThePageEditorIsExact].
 */
class CellResolverTest {
    private fun view(
        w: Int,
        h: Int,
        sp: Int,
        boundaries: Boolean = true,
        align: Align = Align.RIGHT,
        preview: Boolean = false,
    ) = ViewInfo(w, h, sp, gridW = 30, gridH = 12, boundaries, align, preview)

    private fun resolve(w: Int, h: Int, sp: Int): ResolvedCell =
        CellResolver.resolve(view(w, h, sp), CellTableGen)

    private fun row(key: String): CellMetrics = checkNotNull(CellTableGen.byKey(key)) { key }

    /** The cell is the row [key], but for the reported size. */
    private fun assertExact(key: String, w: Int, h: Int, sp: Int) {
        val cell = resolve(w, h, sp)
        assertEquals(row(key).copy(w = w, h = h), cell.metrics)
        assertTrue("$w x $h, $sp", cell.exact)
        assertNull(cell.note)
        assertFalse(cell.metrics.derived)
    }

    private fun assertApproximated(key: String, w: Int, h: Int, sp: Int) {
        val cell = resolve(w, h, sp)
        assertEquals("$w x $h, $sp", key, cell.metrics.key)
        assertEquals(listOf(w, h), listOf(cell.metrics.w, cell.metrics.h))
        assertFalse("$w x $h, $sp", cell.exact)
        assertTrue(cell.metrics.derived)
        assertEquals("view=${w}x$h grid=30x12 text=$sp key=$key", cell.note)
    }

    // The table: a value size in px and the text size in sp that stands for it.

    private val textSizes = mapOf(
        180 to listOf(96),
        170 to listOf(90),
        144 to listOf(76),
        129 to listOf(68, 69),
        105 to listOf(56),
        104 to listOf(55),
        94 to listOf(50),
        88 to listOf(46, 47),
        78 to listOf(41),
    )

    @Test
    fun everyCellIsFoundByItsOwnSizeAndTextSize() {
        assertEquals(textSizes.keys, CellTableGen.all.map { it.valueSize }.toSet())
        var cases = 0
        for (cell in CellTableGen.all) {
            for (sp in textSizes.getValue(cell.valueSize)) {
                assertExact(cell.key, cell.w, cell.h, sp)
                cases++
            }
        }
        // 20 cells, and a second text size for the two of 129 px and the four of 88 px.
        assertEquals(26, cases)
    }

    /** The reported rule: px ÷ 1.875, cut to a whole number. */
    @Test
    fun theTextSizesFollowTheReportedRule() {
        for ((px, sp) in textSizes) assertEquals((px / 1.875).toInt(), sp.first())
    }

    // Step 1: the width.

    @Test
    fun aWidthWithinThreePxIsTheNearestCells() {
        assertExact("478x148", 481, 148, 68)
        assertExact("478x148", 477, 148, 68)
        assertExact("474x125", 475, 125, 56)
        assertExact("474x125", 471, 125, 56)
        assertExact("238x126", 241, 126, 46)
        assertExact("236x125", 235, 125, 46)
        assertExact("236x125", 233, 125, 46)
    }

    /** The view of a half-width field that a Karoo's page editor reported. */
    @Test
    fun theHalfWidthViewOfThePageEditorIsExact() {
        assertExact("238x126", 240, 128, 46)
    }

    /** 476 and 237 lie in the middle: the data page wins, also where the other row is nearer. */
    @Test
    fun aWidthInTheMiddleGoesToTheDataPage() {
        assertExact("478x168", 476, 168, 68)
        assertExact("478x190", 476, 188, 90)
        assertExact("238x142", 237, 141, 46)
        assertExact("238x126", 237, 125, 46)
    }

    /** A width of no cell takes the data page's rows, and is never exact. */
    @Test
    fun aWidthOutsideEveryClassIsApproximated() {
        assertApproximated("478x148", 482, 148, 68)
        assertApproximated("478x148", 470, 148, 68)
        assertApproximated("478x148", 400, 148, 68)
        assertApproximated("238x126", 399, 126, 46)
        assertApproximated("238x126", 242, 126, 46)
        assertApproximated("238x126", 232, 126, 46)
        assertApproximated("238x126L", 100, 126, 41)
        // The height is a row's own, so nothing moves.
        assertEquals(142, resolve(482, 148, 68).metrics.digitsBottom)
    }

    // Step 2: the value size tells two cells of one size apart.

    @Test
    fun theTextSizeTellsLabelSizeLargeFromSmall() {
        assertExact("238x126", 238, 126, 46)
        assertExact("238x126L", 238, 126, 41)
        assertExact("238x142", 238, 142, 47)
        assertExact("238x142L", 238, 142, 41)
    }

    /** Whatever the height, the cell has the value size that the text size stands for. */
    @Test
    fun everyTextSizeIsRead() {
        for ((px, sizes) in textSizes) {
            for (w in CellTableGen.all.filter { it.valueSize == px }.map { it.w }.distinct()) {
                for (h in CellTableGen.all.filter { it.w == w }.map { it.h }) {
                    for (sp in sizes) {
                        assertEquals("$w x $h, $sp", px, resolve(w, h, sp).metrics.valueSize)
                    }
                }
            }
        }
    }

    /** The text size comes before the height: a row of 94 px is not the nearer one of 88. */
    @Test
    fun theTextSizeComesBeforeTheHeight() {
        assertApproximated("238x148", 238, 142, 50)
        assertApproximated("478x200", 478, 190, 96)
    }

    // Step 3: the height.

    @Test
    fun aHeightWithinThreePxIsTheNearestRows() {
        for (h in 123..129) assertExact("238x126", 238, h, 46)
        for (h in 139..145) assertExact("238x142", 238, h, 46)
        // The reported size, and the row's own place for the digits.
        assertEquals(120, resolve(238, 123, 46).metrics.digitsBottom)
    }

    /** The Karoo's Key Button Icons setting is never read: it shows in the height. */
    @Test
    fun theHeightPicksTheKeyButtonIconsSetting() {
        assertExact("478x200", 478, 200, 96)
        assertExact("478x228", 478, 228, 96)
        assertExact("474x167", 474, 167, 76)
        assertExact("474x188", 474, 188, 76)
    }

    /**
     * Key Button Icons change the height of a row and not its text size. So a cell without its
     * other half would be derived from it, and its number would be too high or too low (KE-188).
     */
    @Test
    fun everyRowIsThereWithAndWithoutTheKeyButtonIcons() {
        val without = mapOf(200 to 228, 190 to 216, 148 to 168, 126 to 142, 167 to 188, 125 to 141)
        val rows = CellTableGen.all.groupBy({ it.w to it.valueSize }, { it.h })
        for ((cell, heights) in rows) {
            val with = heights.filter { it in without }
            assertEquals("$cell with them", 1, with.size)
            assertEquals("$cell", with + with.map(without::getValue), heights)
        }
    }

    /**
     * A full-width field on a page of five rows, with the Key Button Icons and without them. With
     * them its number once stood in the name (KE-188).
     */
    @Test
    fun theNumberOfAFullWidthFieldOnAPageOfFiveRowsIsClearOfTheName() {
        for (h in listOf(126, 142)) {
            assertExact("478x$h", 478, h, 55)
            assertClearOfTheName(resolve(478, h, 55).metrics)
        }
    }

    /** The full-width views a Karoo reported, most of them of no cell's size. */
    @Test
    fun theViewsLoggedOnAKarooKeepTheNumberClearOfTheName() {
        assertExact("478x148", 478, 148, 69)
        assertExact("474x125", 474, 125, 55)
        assertExact("474x167", 474, 167, 77)
        assertApproximated("478x148", 478, 154, 69)
        assertApproximated("478x190", 478, 202, 90)
        assertApproximated("478x228", 478, 255, 96)
        assertApproximated("478x228", 478, 417, 96)
        val logged = listOf(
            Triple(478, 148, 69), Triple(474, 125, 55), Triple(474, 167, 77),
            Triple(478, 154, 69), Triple(478, 202, 90), Triple(478, 255, 96), Triple(478, 417, 96),
        )
        for ((w, h, sp) in logged) assertClearOfTheName(resolve(w, h, sp).metrics)
    }

    private fun assertClearOfTheName(cell: CellMetrics) {
        val digitsTop = cell.digitsBottom + 1 - DIGIT_HEIGHT * cell.valueSize
        val nameBottom = cell.capsTop1 + cell.caps
        assertTrue("${cell.w}x${cell.h}: $digitsTop, $nameBottom", digitsTop - nameBottom >= CLEAR)
    }

    // Step 4: a text size that says nothing.

    /** The nearest height of the width, with small labels where there is a choice. */
    @Test
    fun withoutAValueSizeTheHeightDecides() {
        for (sp in listOf(0, 40, 42, 45, 48, 1000)) {
            assertExact("238x126", 238, 126, sp)
            assertExact("238x142", 238, 142, sp)
            assertExact("238x168", 238, 168, sp)
            assertExact("478x190", 478, 190, sp)
            assertExact("474x141", 474, 141, sp)
        }
        // A size that other widths have says nothing here either.
        assertExact("238x148", 238, 148, 96)
        assertExact("236x141", 236, 141, 41)
        assertApproximated("238x142", 238, 136, 48)
    }

    /** The small cell counts whichever comes first in the table. */
    @Test
    fun withoutAValueSizeLabelsAreSmallInAnyTable() {
        val turned = object : CellTable {
            override val all: List<CellMetrics> = CellTableGen.all.reversed()
            override fun byKey(key: String): CellMetrics? = CellTableGen.byKey(key)
        }
        for (h in listOf(126, 142)) {
            val cell = CellResolver.resolve(view(238, h, 48), turned)
            assertEquals("238x$h", cell.metrics.key)
        }
    }

    // Step 5: a height of no row.

    /** The header stays, and the digits keep their distance to the bottom edge. */
    @Test
    fun aHeightFurtherThanThreePxGetsADerivedCell() {
        assertApproximated("238x126", 238, 122, 46)
        assertApproximated("238x126", 238, 130, 46)
        val short = resolve(238, 103, 46).metrics
        val row = row("238x126")
        assertEquals(row.copy(h = 103, digitsBottom = 97, derived = true), short)
        val tall = resolve(478, 336, 96).metrics
        assertEquals(
            row("478x228").copy(h = 336, digitsBottom = 305, derived = true),
            tall,
        )
    }

    /** 238 x 158 lies between two rows of 94 px: the first of the table, with the icons On. */
    @Test
    fun aHeightInTheMiddleGoesToTheRowsWithKeyButtonIcons() =
        assertApproximated("238x148", 238, 158, 50)

    /** Both at once: the width and the height of no cell. */
    @Test
    fun aViewOfNoCellStillGetsOne() {
        assertApproximated("478x228", 480 + 40, 721, 96)
        assertApproximated("238x126", 1, 1, -1)
        for (w in 0..600 step 7) {
            for (h in 0..800 step 13) {
                for (sp in listOf(0, 41, 46, 55, 69, 96)) {
                    val cell = resolve(w, h, sp)
                    assertEquals(listOf(w, h), listOf(cell.metrics.w, cell.metrics.h))
                    assertEquals(cell.exact, cell.note == null)
                    assertEquals(cell.exact, !cell.metrics.derived)
                    assertNotNull(CellTableGen.byKey(cell.metrics.key))
                }
            }
        }
    }

    // Step 6 is in every assertion above: the cell has the reported size.

    @Test
    fun theNoteNamesTheView() {
        val view = ViewInfo(238, 103, 46, gridW = 30, gridH = 9, true, Align.RIGHT, false)
        assertEquals(
            "view=238x103 grid=30x9 text=46 key=238x126",
            CellResolver.resolve(view, CellTableGen).note,
        )
    }

    /** With the boundaries off the cells have the same sizes; `FieldEnv` carries the setting. */
    @Test
    fun theBoundariesTheAlignmentAndThePreviewChangeNoCell() {
        for ((w, h, sp) in listOf(Triple(238, 126, 46), Triple(238, 103, 46))) {
            val expected = resolve(w, h, sp)
            val views = listOf(
                view(w, h, sp, boundaries = false),
                view(w, h, sp, align = Align.LEFT),
                view(w, h, sp, align = Align.CENTER),
                view(w, h, sp, preview = true),
            )
            for (other in views) assertEquals(expected, CellResolver.resolve(other, CellTableGen))
        }
    }

    /** The engine takes the cell as it is: the main value sits on the moved baseline. */
    @Test
    fun aDerivedCellIsReadyForTheEngine() {
        val engine = FieldFixtures.engine(FakeMetrics)
        val own = engine.cell("238x126")
        val short = engine.cell(resolve(238, 103, 46))
        assertEquals(own.baseline - 23, short.baseline)
        assertEquals(own.valueRight, short.valueRight, 0.0)
        assertEquals(listOf(true, false), listOf(own.exact, short.exact))
    }

    private companion object {
        /** The height of a round digit, in parts of the value size. */
        const val DIGIT_HEIGHT = 0.723

        /** The least px between a name and a number in the Karoo's own full-width cells. */
        const val CLEAR = 8
    }
}
