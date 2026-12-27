package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.Tag
import com.alex.karoo.doppio.ui.TagAt
import com.alex.karoo.doppio.ui.TextStyle
import kotlin.math.ceil
import kotlin.math.max

/**
 * The heights of the boxes that hold a title and its second lines, from their counts of lines:
 * one rule per box, each from the box's own padding and the pitches of [TextStyle.TITLE] (36 px
 * a line) and [TextStyle.SUB] (30 px a line). A box is never lower than its design height and
 * grows by a line's pitch for each line more. The shell splits the lines with [Lines] and sizes
 * the box here; the view centres the block of lines in it.
 *
 * Also the room a text's lines take at its style's pitch ([text]), for a box the shell sizes
 * itself, such as a setting's name. [Column.growBody] gives body text, small text and numbered
 * steps theirs, each at its own pitch.
 */
object Heights {
    /** Between the title lines and the second lines. */
    const val TITLE_SUB_GAP = 2.0

    /**
     * Above and below a row's lines: a row stays [Dims.ROW_H] while its title and its second line
     * take one line each.
     */
    const val ROW_PAD = 17.5

    /**
     * A card with a field preview: its least height and the padding over and under its lines.
     * Nothing in it is nearer than 16 px to its top or its bottom (KE-146). The least height is
     * the preview's 92 with 16 over and under it. A line has room of its own over its capitals
     * and under its baseline: with it, the padding puts the first title's capitals 16 px from the
     * top and the last baseline 16 px from the bottom.
     */
    const val CARD_H = 124
    const val CARD_PAD_TOP = 9.0
    const val CARD_PAD_BOTTOM = 10.0

    /** An option's border and its padding, over and under its lines. */
    const val OPTION_BORDER = 2.0
    const val OPTION_PAD = 8.0

    /**
     * An option of a list on grey, over and under its lines (KE-146): with a line's own room, the
     * title's capitals are 20 px from its top and the last baseline 16 px from its bottom. The
     * title, larger and black, needs more over it than the grey second line under it to look even.
     */
    const val LIST_OPTION_PAD_TOP = 12.0
    const val LIST_OPTION_PAD_BOTTOM = 10.0

    /** The hint card: its least height and the padding over and under its lines. */
    const val HINT_H = 104
    const val HINT_PAD = 18.0

    /** The switch in a box: its least height and the padding over and under its title. */
    const val SWITCH_BOX_H = 64
    const val SWITCH_BOX_PAD = 8.0

    /** A callout beside an example: its least height. */
    const val CALLOUT_H = 80

    /** A tile of an example on a first-run page: its least height and its padding. */
    const val TILE_H = 128
    const val TILE_PAD = 14.0

    /** A line of a numbered step: body text, closer than the body style's own pitch. */
    val STEP_LINE: Double = TextStyle.BODY.sizePx * 1.3

    /** Over a tag under the lines. */
    private const val TAG_GAP = 6

    /**
     * What a tag under every line (`TagAt.BELOW`) adds to a block of lines: 6 over it, the tag,
     * and as much under it as a line has under its baseline.
     */
    const val TAG_LINE = TAG_GAP + Tag.H + 6

    /** From one tag under the lines to the next one under it: the tag and the room over it. */
    const val TAG_PITCH = Tag.H + TAG_GAP

    /** The room [n] tags take under every line, one under the other. */
    fun tags(n: Int): Double = if (n == 0) 0.0 else TAG_LINE + (n - 1) * TAG_PITCH

    /** The block of [titleLines] title lines and [subLines] second lines, the gap between. */
    fun block(titleLines: Int, subLines: Int): Double =
        TextStyle.TITLE.pitchPx * titleLines +
            if (subLines > 0) TITLE_SUB_GAP + TextStyle.SUB.pitchPx * subLines else 0.0

    /**
     * A navigation row's or a switch row's height: [Dims.ROW_H], or [ROW_PAD] over and under its
     * lines, whichever is more. 103 for one title line and one second line, 36 more for each
     * title line more, 30 more for each second line more, and [TAG_LINE] more for a tag under
     * them.
     */
    fun row(titleLines: Int, subLines: Int, tag: Tag? = null): Double =
        atLeast(Dims.ROW_H, 2 * ROW_PAD + block(titleLines, subLines) + line(tag))

    /**
     * A card with a field preview: [CARD_H], or its padding, its title lines, the gap and its
     * second lines, whichever is more. 124 up to three lines in all. The [tags] under them take
     * [Heights.tags] more.
     */
    fun card(titleLines: Int, subLines: Int, tags: Int = 0): Double = atLeast(
        CARD_H,
        CARD_PAD_TOP + TextStyle.TITLE.pitchPx * titleLines + TITLE_SUB_GAP +
            TextStyle.SUB.pitchPx * subLines + tags(tags) + CARD_PAD_BOTTOM,
    )

    /**
     * An option of a list: [min], the list's own design height, or its border, its padding and
     * its lines, whichever is more. 88 for one title line and one second line.
     */
    fun option(titleLines: Int, subLines: Int, min: Int): Double =
        atLeast(min, 2 * (OPTION_BORDER + OPTION_PAD) + block(titleLines, subLines))

    /**
     * An option of a list on grey (`Option.onGrey`): [LIST_OPTION_PAD_TOP] over its lines and
     * [LIST_OPTION_PAD_BOTTOM] under them. 90 for one title line and one second line, and
     * [TAG_LINE] more for a tag under them.
     */
    fun listOption(titleLines: Int, subLines: Int, tag: Tag? = null): Double = ceil(
        LIST_OPTION_PAD_TOP + block(titleLines, subLines) + line(tag) + LIST_OPTION_PAD_BOTTOM,
    )

    /** The hint card: [HINT_H], or [HINT_PAD] over and under its lines, whichever is more. */
    fun hint(titleLines: Int, subLines: Int): Double =
        atLeast(HINT_H, 2 * HINT_PAD + block(titleLines, subLines))

    /**
     * The switch in a box, a title without a second line: [SWITCH_BOX_H], or [SWITCH_BOX_PAD] over
     * and under its title lines, whichever is more.
     */
    fun switchBox(titleLines: Int): Double =
        atLeast(SWITCH_BOX_H, 2 * SWITCH_BOX_PAD + block(titleLines, 0))

    /**
     * A tile of an example on a first-run page, a field card with its title and second lines
     * beside the field: [TILE_H], or [TILE_PAD] over and under its lines, whichever is more.
     */
    fun tile(titleLines: Int, subLines: Int): Double =
        atLeast(TILE_H, 2 * TILE_PAD + block(titleLines, subLines))

    /**
     * A callout: [CALLOUT_H], or its title's line and its [subLines] small lines, whichever is
     * more.
     */
    fun callout(subLines: Int): Double =
        atLeast(CALLOUT_H, Callout.TITLE_LINE + TextStyle.SMALL.pitchPx * subLines)

    /** The height [lines] lines of [style] take, at its pitch, in whole px. */
    fun text(style: TextStyle, lines: Int): Double = ceil(style.pitchPx * lines)

    /** The height [lines] lines of body text take, at [TextStyle.BODY]'s pitch. */
    fun bodyText(lines: Int): Double = text(TextStyle.BODY, lines)

    /** The height [lines] lines of a numbered step take, at [STEP_LINE]. */
    fun stepText(lines: Int): Double = ceil(STEP_LINE * lines)

    private fun line(tag: Tag?): Double = if (tag?.at == TagAt.BELOW) TAG_LINE else 0.0

    private fun atLeast(min: Int, h: Double): Double = max(min.toDouble(), ceil(h))
}
