package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.PresetDef
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.gen.PresetIds
import com.alex.karoo.doppio.app.core.model.gen.PresetTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.pour
import com.alex.karoo.doppio.app.shell.poured
import com.alex.karoo.doppio.app.shell.style
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.floor
import kotlin.math.max

/**
 * The six preset cards `p0` … `p5` of `setup1` and `presets`, two to a row under the column
 * names, which start at the column's y, and their stops: the Baseline presets on the left, the
 * Header ones on the right, each column under its layout's name.
 *
 * The cards run 12 px from the screen's edges, 8 px apart both ways. Each carries a short name on
 * one line, what sets it apart in its column ([shortName]), and its tick at the bottom right
 * (KE-105); its spoken label keeps the preset's full name. The fields are as large as the page
 * lets them be down to [Dims.BOTTOM], 80 % at most: the page never scrolls.
 *
 * The selected card is the preset the style matches ([Presets.match]), and the page starts on it;
 * with no match no card is selected and the page starts on `p0`. Each card draws the same example
 * in the preset's own keys, with the rider's sizes, bold and colour, and their Long names on a
 * Baseline card; in the setup it is the setup's SPEED example ([SETUP_SPEED]), so Back to the cups
 * keeps the look the rider picked. On the page of one field (KE-199) it is that field, as the pick
 * would leave it. A pick applies the preset's own keys; with [wizard] the focus moves to
 * `next`, else the page pops.
 */
fun presetGrid(col: Column<BuildCtx>, wizard: Boolean) {
    val ctx = col.ctx
    val rows = PresetTableGen.rows
    val match = Presets.match(ctx.style)
    val captions = rows.map {
        Lines.split(ctx.t[shortName(it)], TextStyle.CAPTION, CAPTION_W, ctx.measure)
    }
    // The layout's name over each column, from its first card: centred, in the rider's colour
    // (KE-105).
    rows.take(PER_ROW).forEachIndexed { k, def ->
        val name = if (def.layout == Layout.HEADER) StringIds.HEADER else StringIds.BASELINE
        col.put(
            Text(
                ElementId("col$k"),
                RectPx(xOf(k), col.y, CARD_W, HEAD_H),
                style = TextStyle.CAPTION,
                lines = listOf(ctx.t[name]),
                align = TextAlign.CENTER,
                accent = true,
            ),
        )
    }
    val top = col.y + HEAD_H + HEAD_GAP
    // Each row as high as its card with the most caption lines needs; the fields as large as the
    // rows' room lets them be.
    val lines = captions.chunked(PER_ROW).map { row -> row.maxOf { it.size } }
    val fixed = lines.sumOf { FieldOptionCard.byNameHeight(0.0, it, FIELDS_TOP) }
    val room = Dims.BOTTOM - top - (lines.size - 1) * GAP_Y - fixed - ROUNDING
    val scale = floor(room / (lines.size * PreviewCell.H) * 100).div(100)
        .coerceIn(MIN_SCALE, MAX_SCALE)
    val heights = lines.map { FieldOptionCard.byNameHeight(scale, it, FIELDS_TOP) }
    val tops = heights.runningFold(top) { y, h -> y + h + GAP_Y }
    rows.forEachIndexed { i, def ->
        val id = ElementId("p$i")
        val selected = def.id == match
        val name = ctx.t[def.name]
        col.put(
            FieldOptionCard(
                id = id,
                rect = RectPx(xOf(i % PER_ROW), tops[i / PER_ROW], CARD_W, heights[i / PER_ROW]),
                fields = listOf(
                    ofField(ctx, def) ?: Samples.demo(
                        ctx,
                        DemoFieldsGen.of(demoOf(ctx, id, wizard)),
                        patchOf(def, wizard),
                    ),
                ),
                caption = captions[i],
                tickAt = TickAt.BY_NAME,
                selected = selected,
                scale = scale,
                fieldsTop = FIELDS_TOP,
            ),
        )
        col.stop(
            Stop(
                id = StopId(id.id),
                element = id,
                pill = if (wizard && selected) null else PillWord.SELECT,
                spoken = Speak.option(
                    ctx,
                    ctx.texts.joinPeriod(name, ctx.t[def.spoken]),
                    selected,
                    ctx.texts.positionOption(i + 1, rows.size),
                ),
                press = { c ->
                    c.pour(def.id)
                    if (wizard) Outcome(focus = NEXT) else Outcome(pop = 1)
                },
            ),
        )
    }
    col.start = StopId("p${max(0, rows.indexOfFirst { it.id == match })}")
    col.y = tops.last()
}

