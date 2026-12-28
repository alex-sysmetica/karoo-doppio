package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.WideFieldCard
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The card [id] with the full-width [field] over [title], [sub] and [tags]; ● answers with [press].
 */
internal fun wideFieldCard(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    id: String,
    field: FieldShot,
    title: String,
    sub: String,
    tags: List<FieldTag> = emptyList(),
    press: (BuildCtx) -> Outcome?,
) {
    val titleLines = Lines.split(title, TextStyle.TITLE, WideFieldCard.TEXT_W, ctx.measure)
    val subLines = Lines.split(sub, TextStyle.SUB, WideFieldCard.TEXT_W, ctx.measure)
    val element = ElementId(id)
    col.add(
        WideFieldCard(
            id = element,
            rect = Column.listRect(WideFieldCard.height(titleLines.size, subLines.size, tags.size)),
            field = field,
            title = titleLines,
            sub = subLines,
            tags = tags.map { it.below(ctx) },
        ),
    )
    val label = tags.fold(ctx.texts.joinPeriod(title, sub)) { said, tag -> tag.spoken(ctx, said) }
    col.stop(
        Stop(
            id = StopId(id),
            element = element,
            pill = PillWord.OPEN,
            spoken = Speak.button(label),
            press = press,
        ),
    )
}

/**
 * The card [id] of a list with the half-width [field] beside [title], [sub] and [tags], as a
 * Blend's on Fields; ● answers with [press]. [spoken]: what it says before its tags, the title
 * before the second line.
 */
internal fun fieldCard(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    id: String,
    field: FieldShot,
    title: String,
    sub: String,
    tags: List<FieldTag> = emptyList(),
    spoken: String = ctx.texts.joinPeriod(title, sub),
    press: (BuildCtx) -> Outcome?,
) {
    val titleLines = Lines.split(title, TextStyle.TITLE, FieldCard.LIST_TEXT_W, ctx.measure)
    val subLines = Lines.split(sub, TextStyle.SUB, FieldCard.LIST_TEXT_W, ctx.measure)
    val element = ElementId(id)
    col.add(
        FieldCard(
            id = element,
            rect = Column.listRect(Heights.card(titleLines.size, subLines.size, tags.size)),
            field = field,
            title = titleLines,
            sub = subLines,
            chevron = true,
            previewW = FieldCard.LIST_PREVIEW_W,
            selected = false,
            tags = tags.map { it.below(ctx) },
        ),
    )
    val label = tags.fold(spoken) { said, tag -> tag.spoken(ctx, said) }
    col.stop(
        Stop(
            id = StopId(id),
            element = element,
            pill = PillWord.OPEN,
            spoken = Speak.button(label),
            press = press,
        ),
    )
}

/** The small grey text [id] of a page, as high as its lines, with [gapAfter] px under it. */
internal fun smallText(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    id: String,
    text: StringId,
    gapAfter: Int = 0,
) {
    val lines = Lines.split(ctx.t[text], TextStyle.SMALL, Dims.COL_W.toDouble(), ctx.measure)
    col.add(
        Text(
            id = ElementId(id),
            rect = Column.rect(Heights.text(TextStyle.SMALL, lines.size)),
            style = TextStyle.SMALL,
            lines = lines,
        ),
        gapAfter,
    )
}
