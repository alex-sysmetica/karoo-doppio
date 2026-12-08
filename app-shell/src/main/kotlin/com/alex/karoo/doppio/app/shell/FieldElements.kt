package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.field.ChipShot
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TickAt
import kotlin.math.ceil
import kotlin.math.max

// The app's own elements. They keep the kit's element form: a data class that starts
// (id, rect, fixed = false), ends with spoken: Spoken? = null, and implements at(rect) as
// copy(rect = rect). Each has a view in app.ui.elements, registered by FieldViews.

/**
 * One real field, or the empty cup. [scale]: the field is laid out at the preview cell's size and
 * scaled as a whole. [rotationDeg]: the turn of the drawing about the rect's centre. [shadow]: the
 * soft shadow of a card on the drafting paper, round the card, scaled and turned with it. Also
 * the inner element of a `Panel`, which draws that shadow itself: there it stays `false`.
 */
data class Field(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val shot: FieldShot,
    val scale: Double,
    val rotationDeg: Double,
    val shadow: Boolean = false,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * Two fields side by side in one element, with one spoken text. [pad]: the space at each side.
 * [loop]: the looping zone examples, or `null` for the still frame [a] and [b].
 */
data class FieldPair(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val a: FieldShot,
    val b: FieldShot,
    val scale: Double,
    val pad: Int,
    val loop: ZoneLoop? = null,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * The frames of a [FieldPair]'s zone loop: one per zone, from zone 1 to the top zone of each
 * field. Both fields step together through one cycle of [cycleMs].
 */
data class ZoneLoop(val a: List<FieldShot>, val b: List<FieldShot>, val cycleMs: Int)

/**
 * A card that shows one or two fields and a caption: a preset card, or an option card of a
 * setting. [caption]: already split. [scale]: the scale of its fields, computed by the block that
 * builds the card.
 */
data class FieldOptionCard(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val fields: List<FieldShot>,
    val caption: List<String>,
    val tickAt: TickAt,
    val selected: Boolean,
    val scale: Double,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)

    companion object {
        /** A preset card's caption ([TickAt.CORNER]): its top, under the field, from the card's. */
        const val CORNER_CAPTION_TOP = 106.0

        /**
         * Under a preset card's last caption line, the border included: 2 px less than the
         * design's, so Style's Presets fits one screen with captions of two lines.
         */
        const val CORNER_CAPTION_PAD = 8.0

        /**
         * A preset card's height: [min], or as high as its [captionLines] need, whichever is more.
         * 150 for one line, 165 for two.
         */
        fun cornerHeight(captionLines: Int, min: Double): Double {
            val caption = TextStyle.CAPTION.pitchPx * captionLines
            return max(min, ceil(CORNER_CAPTION_TOP + caption + CORNER_CAPTION_PAD))
        }
    }
}

/**
 * A card with a field preview at the left and two texts. [title] and [sub]: already split.
 * [previewW]: the width of the preview; the field is scaled by `previewW ÷ PreviewCell.W`.
 */
data class FieldCard(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val field: FieldShot,
    val title: List<String>,
    val sub: List<String>,
    val chevron: Boolean,
    val previewW: Int,
    val selected: Boolean,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * The zone examples: one element for all rows. [sizePx]: the size the chips are drawn at. Each
 * row starts with its label, in [LABEL_STYLE] on a line of [LABEL_LINE]; its chips start
 * [CHIPS_DOWN] under the row's top.
 */
data class ZoneRows(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val rows: List<ZoneRowSpec>,
    val sizePx: Int,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)

    companion object {
        /** A row's label: a small grey line, as the Karoo's page intro, 12 sp. */
        val LABEL_STYLE = TextStyle.SMALL

        /**
         * The pitch of a label's line, as for the other one-line texts ([TextStyle.LABEL],
         * [TextStyle.CAPTION]): Plex's ascenders and descenders, about 0.95 em, fit in 1.2 em.
         * [LABEL_STYLE]'s own pitch, 1.38, is the step between the lines of a paragraph, and a
         * label has only one line.
         */
        const val LABEL_PITCH = 1.2

        /** The label's line: [LABEL_PITCH] times its size, in whole px. */
        val LABEL_LINE: Double = ceil(LABEL_STYLE.sizePx * LABEL_PITCH)

        /** Where a row's chips start: the label's line and 6 px under it. */
        val CHIPS_DOWN: Double = LABEL_LINE + 6
    }
}

/**
 * One row of zone examples: its label, the zone kind, the number of zones, the chips per line,
 * and the chips 1 to [of].
 */
data class ZoneRowSpec(
    val label: String,
    val kind: ZoneKind,
    val of: Int,
    val perLine: Int,
    val chips: List<ChipShot>,
)

/**
 * The value icons in front of a value option: only ever an `Option.lead`, never in a frame's
 * elements, never a stop. [palette]: the palette the previews use.
 */
data class IconLeads(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val icons: List<IconLead>,
    val palette: PaletteSpec,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/** One value icon in front of an option, with its colour role. */
data class IconLead(val id: IconId, val role: ColourRole)

/**
 * Bare value icons with their short names, five in a row on two rows: only ever a `Panel.inner`,
 * never in a frame's elements, never a stop. [captions]: one finished short name per icon, drawn
 * under it. [boxPx]: the size of each icon's box. [palette]: the palette the icons take their
 * colour from.
 */
data class IconGrid(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val icons: List<IconLead>,
    val captions: List<String>,
    val palette: PaletteSpec,
    val boxPx: Int,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}
