package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.layout.HeaderOptions
import com.alex.karoo.doppio.app.core.field.layout.NameLayout
import com.alex.karoo.doppio.app.core.field.layout.NameLines
import com.alex.karoo.doppio.app.core.field.layout.NameMode
import com.alex.karoo.doppio.app.core.field.layout.NameRules
import com.alex.karoo.doppio.app.core.field.layout.inkRight
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.core.values.AssembleCtx
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.core.values.UnitPrefs
import com.alex.karoo.doppio.app.core.values.UnitSystem
import com.alex.karoo.doppio.app.core.values.ZoneCounts
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The least space between a field's icons and its name ([NameRules.MIN_ICON_SPACE], KE-171): a
 * name that comes closer gets smaller and keeps its text and its lines, whatever its language.
 */
class NameSpaceTest {
    private val engine = FieldFixtures.engine(FakeMetrics)
    private val cells = CellTableGen.all.map { engine.cell(it.key) }

    /** [FakeMetrics], but [TIGHT] and [WORD] are [width] px wide at [full] px, [TWO] twice that. */
    private class Wide(private val width: Double, private val full: Int) :
        FieldMetrics by FakeMetrics {
        override fun text(face: Face, sizePx: Double, text: String): TextBox {
            val box = FakeMetrics.text(face, sizePx, text)
            val wide = when (text) {
                TIGHT.full, WORD -> width
                TWO.full -> 2 * width
                else -> return box
            } * sizePx / full
            return box.copy(advance = wide, inkRight = wide)
        }
    }

    private fun options(mode: NameMode) =
        HeaderOptions(mode, SecondaryRules.CURRENT.iconPairGap, noOverflow = true)

    /** [TIGHT] in [cell] beside [icons] icons, [spare] px narrower than its room at full size. */
    private fun laid(cell: Cell, icons: Int, spare: Double, mode: NameMode): NameLayout {
        fun at(metrics: FieldMetrics) =
            NameLines.layout(cell, TIGHT, icons, options(mode), FieldFixtures.layoutEnv(metrics))
        return at(Wide(at(FakeMetrics).room - spare, cell.m.labelSize))
    }

    /** Where the last icon's box ends in a header of [icons] icons. */
    private fun boxesEnd(cell: Cell, icons: Int): Double =
        cell.m.iconLeft + NameLines.iconsWidth(cell, icons, SecondaryRules.CURRENT.iconPairGap)

    /** It fits its room but stands too close: a little smaller, in half px, the text the same. */
    @Test
    fun aNameTooCloseToTheIconsGetsSmallerAndKeepsItsText() {
        for (cell in cells) for (icons in 1..2) for (mode in NameMode.entries) {
            val at = "${cell.m.key} $icons $mode"
            val name = laid(cell, icons, spare = 0.0, mode)
            val line = name.lines.single()
            assertEquals(at, TIGHT.full, line.text)
            assertEquals(at, NameLayout.How.SMALLER, name.how)
            assertTrue("$at: ${line.size}", line.size < cell.m.labelSize)
            assertEquals(at, 0.0, line.size * 2 % 1, 0.0)
            val space = line.inkLeft - boxesEnd(cell, icons)
            assertTrue("$at: $space px", space >= NameRules.MIN_ICON_SPACE - EPS)
            // The next half px up would be too close.
            val next = (line.size + 0.5) / line.size * (cell.inkRight - line.inkLeft)
            assertTrue(at, cell.inkRight - next < boxesEnd(cell, icons) + NameRules.MIN_ICON_SPACE)
        }
    }

    /** At the least space to the px, and with more: full size. */
    @Test
    fun aNameWithTheSpaceKeepsItsSize() {
        val enough = NameRules.MIN_ICON_SPACE - FieldFixtures.layoutEnv(FakeMetrics)
            .tokens.type.label.iconGap
        for (cell in cells) for (icons in 1..2) for (mode in NameMode.entries) {
            for (spare in listOf(enough, enough + 10)) {
                val name = laid(cell, icons, spare, mode)
                val at = "${cell.m.key} $icons $mode $spare"
                assertEquals(at, NameLayout.How.NATIVE, name.how)
                assertEquals(at, TIGHT.full, name.lines.single().text)
                assertEquals(at, cell.m.labelSize.toDouble(), name.size, 0.0)
            }
        }
    }

    /** Without icons there is nothing to keep clear of: a name may fill its room. */
    @Test
    fun aNameWithoutIconsFillsItsRoom() {
        for (cell in cells) for (mode in NameMode.entries) {
            val name = laid(cell, icons = 0, spare = 0.0, mode)
            assertEquals("${cell.m.key} $mode", NameLayout.How.NATIVE, name.how)
            assertEquals("${cell.m.key} $mode", cell.m.labelSize.toDouble(), name.size, 0.0)
        }
    }

    /** A name on two lines breaks where it did; only the line that is too close gets smaller. */
    @Test
    fun aWrappedNameBreaksWhereItDid() {
        val two = cells.filter { it.m.labelLines >= 2 }
        assertTrue(two.isNotEmpty())
        for (cell in two) {
            fun at(metrics: FieldMetrics) = NameLines.layout(
                cell, TWO, 2, options(NameMode.WRAP), FieldFixtures.layoutEnv(metrics),
            )
            val laid = at(Wide(at(FakeMetrics).room, cell.m.labelSize))
            assertEquals(cell.m.key, NameLayout.How.WRAPPED, laid.how)
            assertEquals(cell.m.key, listOf(WORD, "AB"), laid.lines.map { it.text })
            assertTrue(cell.m.key, laid.lines[0].size < cell.m.labelSize)
            assertEquals(cell.m.key, cell.m.labelSize.toDouble(), laid.lines[1].size, 0.0)
        }
    }

