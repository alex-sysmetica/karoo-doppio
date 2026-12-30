package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import com.alex.karoo.doppio.ui.kit.segWidths

/** The ids of an [optionStrip]: its [name], its [box], and its options, `<stops>-0` on. */
internal class StripIds(val name: String, val box: String, val stops: String)

/**
 * A setup page's choice as a strip (KE-105): its [name], as high as its lines, and 6 px under it
 * the segmented box with one stop per word, the word [current] picked. The box stands 12 px from
 * the screen's edges, its name 12 px in from the box. The column moves down by both and
 * [gapAfter].
 *
 * [pick] answers ● on the word at its index, the one already picked too: what that does is the
 * page's own rule.
 */
internal fun optionStrip(
    col: Column<BuildCtx>,
    ids: StripIds,
    name: String,
    words: List<String>,
    current: Int,
    gapAfter: Int = 0,
    pick: (BuildCtx, Int) -> Outcome?,
) {
    val ctx = col.ctx
    val lines = Lines.split(name, TextStyle.TITLE, STRIP_W - 2 * NAME_IN, ctx.measure)
    col.add(
        Text(
            ElementId(ids.name),
            Column.rect(
                Heights.text(TextStyle.TITLE, lines.size),
                x = STRIP_X + NAME_IN,
                w = STRIP_W - 2 * NAME_IN,
            ),
            style = TextStyle.TITLE,
            lines = lines,
        ),
        NAME_GAP,
    )
    val box = ElementId(ids.box)
    val rect = Column.rect(Dims.SEG_H.toDouble(), x = STRIP_X, w = STRIP_W)
    col.add(segmented(ctx, box, rect, words, current), gapAfter)
    words.forEachIndexed { k, word ->
        val selected = k == current
        col.stop(
            Stop(
                id = StopId("${ids.stops}-$k"),
                element = box,
                pill = if (selected) null else PillWord.SELECT,
                spoken = Speak.option(
                    ctx,
                    word,
                    selected,
                    ctx.texts.positionOptionIn(k + 1, words.size, name),
                ),
                press = { c -> pick(c, k) },
            ),
        )
    }
}

/**
 * A strip `seg-<key>` of a page on grey (KE-147): one stop `<key>` on it as a whole, and inside
 * it one per option, `<key>-<k>`, on part k. ● on the whole goes inside, to the option [current];
 * ● there gives it to [pick], the current one too, and comes back out. The page stays. [name] is
 * spoken only: the page writes it over the strip. [onGrey] `false`: the same on a white page.
 */
internal fun greyStrip(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    key: String,
    name: String,
    words: List<String>,
    current: Int,
    gapAfter: Int,
    onGrey: Boolean = true,
    pick: (BuildCtx, Int) -> Unit,
) {
    val rect = Column.listRect(Dims.SEG_H.toDouble())
    col.add(segmented(ctx, stripBox(key), rect, words, current, onGrey), gapAfter)
    stripStops(col, ctx, key, name, words, current, pick)
}

/**
 * A [greyStrip] at [rect], in a card the page has placed already (KE-176). The column stays where
 * it is: the card has the strip's room.
 */
internal fun greyStripAt(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    key: String,
    name: String,
    words: List<String>,
    current: Int,
    rect: RectPx,
    pick: (BuildCtx, Int) -> Unit,
) {
    col.put(segmented(ctx, stripBox(key), rect, words, current, onGrey = true))
    stripStops(col, ctx, key, name, words, current, pick)
}

private fun stripBox(key: String) = ElementId("seg-$key")

/** The stops of a [greyStrip]: the one on it as a whole, and inside it one per option. */
private fun stripStops(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    key: String,
    name: String,
    words: List<String>,
    current: Int,
    pick: (BuildCtx, Int) -> Unit,
) {
    val box = stripBox(key)
    val whole = StopId(key)
    col.stop(
        Stop(
            id = whole,
            element = box,
            pill = PillWord.CHANGE,
            spoken = Speak.button(ctx.texts.joinPeriod(name, words[current])),
            press = { Outcome(focus = StopId("$key-$current")) },
        ),
    )
    words.forEachIndexed { k, word ->
        col.stop(
            Stop(
                id = StopId("$key-$k"),
                element = box,
                within = whole,
                pill = PillWord.SELECT,
                spoken = Speak.option(
                    ctx,
                    word,
                    k == current,
                    ctx.texts.positionOptionIn(k + 1, words.size, name),
                ),
                press = { c ->
                    pick(c, k)
                    null
                },
            ),
        )
    }
}

/** The segmented box [id] at [rect]: its [words] share its width ([segWidths]). */
internal fun segmented(
    ctx: BuildCtx,
    id: ElementId,
    rect: RectPx,
    words: List<String>,
    current: Int,
    onGrey: Boolean = false,
): Segmented {
    val room = rect.w - 2.0 * Dims.SEG_INSET - Dims.SEG_GAP * (words.size - 1)
    return Segmented(
        id = id,
        rect = rect,
        options = words,
        selected = current,
        widths = segWidths(words, room, ctx.measure),
        onGrey = onGrey,
    )
}

/** The box 12 px from the screen's edges, its name 12 px in from the box and 6 px over it. */
private const val STRIP_X = 12.0
private const val STRIP_W = Dims.SCREEN_W - 2 * STRIP_X
private const val NAME_IN = 12.0
private const val NAME_GAP = 6
