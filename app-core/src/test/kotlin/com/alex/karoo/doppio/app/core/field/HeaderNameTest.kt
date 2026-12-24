package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNameIds
import com.alex.karoo.doppio.app.core.model.FieldNameId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Header with Long names on Shorten: a name never runs over the main icons (KE-155). */
class HeaderNameTest {
    private val engine = FieldFixtures.engine(FakeMetrics)

    private fun plan(key: String, name: FieldName, line: Line): FieldPlan = engine.plan(
        FieldSpec(
            cell = engine.cell(key),
            content = FieldContent.Values(
                name = name,
                icons = listOf(IconIds.HR_HEART),
                main = MainText.Text("142", live = true),
                second = Second.Text("136", IconIds.HR_HEART, live = true),
                nameProbe = NameProbe("142", "136"),
            ),
            style = baselineStyle.copy(layout = Layout.HEADER, line = line),
            env = FieldEnv(cardsOff = false),
        ),
    )

    /** The last short form too wide for every cell: it gets smaller text. */
    @Test
    fun aShortNameTooWideForItsRoomGetsSmaller() {
        val name = FieldName("N".repeat(60), listOf("S".repeat(40)))
        for (m in CellTableGen.all) for (line in Line.entries) {
            val plan = plan(m.key, name, line)
            val icon = plan.ops.filterIsInstance<DrawOp.Icon>()
                .single { it.role == ColourRole.MainIcon }
            val drawn = plan.ops.filterIsInstance<DrawOp.Line>().single()
            assertEquals("${m.key} $line", name.shorts.last(), drawn.text)
            assertTrue("${m.key} $line: $drawn", drawn.size < m.labelSize)
            assertTrue("${m.key} $line: $drawn over $icon", drawn.x >= icon.x + icon.box)
        }
    }

    /** In the recording only a name on two lines ([LongNames.WRAP]) is ever wider than its room. */
    @Test
    fun noNameOfAnyLanguageIsWiderThanItsRoom() = FieldFixtures.read(FieldFixtures.NAMES) { gz ->
        val names = FixtureLoader.names(gz).filter { it.mode != "wrap" }.toList()
        assertTrue("no name in the fixtures", names.isNotEmpty())
        names.forEach { assertFalse(it.id, it.overflow) }
    }

    /**
     * The Ukrainian names that had no form for a half-width Header have one, at full size or, for
     * the least space to the icons (KE-171), half a px under it.
     */
    @Test
    fun theLongUkrainianNamesKeepTheirSize() = FieldFixtures.read(FieldFixtures.NAMES) { gz ->
        val table = StringTables.fieldNames(Lang("uk"))
        val names = LONG_IN_UKRAINIAN.map(table::name)
        val drawn = FixtureLoader.names(gz).filter {
            it.lang == "uk" && it.mode == "shorten" && it.topLine && it.name in names
        }.toList()
        assertEquals(LONG_IN_UKRAINIAN.size, drawn.map { it.name }.distinct().size)
        for (case in drawn) {
            val full = engine.cell(case.cellKey).m.labelSize.toDouble()
            assertEquals(case.id, full, case.lines.single().size, 0.5)
        }
    }

    private companion object {
        val LONG_IN_UKRAINIAN: List<FieldNameId> = listOf(
            FieldNameIds.AVG_POWER, FieldNameIds.POWER_10S, FieldNameIds.LAP_AVG_POWER,
            FieldNameIds.ETA_AT_POI, FieldNameIds.ETA_AT_TOP, FieldNameIds.GRADE_TO_TOP,
            FieldNameIds.HEIGHT_TO_TOP,
        )
    }
}
