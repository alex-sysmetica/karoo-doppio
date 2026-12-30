package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.updating
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.ceil
import kotlin.math.max

// The texts the pages place in the boxes the design draws for them, and the setup pages' heading
// and the line under it. The heading keeps its box; the line grows with its lines
// (`Column.growBody`). Each puts one text, so it extends the column as `Column.put` does; a block
// that lays out several elements takes the column first (`switchRow`, `swatchGrid`).

/**
 * Adds a text in [style] in the box [rect] the design draws for it, split at the box's width by
 * the line breaker. Body and small text then take the room their lines need and move what is
 * under them ([Column.growBody]); a text of any other style keeps the box as it is, whatever the
 * lines. [spoken]: a text that is read on its own, such as a heading.
 */
fun Column<BuildCtx>.fixedText(
    id: String,
    rect: RectPx,
    style: TextStyle,
    text: String,
    spoken: Spoken? = null,
) {
    val lines = Lines.split(text, style, rect.w, ui.measure)
    put(Text(ElementId(id), rect, style = style, lines = lines, spoken = spoken))
}

/** Adds a heading: a [fixedText] spoken as a heading, with [label] as its spoken label. */
fun Column<BuildCtx>.fixedHeading(
    id: String,
    rect: RectPx,
    style: TextStyle,
    text: String,
    label: String = text,
) = fixedText(id, rect, style, text, Speak.heading(label))

/** The heading of a setup page, `h`, at the top of the body, with [label] as its spoken label. */
fun Column<BuildCtx>.setupHeading(text: String, label: String = text) =
    fixedHeading("h", SETUP_HEADING, TextStyle.H2, text, label)

/**
 * A small text in [rect], as high as its lines are at once, so that what is under it knows its
 * room and `Column.growBody` moves nothing. Returns its bottom.
 */
fun Column<BuildCtx>.grownText(id: String, text: String, rect: RectPx): Double {
    val lines = Lines.split(text, TextStyle.SMALL, rect.w, ui.measure)
    val h = max(rect.h, ceil(TextStyle.SMALL.pitchPx * lines.size))
    put(Text(ElementId(id), rect.copy(h = h), style = TextStyle.SMALL, lines = lines))
    return rect.y + h
}

/**
 * The version's line, `step`, on a page that asks a rider who is set up already after an update:
 * where the dots of a setup page are, and as they are it stays there while the page scrolls.
 */
fun Column<BuildCtx>.newInEyebrow() {
    val version = if (ctx.updating) UpdatePages.VERSION else ctx.env.versionName
    val text = ctx.t.format(StringIds.VOICE_NEW, version)
    val lines = Lines.split(text, TextStyle.EYEBROW, EYEBROW.w, ui.measure)
    put(
        Text(
            ElementId("step"), EYEBROW, fixed = true, style = TextStyle.EYEBROW, lines = lines,
            spoken = Speak.text(text),
        ),
    )
}

/** It ends before the Skip pill. */
private val EYEBROW =
    RectPx(Dims.COL_X.toDouble(), 21.0, 280.0, Heights.text(TextStyle.EYEBROW, 1))

/**
 * A setup page's line under the heading: 26 high at y 114. The content starts under it at
 * [Dims.SETUP_CONTENT_Y].
 */
internal val SETUP_DESC = RectPx(Dims.COL_X.toDouble(), 114.0, Dims.COL_W.toDouble(), 26.0)

/** A setup page's heading: 40 high at the top of the body. */
private val SETUP_HEADING =
    RectPx(Dims.COL_X.toDouble(), Dims.INTRO_TOP.toDouble(), Dims.COL_W.toDouble(), 40.0)