    /**
     * Every house blend in every language, cell and style, with numbers, with words and as the
     * fallback plan: no name stands closer to the icons on its line than the least space.
     */
    @Test
    fun noNameOfAnyLanguageStandsCloser() {
        val le = FieldFixtures.layoutEnv(FakeMetrics)
        var names = 0
        var smaller = 0
        for (lang in StringTables.langs) for (content in blends(lang)) for (style in styles) {
            val words = content.copy(main = MainText.Words("NO DATA"))
            for (cell in cells) for (values in listOf(content, words)) {
                val spec = FieldSpec(cell, values, style, FieldEnv(cardsOff = false))
                for (plan in listOf(engine.plan(spec), engine.safePlan(spec))) {
                    val lines = plan.ops.filterIsInstance<DrawOp.Line>()
                        .filter { it.text in plan.fit.name.split('\n') }
                    val row = plan.ops.filterIsInstance<DrawOp.Icon>()
                        .filter { style.layout == Layout.BASELINE || it.role in MAIN }
                    val end = row.maxOf { it.x + it.box + NameLines.legendPx(it.id, it.box, le) }
                    val left = lines.minOf { it.x }
                    val at = "${lang.value} ${cell.m.key} ${style.layout} ${plan.fit.name}"
                    val space = left - end
                    assertTrue("$at: $space px", space >= NameRules.MIN_ICON_SPACE - EPS)
                    names++
                    if (plan.fit.nameSize < cell.m.labelSize) smaller++
                }
            }
        }
        println("NameSpaceTest: $names names, $smaller smaller than full size")
        assertTrue(smaller in 1 until names)
    }

    /**
     * The tile of an empty field, a Blend's and a specialty field's, in every language, cell and
     * style: its glyph is an icon like any other, so the name keeps the least space to it, and
     * its whole text (KE-222). Every character is as wide as a kana here, the widest there is.
     */
    @Test
    fun noNameOfAnEmptyFieldStandsCloser() {
        val engine = FieldFixtures.engine(Kana)
        var smaller = 0
        for (lang in StringTables.langs) for ((name, tile) in emptyFields(lang)) {
            for (style in styles) for (cell in cells) {
                val spec = FieldSpec(cell, tile, style, FieldEnv(cardsOff = false))
                for (plan in listOf(engine.plan(spec), engine.safePlan(spec))) {
                    val at = "${lang.value} ${cell.m.key} ${style.layout} ${style.longNames} $name"
                    val drawn = plan.fit.name.split('\n')
                    val whole = name.filterNot { it == ' ' }
                    assertEquals(at, whole, drawn.joinToString("").filterNot { it == ' ' })
                    if (style.longNames == LongNames.SHORTEN) assertEquals(at, 1, drawn.size)
                    val glyph = plan.ops.filterIsInstance<DrawOp.Icon>().single()
                    val left = plan.ops.filterIsInstance<DrawOp.Line>()
                        .filter { it.text in drawn }.minOf { it.x }
                    val space = left - (glyph.x + glyph.box)
                    assertTrue("$at: $space px", space >= NameRules.MIN_ICON_SPACE - EPS)
                    if (plan.fit.nameSize < cell.m.labelSize) smaller++
                }
            }
        }
        assertTrue("no name got smaller", smaller > 0)
    }

    /** [FakeMetrics] with every character as wide as it is high. */
    private object Kana : FieldMetrics by FakeMetrics {
        override fun text(face: Face, sizePx: Double, text: String): TextBox {
            val wide = text.length * sizePx
            return FakeMetrics.text(face, sizePx, text).copy(advance = wide, inkRight = wide)
        }
    }

    /** The tiles of the first and the last place of both kinds, each with its name. */
    private fun emptyFields(lang: Lang): List<Pair<String, FieldContent>> {
        val ctx = ctx(lang)
        val blends = listOf(1, Blends.COUNT).map { n ->
            ctx.names.blend(n) to FieldAssembler.content(Slot(n), FieldConfig(), null, null, ctx)
        }
        val specials = listOf(1, Specials.COUNT).map { n ->
            ctx.names.special(n) to FieldAssembler.special(
                SpecialSlot(n), SpecialConfig(), emptyList(), emptyList(), ctx, emptyList(),
            )
        }
        return blends + specials
    }

    private val styles = Layout.entries.flatMap { layout ->
        LongNames.entries.filter { layout == Layout.BASELINE || it == LongNames.SHORTEN }
            .map { baselineStyle.copy(layout = layout, longNames = it) }
    }

    private fun ctx(lang: Lang) = AssembleCtx(
        units = UnitPrefs(UnitSystem.METRIC, UnitSystem.METRIC),
        zones = ZoneCounts(hr = 5, power = 7),
        names = StringTables.fieldNames(lang),
        fieldStrings = StringTables.strings(lang),
        catalogue = TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen),
        app = AppSettings(language = null),
        clock24h = true,
        zone = ZoneOffset.UTC,
    )

    private fun blends(lang: Lang): List<FieldContent.Values> {
        val ctx = ctx(lang)
        return HouseBlendTableGen.rows.map {
            val config = FieldConfig(main = it.main, second = it.second)
            FieldAssembler.sample(Slot(1), config, ctx) as FieldContent.Values
        }
    }

    private companion object {
        const val EPS = 1e-6
        const val WORD = "WORD"
        val TIGHT = FieldName("TIGHTNAME", listOf("T"))
        val TWO = FieldName("$WORD AB", emptyList())
        val MAIN = setOf(ColourRole.MainIcon, ColourRole.SingleIcon, ColourRole.IdleIcon)
    }
}
