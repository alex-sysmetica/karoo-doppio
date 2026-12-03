package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.NameParityTest.Companion.options
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.layout.NameLayout
import com.alex.karoo.doppio.app.core.field.layout.NameLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Long names on two lines: a Japanese name has no spaces, so it breaks in the middle, the first
 * line the longer one. Only where a name in words would break too: in a cell with two lines, and
 * when the name does not fit on one.
 */
class CjkWrapTest {
    private val engine = FieldFixtures.engine(FakeMetrics)

    /** 238 px wide, two lines of 29 px: 12 fake characters fit beside one icon. */
    private val twoLines = engine.cell("238x126")

    private fun lines(full: String, longNames: LongNames = LongNames.WRAP, cell: Cell = twoLines) =
        engine.nameLines(cell, FieldName(full, emptyList()), 1, longNames)

    @Test
    fun aLongJapaneseNameBreaksInTheMiddle() {
        assertEquals(listOf("ラップ平均パワ", "ー目標までの"), lines("ラップ平均パワー目標までの"))
        assertEquals(listOf("残り獲得標高残り", "獲得標高残り獲得"), lines("残り獲得標高残り獲得標高残り獲得"))
        assertEquals(listOf("POIまでの獲得", "標高の合計です"), lines("POIまでの獲得標高の合計です"))
    }

    @Test
    fun aNameThatFitsStaysOnOneLine() = assertEquals(listOf("残り獲得標高"), lines("残り獲得標高"))

    @Test
    fun aNameWithASpaceBreaksAtTheSpace() =
        assertEquals(listOf("心拍ゾーン", "平均パワーの目標"), lines("心拍ゾーン 平均パワーの目標"))

    @Test
    fun aLatinNameWithoutASpaceIsNeverCut() =
        assertEquals(listOf("GESCHWINDIGKEIT"), lines("GESCHWINDIGKEIT"))

    @Test
    fun aCellWithOneLineHasNoSecond() {
        val one = engine.cell("478x148")
        assertEquals(1, one.m.labelLines)
        val long = "ラップ平均パワー目標までの残り獲得標高の合計です心拍"
        assertEquals(listOf(long), lines(long, cell = one))
    }

    @Test
    fun shortenNeverBreaksAName() =
        assertEquals(1, lines("ラップ平均パワー目標までの", LongNames.SHORTEN).size)

    /** The names of the recording that the rule applies to: their lines and where they sit. */
    @Test
    fun everyRecordedNameBreaksInItsHalves() = FieldFixtures.read(FieldFixtures.NAMES) { gz ->
        val recorded = FieldFixtures.engine()
        val le = FieldFixtures.layoutEnv()
        var cases = 0
        FixtureLoader.names(gz).filter { it.cjkWrap }.forEach { case ->
            val cell = recorded.cell(case.cellKey)
            val was = NameLines.layout(cell, case.name, case.icons, case.options(), le)
            assertEquals(case.id, case.halves, was.lines.map { it.text })
            assertEquals(case.id, NameLayout.How.WRAPPED, was.how)
            assertEquals(
                case.id,
                CellTableGen.byKey(case.cellKey)?.capsTop2?.map { it.toDouble() },
                was.lines.map { it.capsTop },
            )
            was.lines.forEach { line ->
                assertTrue("${case.id} ${line.text}", line.inkLeft >= was.left - Diff.PX)
                assertTrue("${case.id} ${line.text}", line.size <= cell.m.labelSize)
            }
            cases++
        }
        println("CjkWrapTest: $cases passed")
        assertTrue("no such name in the fixtures", cases > 0)
    }
}
