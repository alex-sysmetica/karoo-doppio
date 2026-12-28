package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.TextStyle

/**
 * One choice with a picture, such as a voice on How should Doppio talk? (KE-189) or a rider on Who
 * rides on Home (KE-204): a card with its [picture], [pictureH] px high, at the top, its [name]
 * with the tick by it, and [examples] under them, if it has any: texts of the app in that voice.
 * [name] and each example: already split. [selected]: the choice in use, whose card is filled and
 * has the ✓. Its sizes are [PictureCardGeometry]'s.
 */
data class PictureCard(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val picture: PictureRef,
    val pictureH: Double,
    val name: List<String>,
    val examples: List<List<String>> = emptyList(),
    val selected: Boolean,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * Where a [PictureCard] has its parts, in px from the card's edges: the page measures with it and
 * the view draws by it.
 */
object PictureCardGeometry {
    /** The room round the picture, to the card's edges. */
    const val PICTURE_IN = 8.0

    /** The left edge of the texts. */
    const val TEXT_X = 14.0

    /** The name's lines: [TextStyle.CAPTION] on whole px, beside the tick. */
    const val NAME_PITCH = 26.0
    const val TICK = 26.0

    /** Between the name and the tick. */
    private const val TICK_GAP = 8.0

    /** Under the name, and between two examples. Their lines are closer than body text's. */
    const val EXAMPLES_GAP = 6.0
    const val EXAMPLE_GAP = 8.0
    const val EXAMPLE_PITCH = 29.0

    private const val BOTTOM = 14.0

    /** The room of an example's line in a card [w] wide. */
    fun exampleWidth(w: Double): Double = w - 2 * TEXT_X

    /** The room of the name's line in a card [w] wide: up to the tick. */
    fun nameWidth(w: Double): Double = w - TEXT_X - TICK_GAP - TICK - PICTURE_IN - TICK_IN

    /** The tick's right edge, from the picture's. */
    const val TICK_IN = 4.0

    /** The name's top, under a picture [pictureH] high. */
    fun nameTop(pictureH: Double): Double = PICTURE_IN + pictureH + 10

    /** The top of the first example of [card]. */
    fun examplesTop(card: PictureCard): Double =
        nameTop(card.pictureH) + NAME_PITCH * card.name.size + EXAMPLES_GAP

    /** The height [card] needs for all it holds. */
    fun height(card: PictureCard): Double = BOTTOM + if (card.examples.isEmpty()) {
        nameTop(card.pictureH) + NAME_PITCH * card.name.size
    } else {
        examplesTop(card) + EXAMPLE_PITCH * card.examples.sumOf { it.size } +
            EXAMPLE_GAP * (card.examples.size - 1)
    }
}
