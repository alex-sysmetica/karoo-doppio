package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldLoop
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

// What the pages about new fields share, the last ones of the pages after an update (KE-214).

/**
 * A page about a new field: the version's line with Skip beside it unless [skip] is `false`, the
 * [heading], a [body] of a few lines, and [content] under it.
 */
internal fun newFieldPage(
    ctx: BuildCtx,
    heading: StringId,
    body: StringId,
    skip: Boolean = true,
    content: Column<BuildCtx>.() -> Unit,
): ScreenFrame<BuildCtx> = firstRunPage(
    ctx,
    skip = SkipKind.UPDATE.takeIf { skip },
    next = UpdatePages.next(ctx),
    start = NEXT,
    back = !ctx.root,
    version = null,
) {
    newInEyebrow()
    setupHeading(ctx.t[heading])
    y = BODY_Y
    val lines = Lines.split(ctx.t[body], TextStyle.BODY, Dims.COL_W.toDouble(), ctx.measure)
    val rect = Column.rect(Heights.bodyText(lines.size))
    add(Text(ElementId("p"), rect, style = TextStyle.BODY, lines = lines), UNDER_BODY)
    content()
}

/** The drafting paper `panel` at the column's y, [h] high: its rect. The column stays. */
internal fun Column<BuildCtx>.paper(h: Double): RectPx {
    val rect = RectPx(Dims.COL_X.toDouble(), y, Dims.COL_W.toDouble(), h)
    put(Panel(id = ElementId("panel"), rect = rect, inner = null))
    return rect
}

/**
 * The field [shot], [w] px wide, set down on the [paper] at ([x], [y]) from its corner, with the
 * soft shadow of a card. [loop]: the field on a ride, in the cell of [shot].
 */
internal fun Column<BuildCtx>.onPaper(
    paper: RectPx,
    id: String,
    shot: FieldShot,
    x: Double,
    y: Double,
    w: Double,
    spoken: String,
    loop: FieldLoop? = null,
) {
    val wide = shot.cellKey == SpecialCell.KEY
    val scale = w / if (wide) SpecialCell.W else PreviewCell.W
    val h = scale * if (wide) SpecialCell.H else PreviewCell.H
    put(
        Field(
            id = ElementId(id),
            rect = RectPx(paper.x + x, paper.y + y, w, h),
            shot = shot,
            scale = scale,
            rotationDeg = 0.0,
            shadow = true,
            loop = loop?.at(shot.cellKey),
            spoken = Speak.image(spoken),
        ),
    )
}

/** The small text [id] at the column's y, with [gapAfter] px under it. */
internal fun Column<BuildCtx>.note(id: String, text: String, gapAfter: Int = 0) {
    val rect = RectPx(Dims.COL_X.toDouble(), y, Dims.COL_W.toDouble(), 0.0)
    y = grownText(id, text, rect) + gapAfter
}

/**
 * This page with [config] in the place [EXAMPLE], whatever the rider has there: so an example goes
 * the way of a real field, and nothing is stored.
 */
internal fun BuildCtx.showing(config: SpecialConfig): BuildCtx = BuildCtx(
    ui = ui.copy(specials = ui.specials.mapIndexed { i, own -> if (i == 0) config else own }),
    route = route, view = view, t = t, valueNames = valueNames, names = names, measure = measure,
    fieldProbe = fieldProbe, catalogue = catalogue, env = env, root = root, editor = editor,
    texts = texts, debug = debug, voices = voices,
)

/** The place an example of a specialty field borrows ([showing]). */
internal val EXAMPLE = SpecialSlot(1)

/** The body starts 6 px under the heading, and 18 px are under it. */
private const val BODY_Y = 118.0
private const val UNDER_BODY = 18
