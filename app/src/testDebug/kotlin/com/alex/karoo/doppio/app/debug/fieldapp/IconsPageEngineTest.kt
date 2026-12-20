package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.catalogue.Role
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.FieldMetrics
import com.alex.karoo.doppio.app.core.field.FieldSpec
import com.alex.karoo.doppio.app.core.field.LegendInk
import com.alex.karoo.doppio.app.core.field.RowInk
import com.alex.karoo.doppio.app.core.field.RowProbe
import com.alex.karoo.doppio.app.core.field.RowSpan
import com.alex.karoo.doppio.app.core.field.TextBox
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNamesEn
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Icons page and the field engine name the same drawings: every icon the engine plans for a
 * value, in every role and with the lap average bar off and on, is on the page of its style under
 * that value's name, and the page shows no icon the engine plans for none, but for those marked as
 * used by no value yet.
 */
class IconsPageEngineTest {
    private val engine = FieldEngine(
        tokens = FieldTokensGen,
        cells = CellTableGen,
        iconInk = LegendInk(HeaderIconsGen, BaselineIconsGen, IconInkGen),
        iconChoices = IconChoicesGen,
        headerIcons = HeaderIconsGen,
        baselineIcons = BaselineIconsGen,
        metrics = EvenMetrics,
    )
    private val context = FieldAppContext("en")

    /** The icons of the plan of [pick] in [style] and cell [key]: the main's, then the second's. */
    private fun planned(pick: SlotPick, style: StyleSettings, key: String): List<IconId> {
        val state = FieldAppState(style = style)
        val content = StatePlan.content(Slot(1), pick, context.assemble(state))
        val spec = FieldSpec(engine.cell(key), content, state.fieldStyle(), state.env())
        return engine.plan(spec).ops.filterIsInstance<DrawOp.Icon>().map { it.id }
    }

    /** [planned] in the first cell that has room for both icons of the pair. */
    private fun both(pick: SlotPick, style: StyleSettings): List<IconId> = checkNotNull(
        CellTableGen.all.firstNotNullOfOrNull { cell ->
            planned(pick, style, cell.key).takeIf { it.size == 2 }
        },
    ) { "no cell shows both icons of $pick" }

    /** What the engine draws in [set]'s style: each drawing with the values it stands for. */
    private fun drawn(set: IconSet): Map<IconId, Set<String>> {
        val drawn = HashMap<IconId, MutableSet<String>>()
        for (value in context.catalogue.values) for (bar in listOf(false, true)) {
            val partner =
                if (value.id == ValueIds.SPEED) ValueIds.HEART_RATE else ValueIds.SPEED
            val name = FieldNamesEn.name(value.fieldName).full
            val style = IconExample(SlotPick(value.id, partner), bar).style(set)
            fun add(pick: SlotPick, at: Int) {
                drawn.getOrPut(both(pick, style)[at]) { mutableSetOf() } += name
            }
            if (value.role != Role.SECOND_ONLY) add(SlotPick(value.id, partner), at = 0)
            if (value.role != Role.MAIN_ONLY) add(SlotPick(partner, value.id), at = 1)
        }
        return drawn
    }

    @Test
    fun thePageNamesEveryIconByTheValuesTheEngineDrawsItFor() {
        for (set in IconSet.entries) {
            val uses = IconUses(set)
            val page = IconFamilies.icons(set).associate { icon ->
                val names = uses.of(icon).filter { it.inCatalogue }.map { it.name }
                set.drawing(icon) to names.toSet()
            }
            assertEquals(set.label, drawn(set), page.filterValues { it.isNotEmpty() })
            val others = IconFamilies.icons(set).filter { page[set.drawing(it)].isNullOrEmpty() }
            assertEquals(set.label, NO_VALUE + IconIds.DP_GLYPH, others.toSet())
        }
    }

    /** The field under an icon is planned with that very icon in it. */
    @Test
    fun theFieldOfAnIconDrawsIt() {
        for (set in IconSet.entries) {
            val uses = IconUses(set)
            for (icon in IconFamilies.icons(set)) {
                val example = uses.example(icon) ?: continue
                val plan = planned(example.pick, example.style(set), FieldPlanner.ICON_CELL)
                assertTrue("${set.label}: ${icon.value}: $plan", set.drawing(icon) in plan)
            }
        }
    }

    private companion object {
        /** The marks drawn for a max or a min no value has yet, and the wind. */
        val NO_VALUE = setOf(
            IconIds.SP_TR_MIN_SPEED, IconIds.SP_TRC_MIN_BOLT, IconIds.SP_TR_MAX_HEART,
            IconIds.SP_TR_MIN_HEART, IconIds.SP_TRK_MAX_CADENCE, IconIds.SP_TRK_MIN_CADENCE,
            IconIds.WIND,
        )

        /**
         * A font of even numbers: which icon is drawn hangs on no measurement. Its glyphs have
         * the ink of a slanted stroke, as the rates' slash is drawn from the font's own.
         */
        object EvenMetrics : FieldMetrics {
            override val id: String = "even/none"
            override val standIn: Boolean = true

            override fun text(face: Face, sizePx: Double, text: String): TextBox = TextBox(
                advance = text.length * sizePx / 2,
                inkLeft = 0.0,
                inkRight = text.length * sizePx / 2,
                ascent = 0.7 * sizePx,
                descent = 0.1 * sizePx,
            )

            override fun rows(probe: RowProbe): RowSpan =
                RowSpan(-probe.baselineRow, -probe.baselineRow)

            override fun glyphRows(face: Face, sizePx: Int, ch: Char): List<RowInk> =
                List(2 * sizePx) { y -> RowInk(y, 0.1 * sizePx, sizePx - y / 3.0) }
        }
    }
}