/** The field in the route as a pick of [def] would leave it; `null` on the page of all Blends. */
private fun ofField(ctx: BuildCtx, def: PresetDef): FieldShot? {
    ctx.route.special?.let { return Samples.ofSpecial(ctx, it, style = ctx.poured(def.id)) }
    return ctx.route.slot?.let { Samples.ofSlot(ctx, it, ctx.poured(def.id)) }
}

/**
 * What sets a preset apart in its column, on one line (KE-105): Classic for the plain Baseline
 * and Header, else what the preset adds.
 */
private fun shortName(def: PresetDef): StringId = when (def.id) {
    PresetIds.BASELINE_SECOND_COLOUR, PresetIds.HEADER_SECOND_COLOUR ->
        StringIds.PRESET_SHORT_SECOND_IN_COLOUR
    PresetIds.BASELINE_SECOND_FIRST -> StringIds.PRESET_SHORT_SECOND_FIRST
    PresetIds.HEADER_ABOVE -> StringIds.PRESET_SHORT_ABOVE_THE_NAME
    else -> StringIds.PRESET_SHORT_CLASSIC
}

/**
 * What a preset card forces on the style of all Blends: the preset's own keys, and the zones as the
 * design draws them by default. A pick changes no font setting ([Presets.apply]), so a card looks
 * the same whichever preset the rider picked (KE-105). In the setup ([wizard]) Main size is Per
 * field: after a Baseline cup the setup asks it on the next page, and a Header field is always
 * Per field. The sizes, the fonts and the colour stay the rider's, and so does Long names on a
 * Baseline card; a Header field always shortens (KE-163).
 */
private fun patchOf(def: PresetDef, wizard: Boolean) = keysOf(def).copy(
    mainSize = if (wizard) MainSize.PER_FIELD else null,
    zoneColours = ZoneColours.SHADES,
    zoneTint = ZoneTint.ALWAYS_COLOUR,
)

/** The preset's own keys, all a pick writes. */
private fun keysOf(def: PresetDef) = StylePatch(
    layout = def.layout,
    iconOrder = def.iconOrder,
    secondaryLine = def.line,
    highlight = def.highlight,
)

/** The example of the card [id]: the setup's SPEED in the setup, else the page's own. */
private fun demoOf(ctx: BuildCtx, id: ElementId, wizard: Boolean): String =
    if (wizard) SETUP_SPEED else "${ctx.route.screen.id}_${id.id}"

/** The left edge of the column [k]. */
private fun xOf(k: Int): Double = EDGE + k * (CARD_W + GAP_X)

/**
 * Two cards to a row, 12 px from the screen's edges and 8 px apart, as Match your kit's
 * colours; each row 8 px under the one before. The caption over the card less its left edge
 * (14 px) and the tick by the name (40 px with its gap).
 */
private const val PER_ROW = 2
private const val EDGE = 12.0
private const val GAP_X = 8.0
private const val GAP_Y = 8.0
private const val CARD_W = (Dims.SCREEN_W - 2 * EDGE - GAP_X) / PER_ROW
private const val CAPTION_W = CARD_W - 54

/** A column's name: centred over its column, 26 high, 4 px over its first card. */
private const val HEAD_H = 26.0
private const val HEAD_GAP = 4.0

/**
 * The fields: 8 px under the card's top, 6 inside its border, so that they can be larger
 * (KE-105); 80 % at most, half size at the least, where the page would rather scroll.
 */
private const val FIELDS_TOP = 8.0
private const val MAX_SCALE = 0.8
private const val MIN_SCALE = 0.5

/** Room for each row's height rounding up to a whole pixel. */
private const val ROUNDING = 3.0
