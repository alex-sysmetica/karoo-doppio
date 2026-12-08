package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Side
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldPair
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

/**
 * The colour page's grid, for `tint` and `colour`: the preview `pv`, then the offered colours
 * `c0` … through the kit's [swatchTiles], four to a row, with their stops.
 *
 * With [wizard] the preview is a Baseline and a Header field side by side and a pick moves the
 * focus to `next`; else it is one field in the rider's style on the drafting-paper panel and the
 * focus stays.
 */
fun swatchGrid(col: Column<BuildCtx>, wizard: Boolean) {
    val ctx = col.ctx
    val shown = ctx.ui.style.colour
    val offered = ColourTableGen.rows.filter { it.offered }
    // A reserved colour is stored as it is but no list names it: it is spoken by its id.
    val colourName = ColourTableGen.byId(shown)?.name?.let { ctx.t[it] } ?: shown.value
    val top = col.y
    val key = ctx.route.screen.id
    if (wizard) {
        col.put(
            FieldPair(
                id = PREVIEW,
                rect = RectPx(0.0, top, Dims.SCREEN_W.toDouble(), PAIR_H),
                a = Samples.demo(ctx, DemoFieldsGen.of("${key}_pv_a"), BASELINE),
                b = Samples.demo(ctx, DemoFieldsGen.of("${key}_pv_b"), HEADER),
                scale = SCALE,
                pad = PAIR_PAD,
                spoken = Speak.image(ctx.t.format(StringIds.TINT_EXAMPLE_LABEL, colourName)),
            ),
        )
    } else {
        val panel = RectPx(Dims.COL_X.toDouble(), top, Dims.COL_W.toDouble(), PANEL_H)
        col.put(
            Panel(
                id = PREVIEW,
                rect = panel,
                inner = centred(panel, Samples.demo(ctx, DemoFieldsGen.of("${key}_pv"))),
                spoken = Speak.image(ctx.t.format(StringIds.COLOUR_EXAMPLE_LABEL, colourName)),
            ),
        )
    }
    col.y = top + if (wizard) PAIR_BELOW else PANEL_BELOW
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
}

/** The field [shot] at [SCALE], centred in the [panel]: the panel's inner element. */
private fun centred(panel: RectPx, shot: FieldShot): Field {
    val w = PreviewCell.W * SCALE
    val h = PreviewCell.H * SCALE
    return Field(
        id = ElementId("${PREVIEW.id}.inner"),
        rect = RectPx(panel.x + (panel.w - w) / 2, panel.y + (panel.h - h) / 2, w, h),
        shot = shot,
        scale = SCALE,
        rotationDeg = 0.0,
    )
}

private val PREVIEW = ElementId("pv")

/** The two examples of the wizard: a Baseline field with the main icon first, a Header field. */
private val BASELINE = StylePatch(layout = Layout.BASELINE, iconOrder = IconOrder.MAIN_FIRST)
private val HEADER =
    StylePatch(layout = Layout.HEADER, secondarySide = Side.RIGHT, secondaryLine = Line.BELOW)

/** The examples are laid out at the preview cell and drawn at 95 %. */
private const val SCALE = 0.95

/**
 * The pair across the screen, 12 px from each edge; the swatches start 128 px under its top,
 * 8 px under it as each row under the one before.
 */
private const val PAIR_H = 120.0
private const val PAIR_PAD = 12
private const val PAIR_BELOW = 128

/** The panel; the swatches start 168 px under its top. */
private const val PANEL_H = 150.0
private const val PANEL_BELOW = 168

/**
 * Four tiles to a row, 12 px from either edge as the pair, 8 px apart across and down, so a ring
 * leaves the same 3 px to the picked tile beside it or under it, and the setup's three rows end
 * above the pills' line (owner, 2026-12-08, KE-105).
 */
private const val PER_ROW = 4
private const val GRID_X = 12
private const val PITCH_X = 116
private const val PITCH_Y = 117
