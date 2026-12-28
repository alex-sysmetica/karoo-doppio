package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.TextStyle
import kotlin.math.floor

/**
 * One answer to Light or dark app? (KE-176): a card across the page with Home by day, at night or
 * both in a [picture] at the left, then the [name] with the tick by it and the [line] under it.
 * [selected]: the answer in use, whose card is filled and has the ✓. [label]: the words over what
 * the card opens under its picture, a strip that is an element of its own; empty on a closed card.
 * Every text: already split. Its sizes are [NightGeometry]'s.
 */
data class NightCard(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val picture: PictureRef,
    val name: List<String>,
    val line: List<String>,
    val label: List<String>,
    val selected: Boolean,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * Where a [NightCard] has its parts, in px from the card's edges: the page measures with it and
 * the view draws by it.
 */
object NightGeometry {
    /** The picture: its size as drawn in the file, and its room to the card's edges. */
    const val PICTURE_W = 150.0
    const val PICTURE_H = 102.0
    const val PICTURE_IN = 8.0

    /** The left edge of the name and its line, half way down beside the picture. */
    const val TEXT_X = PICTURE_IN + PICTURE_W + 16

    /** The tick, half way down the name's first line, and its room to the card's right edge. */
    const val TICK = 26.0
    const val TICK_IN = 14.0

    /** The left edge of the label under the picture, and of the strip under that. */
    const val LABEL_X = 16.0
    const val STRIP_X = 10.0

    /** Lower than a strip on the page: it stands in a card. */
    const val STRIP_H = 64.0

    /** A line of the name ([TextStyle.TITLE]), and one of the other texts ([TextStyle.SUB]). */
    const val NAME_PITCH = 36.0
    const val LINE_PITCH = 30.0

    /** The height of a closed card. The label of an open one starts there. */
    const val CLOSED_H = PICTURE_H + 2 * PICTURE_IN

    private const val TICK_GAP = 8.0
    private const val STRIP_GAP = 4.0
    private const val STRIP_BOTTOM = 14.0

    /** The room of the name's line in a card [w] wide: up to the tick. */
    fun nameWidth(w: Double): Double = lineWidth(w) - TICK - TICK_GAP

    /** The room of the line under the name in a card [w] wide. */
    fun lineWidth(w: Double): Double = w - TEXT_X - TICK_IN

    /** The room of the label in a card [w] wide. */
    fun labelWidth(w: Double): Double = w - 2 * LABEL_X

    /** The top of the name: with its line it stands half way down beside the picture. */
    fun nameTop(name: Int, line: Int): Double =
        floor((CLOSED_H - NAME_PITCH * name - LINE_PITCH * line) / 2)

    /** Where the strip stands in an open card at [card], under a label of [label] lines. */
    fun strip(card: RectPx, label: Int): RectPx = RectPx(
        card.x + STRIP_X,
        card.y + stripTop(label),
        card.w - 2 * STRIP_X,
        STRIP_H,
    )

    /** The height of a card with a label of [label] lines; 0 lines: a closed one. */
    fun height(label: Int): Double =
        if (label == 0) CLOSED_H else stripTop(label) + STRIP_H + STRIP_BOTTOM

    private fun stripTop(label: Int): Double = CLOSED_H + LINE_PITCH * label + STRIP_GAP
}
