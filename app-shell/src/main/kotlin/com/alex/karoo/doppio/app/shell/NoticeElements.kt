package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken

/**
 * Doppio's Control Center cards as the Karoo draws them, for the Card colour page (owner,
 * 2026-12-10, KE-113): the Karoo's dark panel with [cards] in [colour], each with its icon, its
 * header lines and its action word. The sizes are measured on the Karoo 3 ([NoticeGeometry]).
 * [selected]: the rider's colour, which the view marks with a tick at the panel's top right.
 */
data class NoticePreview(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val colour: CardColour,
    val cards: List<NoticeLines>,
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
 * panel's edge, 16 px apart. The Karoo's panel is 380 px wide; Doppio's page draws it 12 px from
 * the screen's edges, 456 px, so the cards are 422 (owner, 2026-12-10: less room at the sides).
 * A header is 22 px plus 32 px a line, two lines at most; an open card's body is the same. The texts are 23 px Medium: the header's from 57 px into the
 * card to the action word, 8 px before it; the action word ends 17 px before the card's right
 * edge; the body's 23 px from each side.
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

    /** A band of [lines] lines: the header, or an open card's body. */
    fun band(lines: Int): Double = HEADER_PAD + LINE * lines

    /** A card's height. */
    fun height(card: NoticeLines): Double =
        band(card.header.size) + if (card.body.isEmpty()) 0.0 else band(card.body.size)

    /** The panel's height with [cards]. */
    fun height(cards: List<NoticeLines>): Double =
        2 * INSET + cards.sumOf(::height) + GAP * (cards.size - 1).coerceAtLeast(0)
}
