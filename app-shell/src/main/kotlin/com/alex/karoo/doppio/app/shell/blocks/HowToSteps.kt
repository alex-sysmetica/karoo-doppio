package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.numberedSteps
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines

/**
 * The three steps that add Doppio to a ride page, for `done` and `howto`, through the kit's
 * [numberedSteps] from the column's y. Each step's picture is tinted in the page's colour: the
 * pictures ship one version per rider colour.
 */
fun howToSteps(col: Column<BuildCtx>) {
    val ctx = col.ctx
    val tint = ctx.ui.style.colour
    numberedSteps(
        col,
        STEPS.mapIndexed { i, (picture, text) ->
            Step(
                id = ElementId("s${i + 1}"),
                rect = Column.rect(Dims.STEP_H.toDouble()),
                n = i + 1,
                picture = picture.ref(tint),
                lines = Lines.split(ctx.t[text], TextStyle.BODY, TEXT_W, ctx.measure),
            )
        },
        GAP,
    )
}

private val STEPS = listOf(
    PictureIds.STEP_1 to StringIds.HOWTO_STEP_1,
    PictureIds.STEP_2 to StringIds.HOWTO_STEP_2,
    PictureIds.STEP_3 to StringIds.HOWTO_STEP_3,
)

/**
 * A step under the one before, 12 px apart: one every 88 px while each is 76 high. Its text beside
 * the number and the picture, 296 px wide.
 */
private const val GAP = 12
private const val TEXT_W = 296.0
