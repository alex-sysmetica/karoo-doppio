package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Swatch
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.swatchTiles
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.max

/**
 * The colour page's grid, for `tint` and `colour`: the preview `pv`, then the offered colours
 * `c0` … through the kit's [swatchTiles], four to a row, with their stops.
 *
 * With [wizard] the preview is a Baseline and a Header field side by side ([examplePair]) and a
 * pick moves the focus to `next`; else it is one field in the rider's style on the
 * drafting-paper panel, a band across the screen, with the page's line `desc` under it on the
 * paper ([PanelLine]), and the focus stays.
 *
 * The page starts on the swatch of the stored colour ([Column.start]). A colour this build draws
 * but does not offer has no swatch: the page starts on the first one.
 */
fun swatchGrid(col: Column<BuildCtx>, wizard: Boolean) {
    val ctx = col.ctx
    val shown = ctx.ui.style.colour
    val offered = ColourTableGen.rows.filter { it.offered }
    // A reserved colour is stored as it is but no list names it: it is spoken by its id.
    val colourName = ColourTableGen.byId(shown)?.name?.let { ctx.t[it] } ?: shown.value
    val top = col.y
    val key = ctx.route.screen.id
    val below: Double
    if (wizard) {
        col.examplePair(
            a = Samples.demo(ctx, DemoFieldsGen.of("${key}_pv_a"), EXAMPLE_BASELINE),
            b = Samples.demo(ctx, DemoFieldsGen.of("${key}_pv_b"), HEADER),
            spoken = ctx.t.format(StringIds.TINT_EXAMPLE_LABEL, colourName),
            id = PREVIEW.id,
            y = top,
        )
        below = PAIR_BELOW.toDouble()
    } else {
        val line = PanelLine(ctx, ctx.t[StringIds.COLOUR_DESC])
        val paper = RectPx(0.0, top, Dims.SCREEN_W.toDouble(), OVER_LINE_H)
        val panel = paper.copy(h = paper.h + line.room)
        col.put(
            Panel(
                id = PREVIEW,
                rect = panel,
                inner = centred(paper, Samples.demo(ctx, DemoFieldsGen.of("${key}_pv"))),
                spoken = Speak.image(ctx.t.format(StringIds.COLOUR_EXAMPLE_LABEL, colourName)),
            ),
        )
        col.put(line.on(panel, "desc"))
        below = panel.h + PANEL_GAP
    }
    col.y = top + below
    swatchTiles(
        col,
        offered.mapIndexed { i, def ->
            val id = ElementId("c$i")
            val name = ctx.t[requireNotNull(def.name) { "No name of ${def.id.value}" }]
            val selected = def.id == shown
            PickerItem(
                Swatch(
                    id = id,
                    rect = RectPx(0.0, 0.0, Dims.SWATCH_W.toDouble(), Dims.SWATCH_H.toDouble()),
                    colour = def.id.ref(),
                    name = name,
                    selected = selected,
                ),
                Stop(
                    id = StopId(id.id),
                    element = id,
                    pill = if (selected) null else PillWord.SELECT,
                    spoken = Speak.option(
                        ctx,
                        name,
                        selected,
                        ctx.texts.positionColour(i + 1, offered.size),
                    ),
                    press = { c ->
                        c.editor.style { it.copy(colour = def.id) }
                        if (wizard) Outcome(focus = NEXT) else null
                    },
                ),
            )
        },
        PER_ROW,
        PITCH_X,
        PITCH_Y,
        x = GRID_X,
    )
    col.start = StopId("c${max(0, offered.indexOfFirst { it.id == shown })}")
}

/** The field [shot] at [Dims.EXAMPLE_SCALE], centred on the [paper]: the panel's inner element. */
private fun centred(paper: RectPx, shot: FieldShot): Field {
    val w = PreviewCell.W * Dims.EXAMPLE_SCALE
    val h = PreviewCell.H * Dims.EXAMPLE_SCALE
    return Field(
        id = ElementId("${PREVIEW.id}.inner"),
        rect = RectPx(paper.x + (paper.w - w) / 2, paper.y + (paper.h - h) / 2, w, h),
        shot = shot,
        scale = Dims.EXAMPLE_SCALE,
        rotationDeg = 0.0,
    )
}

private val PREVIEW = ElementId("pv")

/**
 * The wizard's second example, a Header field with the line below; its first is Baseline with
 * the main icon first ([EXAMPLE_BASELINE]).
 */
private val HEADER = StylePatch(layout = Layout.HEADER, secondaryLine = Line.BELOW)

/** The swatches start 8 px under the pair ([EXAMPLE_PAIR_H]), as each row under the last. */
private const val PAIR_BELOW = EXAMPLE_PAIR_H + 8

/** The panel's paper over its line, the field in the middle; the swatches 18 px under the panel. */
private const val OVER_LINE_H = 172.0
private const val PANEL_GAP = 18

/**
 * Four tiles to a row, 12 px from either edge as the pair, 8 px apart across and down, so a ring
 * leaves the same 3 px to the picked tile beside it or under it, and the setup's three rows end
 * above the pills' line (KE-105).
 */
private const val PER_ROW = 4
private const val GRID_X = 12
private const val PITCH_X = 116
private const val PITCH_Y = 117
