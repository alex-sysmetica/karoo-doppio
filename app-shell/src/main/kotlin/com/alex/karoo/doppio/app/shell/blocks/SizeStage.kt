package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldLoop
import com.alex.karoo.doppio.app.shell.FieldStage
import com.alex.karoo.doppio.app.shell.FieldSteps
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The field [shot] of a page in the middle of its drafting panel `ex`, or the empty cup. The panel
 * goes from side to side and is [height] high; its page puts it right under the title bar, and the
 * column goes on under the line over the first row, which is 2 px high (KE-146).
 *
 * A tap on the panel shows the field at its next size of [sizes], which the page forgets when the
 * rider goes back; a line at the panel's bottom says so. The empty cup, and a field that is
 * [still], has one size, no tap and no line. [spoken]: what the panel says. [loop]: the field on a
 * ride, at whatever size is shown ([Samples.ride]).
 *
 * [more]: what else a finger does with the cards of a row, on a line of its own (KE-242). The panel
 * is as much higher, and the field keeps its room. At a size that shows one card alone the line is
 * left out and its room stays, so that nothing moves from one size to the next.
 */
internal fun sizeStage(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    shot: FieldShot,
    sizes: FieldSteps,
    height: Double,
    spoken: String,
    still: Boolean = false,
    loop: FieldLoop? = null,
    more: StringId? = null,
) {
    val steps = sizes.takeIf { shot.content != null && !still }
    val key = steps?.known(ctx.view.example) ?: shot.cellKey
    val tap = ctx.t[StringIds.FIELD_RESIZE_HINT]
    val line = if (steps == null) null else PanelLine(ctx, tap)
    val lines = if (line == null || more == null) line else PanelLine(ctx, tap, ctx.t[more])
    val under = lines?.room ?: 0.0
    val high = height + under - (line?.room ?: 0.0)
    val panel = Column.rect(high, x = 0.0, w = Dims.SCREEN_W.toDouble()).copy(y = col.y)
    val id = ElementId(STAGE)
    col.add(
        Panel(
            id = id,
            rect = panel,
            // The column moves the panel to its place, and it with it.
            inner = FieldStage(
                id = ElementId("${id.id}.inner"),
                rect = panel.copy(h = high - under),
                shot = shot.copy(cellKey = key),
                next = steps?.let { shot.copy(cellKey = it.after(key)) },
                scale = sizes.scaleOf(key),
                animated = !ctx.ui.app.reduceAnimation,
                loop = loop?.at(key),
            ),
            spoken = Speak.image(spoken),
            shadow = false,
        ),
        AFTER_PANEL,
    )
    if (steps == null || line == null || lines == null) return
    val hint = if (sizes.isWide(key)) lines else line
    col.put(hint.on(panel.copy(h = high - under + hint.room), "exHint"))
    col.touch(
        TouchTarget(id) { c -> Outcome(view = c.view.copy(example = steps.after(key))) },
    )
}

/** The panel of a [sizeStage]. */
internal const val STAGE = "ex"

/** The height of a panel with a line: the largest field ends 10 px over the line. */
internal const val STAGE_H = 232.0

private const val AFTER_PANEL = 2
