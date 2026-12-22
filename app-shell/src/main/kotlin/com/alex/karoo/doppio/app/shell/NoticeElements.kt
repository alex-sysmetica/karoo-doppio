package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Dims
import kotlin.math.ceil

/**
 * One choice of the Card colour page (KE-113): a card of a list on grey with Doppio's Control
 * Center cards in it as the Karoo draws them, and the [caption] and the tick under them, as an
 * option card of Style. The example is the Karoo's dark panel with [cards] in [colour], each with
 * its icon, its header lines and its action word, in the sizes measured on the Karoo 3
 * ([NoticeGeometry]) at [NoticeGeometry.SCALE]. [caption]: already split. [selected]: the rider's
 * colour, whose card is filled and has the ✓.
 */
data class NoticePreview(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val colour: CardColour,
    val cards: List<NoticeLines>,
    val caption: List<String>,
    val selected: Boolean = false,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * One card: its header lines and its action word as drawn, in capitals, and the lines under the
 * header while it is open ([body] empty: closed).
 */
data class NoticeLines(val header: List<String>, val action: String, val body: List<String>)

/**
 * The Karoo's card list, measured on the Karoo 3 at 1:1 px: its cards 17 px in from the dark
 * panel's edge, 16 px apart. The Karoo's panel is 380 px wide; Doppio's page lays it out at
 * 456 px, so the cards are 422, and draws it at [SCALE] inside a choice's card. A header is
 * 22 px plus 32 px a line, two lines at most; an open card's body is the same. The texts are
 * 23 px Medium: the header's from 57 px into the card to the action word, 8 px before it; the
 * action word ends 17 px before the card's right edge; the body's 23 px from each side.
 */
object NoticeGeometry {
    const val PANEL_W = 456.0
    const val INSET = 17.0
    const val GAP = 16.0
    const val HEADER_PAD = 22.0
    const val LINE = 32.0
    const val CARD_W = PANEL_W - 2 * INSET
    const val TEXT_X = 57.0
    const val ACTION_END = 17.0
    const val ACTION_GAP = 8.0
    const val BODY_X = 23.0
    const val MAX_HEADER_LINES = 2

    /** A choice's card: its border and 10 px round the panel at the top and the sides. */
    const val OPTION_IN = 12.0

    /** The panel's scale in a choice's card, which it fills between its sides. */
    const val SCALE = (Dims.LIST_W - 2 * OPTION_IN) / PANEL_W

    /** Between the panel and the caption, and under the caption, where the tick ends too. */
    const val CAPTION_GAP = 6.0
    private const val OPTION_BOTTOM = 10.0

    /** A band of [lines] lines: the header, or an open card's body. */
    fun band(lines: Int): Double = HEADER_PAD + LINE * lines

    /** A card's height. */
    fun height(card: NoticeLines): Double =
        band(card.header.size) + if (card.body.isEmpty()) 0.0 else band(card.body.size)

    /** The panel's height with [cards]. */
    fun height(cards: List<NoticeLines>): Double =
        2 * INSET + cards.sumOf(::height) + GAP * (cards.size - 1).coerceAtLeast(0)

    /** The height of a choice's card with [cards] and [captionLines] under them. */
    fun optionHeight(cards: List<NoticeLines>, captionLines: Int): Double = ceil(
        OPTION_IN + height(cards) * SCALE + CAPTION_GAP +
            TextStyle.CAPTION.pitchPx * captionLines + OPTION_BOTTOM,
    )
}
