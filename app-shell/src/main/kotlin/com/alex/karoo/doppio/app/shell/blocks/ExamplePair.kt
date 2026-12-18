package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.ZoneLoop
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * Adds an example pair: two fields side by side across the screen, [EXAMPLE_PAIR_H] high, laid
 * out at the preview cell and drawn at [Dims.EXAMPLE_SCALE], 12 px from each edge, with one
 * [spoken] text. [loop]: the looping zone examples, `null` for the still frame alone. By default
 * it is a setup page's `pv` under the heading's line ([Dims.SETUP_CONTENT_Y]); [id] and [y] place
 * another. The column's y stays.
 *
 * Like [fixedText], it puts one element, so it extends the column as `Column.put` does; a block
 * that lays out several takes the column first.
 */
fun Column<BuildCtx>.examplePair(
    a: FieldShot,
    b: FieldShot,
    spoken: String,
    loop: ZoneLoop? = null,
    id: String = "pv",
    y: Double = Dims.SETUP_CONTENT_Y.toDouble(),
) {
    put(
        FieldPair(
            id = ElementId(id),
            rect = RectPx(0.0, y, Dims.SCREEN_W.toDouble(), EXAMPLE_PAIR_H.toDouble()),
            a = a,
            b = b,
            scale = Dims.EXAMPLE_SCALE,
            pad = PAIR_PAD,
            loop = loop,
            spoken = Speak.image(spoken),
        ),
    )
}

/** An example field in Baseline with the main icon first: `tint`'s first, both of `setup2`. */
internal val EXAMPLE_BASELINE =
    StylePatch(layout = Layout.BASELINE, iconOrder = IconOrder.MAIN_FIRST)

/**
 * The height of an example pair. What a page lays out under a pair at a fixed y counts from it:
 * the swatches of [swatchGrid], the second row of `intro3`, and what the Zones, Long names and
 * Font pages put under theirs.
 */
internal const val EXAMPLE_PAIR_H = 120

/** The pair's fields stand 12 px from each edge. */
private const val PAIR_PAD = 12
