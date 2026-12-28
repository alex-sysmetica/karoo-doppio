package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * One example field [shot] on a band of drafting paper across the screen, the panel [id], 150 px
 * high: Style's example over its strips, On tap's field with its bell. No stop; [spoken] is what
 * it says. The column moves down by the band and [gapAfter].
 */
internal fun exampleBand(
    col: Column<BuildCtx>,
    id: String,
    shot: FieldShot,
    spoken: String,
    gapAfter: Int,
) {
    val panel = RectPx(0.0, col.y, Dims.SCREEN_W.toDouble(), BAND_H)
    col.put(
        Panel(
            id = ElementId(id),
            rect = panel,
            inner = centred(id, panel, shot),
            spoken = Speak.image(spoken),
        ),
    )
    col.y = panel.y + panel.h + gapAfter
}

/**
 * The field [shot] at [Dims.EXAMPLE_SCALE], centred on the [paper]: the inner element of the
 * panel [id]. One card of a specialty field ([FieldShot.card]) is as high as a Blend's field.
 */
internal fun centred(id: String, paper: RectPx, shot: FieldShot): Field {
    val h = PreviewCell.H * Dims.EXAMPLE_SCALE
    val card = shot.card != null
    val scale = if (card) h / SpecialCell.H else Dims.EXAMPLE_SCALE
    val w = (if (card) SpecialCell.CARD_W else PreviewCell.W) * scale
    return Field(
        id = ElementId("$id.inner"),
        rect = RectPx(paper.x + (paper.w - w) / 2, paper.y + (paper.h - h) / 2, w, h),
        shot = shot,
        scale = scale,
        rotationDeg = 0.0,
    )
}

/**
 * The spoken text of an example of [main] with [second]: the empty cup, or each value's name with
 * the sample its field [shot] shows.
 */
internal fun exampleLabel(
    ctx: BuildCtx,
    shot: FieldShot,
    main: ValueDef?,
    second: ValueDef?,
): String {
    val content = shot.content
    val values = (content as? FieldContent.Cards)?.cards?.getOrNull(shot.card ?: 0)
        ?: content as? FieldContent.Values
    if (values == null || main == null) return ctx.t[StringIds.FIELD_EXAMPLE_EMPTY_LABEL]
    val mainName = ctx.valueNames[main.name]
    val mainText = (values.main as? MainText.Text)?.text.orEmpty()
    if (second == null) {
        return ctx.t.format(StringIds.FIELD_EXAMPLE_SINGLE_LABEL, mainName, mainText)
    }
    return ctx.t.format(
        StringIds.FIELD_EXAMPLE_PAIR_LABEL,
        mainName,
        mainText,
        ctx.valueNames[second.name],
        sampleOf(values.second),
    )
}

/** The spoken text of [shot], the example of Blend [slot]. */
internal fun exampleLabel(ctx: BuildCtx, shot: FieldShot, slot: Slot): String =
    exampleLabel(ctx, shot, ctx.ui.fields[slot.n - 1])

/** The spoken text of [shot], the example of the pair [config]. */
internal fun exampleLabel(ctx: BuildCtx, shot: FieldShot, config: FieldConfig): String =
    exampleLabel(
        ctx, shot, config.main?.let(ctx.catalogue::byId), config.second?.let(ctx.catalogue::byId),
    )

/** What a second value shows, as the design says it: a zone as `Z` and its number, `Z2.9`. */
private fun sampleOf(second: Second?): String = when (second) {
    is Second.Text -> second.text
    is Second.Zone -> "$ZONE_MARK${second.n}${second.tenth?.let { ".$it" }.orEmpty()}"
    else -> ""
}

/**
 * The demo row of an example that is no Blend of the rider's: SPEED 27.8 with AVG SPEED 21.5,
 * Style's own (KE-136).
 */
internal const val EXAMPLE_FIELD = "style_ex-sec"

private const val BAND_H = 150.0

/** How the design writes a zone sample: `Z3` for zone 3. */
private const val ZONE_MARK = "Z"
