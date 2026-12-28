package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.hasOwnStyle
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.core.model.known
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.FieldTag
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `fields`: the ten Blends, one card each, `f0` for Blend 1. A card shows the Blend's
 * field with its samples, its pair of value names and its number, and under them every tag of the
 * Blend ([FieldTag]): it holds an auto-switch value, it has a style of its own. It opens the Blend.
 *
 * A Blend without a main value, or with a value this build does not know, is an empty cup.
 */
object FieldsScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        menuPage(ctx, ctx.t[StringIds.BAR_FIELDS], top = TOP, exit = ctx.root) {
            val intro = ctx.t[StringIds.FIELDS_INTRO]
            add(
                Text(
                    id = ElementId("intro"),
                    rect = Column.rect(INTRO_H),
                    style = TextStyle.SMALL,
                    lines = Lines.split(intro, TextStyle.SMALL, Dims.COL_W.toDouble(), ctx.measure),
                ),
                GAP,
            )
            ctx.ui.fields.indices.forEach { i -> card(this, ctx, Slot(i + 1)) }
        }.copy(onGrey = true)

    /** The card of Blend [slot], `f<n - 1>`: ● opens the Blend. */
    private fun card(col: Column<BuildCtx>, ctx: BuildCtx, slot: Slot) {
        val id = ElementId("f${slot.n - 1}")
        val config = ctx.ui.fields[slot.n - 1]
        val title = titleOf(ctx, config)
        val sub = ctx.t.format(StringIds.BLEND_N, slot.n)
        val titleLines = Lines.split(title, TextStyle.TITLE, FieldCard.LIST_TEXT_W, ctx.measure)
        val subLines = Lines.split(sub, TextStyle.SUB, FieldCard.LIST_TEXT_W, ctx.measure)
        val tags = tagsOf(ctx, config)
        val named = ctx.t.format(StringIds.FIELDS_CARD_LABEL, slot.n, title)
        val label = tags.fold(named) { said, tag -> tag.spoken(ctx, said) }
        col.add(
            FieldCard(
                id = id,
                rect = Column.listRect(Heights.card(titleLines.size, subLines.size, tags.size)),
                field = Samples.ofSlot(ctx, slot),
                title = titleLines,
                sub = subLines,
                chevron = true,
                previewW = FieldCard.LIST_PREVIEW_W,
                selected = false,
                tags = tags.map { it.below(ctx) },
            ),
            GAP,
        )
        col.stop(
            Stop(
                id = StopId(id.id),
                element = id,
                pill = PillWord.OPEN,
                spoken = Speak.button(label),
                press = { Outcome(go = Route(ScreenId.FIELD, slot = slot)) },
            ),
        )
    }

    /** The tags of a Blend that pours, in their order. An empty cup has none. */
    private fun tagsOf(ctx: BuildCtx, config: FieldConfig): List<FieldTag> {
        if (!config.pours(ctx.catalogue)) return emptyList()
        val values = listOfNotNull(config.main, config.second).map(ctx.catalogue::byId)
        return listOfNotNull(
            values.firstNotNullOfOrNull(FieldTag::of),
            FieldTag.CUSTOM_STYLE.takeIf { config.hasOwnStyle },
        )
    }

    /** Both value names, the main's name alone for a single shot, or Empty cup. */
    private fun titleOf(ctx: BuildCtx, config: FieldConfig): String {
        val main = config.main?.takeIf { config.pours(ctx.catalogue) }
            ?: return ctx.t[StringIds.EMPTY_CUP]
        val second = config.second ?: return nameOf(ctx, main)
        return ctx.t.format(StringIds.PAIR_TITLE, nameOf(ctx, main), nameOf(ctx, second))
    }

    /** A known value's name, in the field-names language. */
    private fun nameOf(ctx: BuildCtx, id: ValueId): String =
        ctx.valueNames[requireNotNull(ctx.catalogue.byId(id)) { "No value ${id.value}" }.name]
}

/**
 * A Blend pours, and shows a field, when it has a main value and every value it holds is known
 * to this build, as `Samples.ofSlot` draws it. Fields names these Blends and Home counts them.
 */
internal fun FieldConfig.pours(catalogue: Catalogue): Boolean = !isEmpty && known(catalogue)

/** The column's top, under the title bar. */
private const val TOP = 72

/** The intro: 52 high. Every part of the page is 12 px from the next. */
private const val INTRO_H = 52.0
private const val GAP = Dims.LIST_GAP
