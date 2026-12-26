package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.TextStyle
import kotlin.math.max

/**
 * One voice on the page How should Doppio talk? (KE-189): a card with who talks in a [picture] at
 * the top, the [name] of the voice with the tick by it, and [examples], texts of the app in that
 * voice. [name] and each example: already split. [selected]: the voice the app talks in, whose
 * card is filled and has the ✓. Its sizes are [VoiceGeometry]'s.
 */
data class VoiceCard(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val picture: PictureRef,
    val name: List<String>,
    val examples: List<List<String>>,
    val selected: Boolean,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * Where a [VoiceCard] has its parts, in px from the card's edges: the page measures with it and
 * the view draws by it.
 */
object VoiceGeometry {
    /** The picture: its size as drawn in the file, and its room to the card's edges. */
    const val PICTURE_W = 208.0
    const val PICTURE_H = 228.0
    const val PICTURE_IN = 8.0

    /** The left edge of the texts. */
    const val TEXT_X = 14.0

    /** The name's top, and its lines: [TextStyle.CAPTION] on whole px, beside the tick. */
    const val NAME_TOP = PICTURE_IN + PICTURE_H + 10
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

    /** The top of the first example under a name of [nameLines]. */
    fun examplesTop(nameLines: Int): Double = NAME_TOP + NAME_PITCH * nameLines + EXAMPLES_GAP

    /** The height a card needs for its [name] and its [examples]. */
    fun height(name: List<String>, examples: List<List<String>>): Double =
        examplesTop(name.size) + EXAMPLE_PITCH * examples.sumOf { it.size } +
            EXAMPLE_GAP * max(0, examples.size - 1) + BOTTOM
}
