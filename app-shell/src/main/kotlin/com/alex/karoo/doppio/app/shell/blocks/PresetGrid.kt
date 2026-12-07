package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.PresetDef
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.gen.PresetTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.max

/**
 * The six preset cards `p0` … `p5` of `setup1` and `presets`, two to a row from the column's y,
 * and their stops.
 *
 * The selected card is the preset the style matches ([Presets.match]), and the page starts on it;
 * with no match no card is selected and the page starts on `p0`. Each card draws the same example
 * in the preset's own keys, with the rider's Long names, sizes and colour. A pick applies the
 * preset's own keys; with [wizard] the focus moves to `next`, else the page pops.
 */
fun presetGrid(col: Column<BuildCtx>, wizard: Boolean) {
    val ctx = col.ctx
    val rows = PresetTableGen.rows
    val match = Presets.match(ctx.ui.style)
    val captions = rows.map {
        Lines.split(ctx.t[it.name], TextStyle.CAPTION, CAPTION_W, ctx.measure)
    }
    // A row of cards is as high as its taller card's caption needs; each row under the one before.
    val heights = captions.chunked(PER_ROW).map { row ->
        row.maxOf { FieldOptionCard.cornerHeight(it.size, CARD_H) }
    }
    val tops = heights.runningFold(col.y) { y, h -> y + h + GAP_Y }
    rows.forEachIndexed { i, def ->
        val id = ElementId("p$i")
        val selected = def.id == match
        val name = ctx.t[def.name]
        col.put(
            FieldOptionCard(
                id = id,
                rect = RectPx(
                    (Dims.COL_X + i % PER_ROW * PITCH_X).toDouble(),
                    tops[i / PER_ROW],
                    CARD_W,
                    heights[i / PER_ROW],
                ),
                fields = listOf(
                    Samples.demo(
                        ctx,
                        DemoFieldsGen.of("${ctx.route.screen.id}_${id.id}"),
                        patchOf(def),
                    ),
                ),
                caption = captions[i],
                tickAt = TickAt.CORNER,
                selected = selected,
                scale = SCALE,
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
                    c.editor.style { Presets.apply(it, def.id) }
                    if (wizard) Outcome(focus = NEXT) else Outcome(pop = 1)
                },
            ),
        )
    }
    col.start = StopId("p${max(0, rows.indexOfFirst { it.id == match })}")
    col.y = tops.last()
}

/**
 * What a preset card forces on the rider's style: the preset's own keys, and the zones as the
 * design draws them by default. Long names, the sizes and the colour stay the rider's.
 */
private fun patchOf(def: PresetDef) = StylePatch(
    layout = def.layout,
    iconOrder = def.iconOrder,
    secondarySide = def.side,
    secondaryLine = def.line,
    highlight = def.highlight,
    zoneColours = ZoneColours.SHADES,
    zoneTint = ZoneTint.ALWAYS_COLOUR,
    zoneMeter = true,
)

/**
 * Two cards to a row, 210 × 150, or as high as a caption on two lines needs
 * ([FieldOptionCard.cornerHeight]); 222 px apart across, and each row 12 px under the one before,
 * as far as across. The field at 70 %; the caption over 184 px.
 */
private const val PER_ROW = 2
private const val PITCH_X = 222
private const val GAP_Y = 12
private const val CARD_W = 210.0
private const val CARD_H = 150.0
private const val SCALE = 0.7
private const val CAPTION_W = CARD_W - 26
