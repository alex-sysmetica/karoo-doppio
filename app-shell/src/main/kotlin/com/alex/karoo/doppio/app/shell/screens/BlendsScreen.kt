package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.GroupDef
import com.alex.karoo.doppio.app.core.catalogue.HouseBlend
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.i18n.gen.PluralIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.model.ZoneDetail
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Cup
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.blocks.FieldTag
import com.alex.karoo.doppio.app.shell.blocks.categoryPicker
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `blends`, House blends: the catalogue's house blends in their categories on one
 * picker page, for the Blend or the card of a specialty field its route names ([Cup]).
 *
 * Each blend is a card `b<k>`, `k` its place in the whole blend list, also while a filter shows
 * one category. The card shows the blend as a field, in the style of the Blend being filled, with
 * its two value names and its line, and the tag [FieldTag.AUTO_SWITCH] when a value of it switches
 * by itself. The filter Auto-switch shows those blends, each category under its band, and Workout
 * and Lap, the last two chips, show the blends with a value of that group. The card of
 * the Blend's current pair is selected, and the page opens on it, else on its section header, else
 * on `b0`.
 *
 * ● on a card pours that blend's main and second value into the Blend and goes back; ● on the
 * current one keeps it and goes back. Either says what it did.
 */
object BlendsScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val cup = Cup.of(ctx.route)
        val field = cup.of(ctx.ui)
        val catalogue = ctx.catalogue
        val categories = catalogue.blendCategories
        val current = catalogue.blendOf(field.main, field.second)
        val all = catalogue.blends.withIndex().toList()
        val cur = all.firstOrNull { it.value == current }?.index
        val section = categories.indexOfFirst { it.id == current?.category }
        val byCategory = all.groupBy { it.value.category }

        fun cards(category: GroupDef, list: List<IndexedValue<HouseBlend>>) =
            list.mapIndexed { j, (k, blend) ->
                card(ctx, cup, blend, k, k == cur, category, j, list.size)
            }
        return categoryPicker(
            ctx = ctx,
            bar = StringIds.BAR_HOUSE_BLENDS,
            categories = categories,
            noun = PluralIds.N_BLENDS,
            lead = PickerItem(intro(ctx, cup), stop = null),
            leadGap = INTRO_GAP,
            items = { category -> cards(category, byCategory[category.id].orEmpty()) },
            itemGap = CARD_GAP,
            tagged = { filter, category ->
                val list = byCategory[category.id].orEmpty()
                cards(category, list.filter { catalogue.finds(filter, it.value) })
            },
            filters = catalogue.blendFilters,
            closing = null,
            start = listOf(
                cur?.let { StopId("b$it") },
                StopId("h$section").takeIf { section >= 0 },
                StopId("b0"),
            ),
            onGrey = true,
        )
    }

    /** The text in front of the sections: it names what is being filled. No stop. */
    private fun intro(ctx: BuildCtx, cup: Cup) = Text(
        id = ElementId("intro"),
        rect = Column.rect(INTRO_H),
        style = TextStyle.SMALL,
        lines = Lines.split(
            when (cup) {
                is Cup.Blend -> ctx.t.format(StringIds.BLENDS_INTRO, cup.slot.n)
                is Cup.Card -> ctx.t[StringIds.TRIO_BLENDS_INTRO]
            },
            TextStyle.SMALL,
            Dims.COL_W.toDouble(),
            ctx.measure,
        ),
    )

    /**
     * The card of [blend], blend [k] of the whole list and item [j] of the [n] of its [category],
     * and its stop.
     */
    private fun card(
        ctx: BuildCtx,
        cup: Cup,
        blend: HouseBlend,
        k: Int,
        selected: Boolean,
        category: GroupDef,
        j: Int,
        n: Int,
    ): PickerItem<BuildCtx> {
        val id = ElementId("b$k")
        val main = nameOf(ctx, blend.main)
        val second = nameOf(ctx, blend.second)
        val line = ctx.t[blend.line]
        val title = Lines.split(
            ctx.t.format(StringIds.PAIR_TITLE, main, second),
            TextStyle.TITLE,
            FieldCard.LIST_TEXT_W,
            ctx.measure,
        )
        val sub = Lines.split(line, TextStyle.SUB, FieldCard.LIST_TEXT_W, ctx.measure)
        val auto = FieldTag.AUTO_SWITCH.takeIf { ctx.catalogue.isAuto(blend) }
        val tags = listOfNotNull(auto?.below(ctx))
        val label = ctx.t.format(
            StringIds.BLENDS_CARD_LABEL,
            FieldTag.spoken(ctx, valueOf(ctx, blend.main), main),
            FieldTag.spoken(ctx, valueOf(ctx, blend.second), second),
            line,
        )
        return PickerItem(
            FieldCard(
                id = id,
                rect = Column.listRect(Heights.card(title.size, sub.size, tags.size)),
                field = Samples.ofBlend(ctx, blend),
                title = title,
                sub = sub,
                chevron = true,
                previewW = FieldCard.LIST_PREVIEW_W,
                selected = selected,
                tags = tags,
            ),
            Stop(
                id = StopId(id.id),
                element = id,
                pill = PillWord.SELECT,
                spoken = Speak.option(
                    ctx,
                    label,
                    selected,
                    ctx.texts.positionOptionGroup(j + 1, n, ctx.t[category.name]),
                ),
                press = { c ->
                    if (!selected) {
                        cup.edit(c.editor) {
                            // A new zone starts with its number alone (KE-202).
                            it.copy(
                                main = blend.main,
                                second = blend.second,
                                zoneDetail = ZoneDetail.NONE,
                            )
                        }
                    }
                    Outcome(pop = 1, say = said(cup, blend, kept = selected))
                },
            ),
        )
    }

    /** What a press says: the pair, and the Blend or the card it is in now. */
    private fun said(cup: Cup, blend: HouseBlend, kept: Boolean): Said {
        val pair = listOf(Arg.Value(blend.main), Arg.Value(blend.second))
        return when (cup) {
            is Cup.Blend -> Said(
                if (kept) StringIds.SAID_KEPT else StringIds.SAID_POURED,
                pair + Arg.Num(cup.slot.n),
            )
            is Cup.Card ->
                Said(if (kept) StringIds.SAID_TRIO_KEPT else StringIds.SAID_TRIO_POURED, pair)
        }
    }

    /** A value's name by the value-name rule. A house blend holds offered values only. */
    private fun nameOf(ctx: BuildCtx, id: ValueId): String =
        ctx.valueNames[valueOf(ctx, id).name]

    private fun valueOf(ctx: BuildCtx, id: ValueId): ValueDef =
        checkNotNull(ctx.catalogue.byId(id)) { "no value ${id.value}" }

    /** The intro text and the gap under it. */
    private const val INTRO_H = 52.0
    private const val INTRO_GAP = 14

    /** Between two cards. */
    private const val CARD_GAP = Dims.LIST_GAP
}
