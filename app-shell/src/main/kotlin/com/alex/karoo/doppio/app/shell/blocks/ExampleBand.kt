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
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.isThere
import com.alex.karoo.doppio.app.core.model.zoneKind
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldLoop
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.SpecialSizes
import com.alex.karoo.doppio.app.shell.Specialty
import com.alex.karoo.doppio.app.shell.Trio
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * One example field [shot] on a band of drafting paper across the screen, the panel [id], 150 px
 * high, for a full-width field [WIDE_BAND_H]: Style's example over its strips, On tap's field with
 * its bell. No stop; [spoken] is what it says, [loop] the field on a ride. The column moves down by
 * the band and [gapAfter].
 */
internal fun exampleBand(
    col: Column<BuildCtx>,
    id: String,
    shot: FieldShot,
    spoken: String,
    gapAfter: Int,
    loop: FieldLoop? = null,
) {
    val wide = shot.cellKey == SpecialCell.KEY && shot.card == null
    val h = if (wide) WIDE_BAND_H else BAND_H
    val panel = RectPx(0.0, col.y, Dims.SCREEN_W.toDouble(), h)
    col.put(
        Panel(
            id = ElementId(id),
            rect = panel,
            inner = centred(id, panel, shot).copy(loop = loop?.at(shot.cellKey)),
            spoken = Speak.image(spoken),
        ),
    )
    col.y = panel.y + panel.h + gapAfter
}

/**
 * The field [shot] at [Dims.EXAMPLE_SCALE], centred on the [paper]: the inner element of the
 * panel [id]. One card of a Trio ([FieldShot.card]) is as high as a Blend's field, and a
 * full-width field is as large as a Trio on its own page.
 */
internal fun centred(id: String, paper: RectPx, shot: FieldShot): Field {
    val row = shot.cellKey == SpecialCell.KEY
    val card = shot.card != null
    val scale = when {
        card -> PreviewCell.H * Dims.EXAMPLE_SCALE / SpecialCell.H
        row -> SpecialSizes.scaleOf(SpecialCell.KEY)
        else -> Dims.EXAMPLE_SCALE
    }
    val h = (if (row) SpecialCell.H else PreviewCell.H) * scale
    val w = when {
        card -> SpecialCell.CARD_W
        row -> SpecialCell.W
        else -> PreviewCell.W
    } * scale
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
        // A zone bar shows how far through the zone the rider is, and no number for it.
        sampleOf(values.second, tenths = !shot.style.zoneBar),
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

/**
 * The spoken text of the specialty field [slot]: a Trio's name and the names of its main values, a
 * field of one value as a Blend of that value and its average, or the empty cup.
 */
internal fun exampleLabel(ctx: BuildCtx, slot: SpecialSlot): String {
    val config = ctx.ui.specials[slot.n - 1]
    if (!config.isThere(ctx.catalogue)) return ctx.t[StringIds.FIELD_EXAMPLE_EMPTY_LABEL]
    if (config.zoneKind != null) {
        return exampleLabel(ctx, Samples.ofSpecial(ctx, slot), config.cards.first())
    }
    return ctx.t.format(
        StringIds.FIELD_EXAMPLE_SINGLE_LABEL,
        Specialty.name(ctx, slot),
        Trio.values(ctx, config),
    )
}

/** The one field a Style page is about, as its examples draw it, and what they say. */
internal class OwnExample(val shot: FieldShot, val spoken: String)

/** The field in the route of a Style page; `null` on the pages of the style of all Blends. */
internal fun ownExample(ctx: BuildCtx): OwnExample? {
    ctx.route.special?.let { return OwnExample(Samples.ofSpecial(ctx, it), exampleLabel(ctx, it)) }
    return ctx.route.slot?.let {
        val shot = Samples.ofSlot(ctx, it)
        OwnExample(shot, exampleLabel(ctx, shot, it))
    }
}

/**
 * What a second value shows, as the design says it: a zone as `Z` and its number, `Z2.9` where the
 * field shows [tenths]. That is the rider's setting: the example itself may have no room for the
 * tenth beside a wide main value.
 */
private fun sampleOf(second: Second?, tenths: Boolean): String = when (second) {
    is Second.Text -> second.text
    is Second.Zone -> {
        val tenth = second.tenth?.takeIf { tenths }?.let { ".$it" }.orEmpty()
        "$ZONE_MARK${second.n}$tenth"
    }
    else -> ""
}

/**
 * The demo row of an example that is no Blend of the rider's: SPEED 27.8 with AVG SPEED 21.5,
 * Style's own (KE-136).
 */
internal const val EXAMPLE_FIELD = "style_ex-sec"

private const val BAND_H = 150.0

/** Of a Trio, 421 × 130, with as much paper over and under it as beside it. */
internal const val WIDE_BAND_H = 188.0

/** How the design writes a zone sample: `Z3` for zone 3. */
private const val ZONE_MARK = "Z"
