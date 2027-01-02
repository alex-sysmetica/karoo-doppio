package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.field.BarShot
import com.alex.karoo.doppio.app.core.field.ChipShot
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.Shot
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.values.RideStep
import com.alex.karoo.doppio.app.core.values.ZoneRides
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.Tag
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.kit.Dims
import kotlin.math.ceil

// The app's own elements. They keep the kit's element form: a data class that starts
// (id, rect, fixed = false), ends with spoken: Spoken? = null, and implements at(rect) as
// copy(rect = rect). Each has a view in app.ui.elements, registered by FieldViews.

/**
 * One real field, or the empty cup. [scale]: the field is laid out at the preview cell's size and
 * scaled as a whole. [rotationDeg]: the turn of the drawing about the rect's centre. [shadow]: the
 * soft shadow of a card on the drafting paper, round the card, scaled and turned with it. Also
 * the inner element of a `Panel`, which draws that shadow itself: there it stays `false`. [loop]:
 * what it shows in turn in place of [shot].
 */
data class Field(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val shot: FieldShot,
    val scale: Double,
    val rotationDeg: Double,
    val shadow: Boolean = false,
    val loop: FieldLoop? = null,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * One real field, or the empty cup, in the middle of [rect], which a tap steps through the sizes a
 * field can have ([FieldSizes]): the inner element of the Blend page's panel, as large as the
 * panel. The field is laid out at its own cell's size and scaled as a whole by [scale], with the
 * soft shadow of a card. Another size takes the last one's place as a whole too, with a short fade
 * when [animated]: nothing inside the field moves with it. [next]: the size after it, planned
 * ahead. [loop]: as in [Field], at the size of [shot]. A finger can carry a card of a row to
 * another place in it (KE-242).
 */
data class FieldStage(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val shot: FieldShot,
    val next: FieldShot?,
    val scale: Double,
    val animated: Boolean,
    val loop: FieldLoop? = null,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * The field [still] as it changes on a ride (KE-206): at each of [steps] in turn, for [frameMs],
 * and from the first again. The steps are so small that its bar flows ([ZoneRides]). A frame is
 * made when it is asked for: a page keeps none.
 */
data class FieldLoop(
    val still: FieldShot,
    override val steps: List<RideStep>,
    override val frameMs: Int,
) : RideLoop<FieldShot> {
    init {
        require(steps.isNotEmpty() && frameMs > 0) { "FieldLoop: nothing to show" }
        require(still.content is FieldContent.Values) { "FieldLoop: a field of one value" }
    }

    override fun frame(i: Int): FieldShot =
        still.copy(content = ZoneRides.at(still.content as FieldContent.Values, steps[i]))

    /** The same ride in the cell [key]. */
    fun at(key: String): FieldLoop = copy(still = still.copy(cellKey = key))
}

/** The zone bar [still] alone on the same ride: the example of the page about the bar (KE-214). */
data class BarLoop(
    val still: BarShot,
    override val steps: List<RideStep>,
    override val frameMs: Int,
) : RideLoop<BarShot> {
    override fun frame(i: Int): BarShot = ZoneRides.at(still, steps[i])
}

/** What changes as on a ride: at each of [steps] in turn, for [frameMs], and round again. */
interface RideLoop<out S : Shot> {
    val steps: List<RideStep>
    val frameMs: Int

    /** The picture at step [i]. */
    fun frame(i: Int): S
}

/**
 * Two fields side by side in one element, with one spoken text. [pad]: the space at each side.
 */
data class FieldPair(
    override val id: ElementId,
    override val rect: RectPx,
    override val fixed: Boolean = false,
    val a: FieldShot,
    val b: FieldShot,
    val scale: Double,
    val pad: Int,
    override val spoken: Spoken? = null,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)
}

/**
 * A card that shows one or two fields and a caption: a preset card, or an option card of a
 * setting. [caption]: already split. [scale]: the scale of its fields, computed by the block that
 * builds the card. [fieldsTop]: over the fields of a card with its tick by the name. [onGrey]: a
 * card of a page on grey (`ScreenFrame.onGrey`), with the corner of the Karoo's own lists.
 * [fieldW], [fieldH]: the size a field is laid out at.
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
    val fieldsTop: Double = FIELDS_TOP,
    val onGrey: Boolean = false,
    val fieldW: Int = PreviewCell.W,
    val fieldH: Int = PreviewCell.H,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)

    companion object {
        /**
         * A corner card's caption ([TickAt.CORNER], the labs' since KE-105): its top, under the
         * field, from the card's.
         */
        const val CORNER_CAPTION_TOP = 106.0

        /** Over a card's fields, from the card's top: its border and 10 px. */
        const val FIELDS_TOP = 12.0

        /**
         * A card with its tick by the name ([TickAt.BY_NAME]) and its fields at [scale]: [top]
         * over the fields, then 6 px and the [captionLines], then 10 px to the bottom, where the
         * tick ends too.
         */
        fun byNameHeight(scale: Double, captionLines: Int, top: Double = FIELDS_TOP): Double {
            val caption =
                if (captionLines > 0) 6 + TextStyle.CAPTION.pitchPx * captionLines else 0.0
            return ceil(top + PreviewCell.H * scale + caption + 10)
        }
    }
}

/**
 * A card with a field preview at the left and two texts. [title] and [sub]: already split.
 * [previewW]: the width of the preview; the field is scaled by `previewW ÷ PreviewCell.W`.
 * [tags]: under the texts, one below the other (`TagAt.BELOW`), their one place on a card.
 * [accent]: the part of each line of [sub] in the colour the page wears; empty: no line has one.
 *
 * [choice]: the card is one of a few ways a Trio can be (KE-242). The title stands beside its
 * picture, a tick at the end of that line, and [sub] under them from the picture's left edge over
 * the whole card, so that it has one line as a rule.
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
    val tags: List<Tag> = emptyList(),
    val accent: List<IntRange> = emptyList(),
    val choice: Boolean = false,
) : Element {
    override fun at(rect: RectPx): Element = copy(rect = rect)

    companion object {
        /**
         * A card of a list, on Fields and House blends (KE-146), in its `Column.listRect`. The
         * preview starts [Dims.LIST_PAD] from the card's left edge and the chevron ends as far
         * from its right edge, as far as the letters are from its top and its bottom
         * (`Heights.card`). At [LIST_PREVIEW_W] the preview is 92 high.
         */
        const val LIST_PREVIEW_W = 174

        /**
         * Where a list card's title and second lines break, 214: its width less [Dims.LIST_PAD] at
         * each side, the preview and the 16 px after it, and the chevron's 12 px and the 8 px
         * before it, the least between a line and the chevron.
         */
        const val LIST_TEXT_W =
            Dims.LIST_W - 2.0 * Dims.LIST_PAD - LIST_PREVIEW_W - 16 - 8 - 12

        /**
         * A [choice] of a list: its title breaks at [CHOICE_TITLE_W], 8 px before the tick, which
         * is 30 wide, and its second line at [CHOICE_SUB_W]. Its picture, a Trio in small, starts
         * at [Dims.LIST_PAD] from the top too, [CHOICE_PICTURE_H] high, and the second line
         * [CHOICE_SUB_TOP] from there.
         */
        const val CHOICE_TITLE_W =
            Dims.LIST_W - 2.0 * Dims.LIST_PAD - LIST_PREVIEW_W - 16 - 8 - 30
        const val CHOICE_SUB_W = Dims.LIST_W - 2.0 * Dims.LIST_PAD
        const val CHOICE_PICTURE_H = 54
        const val CHOICE_SUB_TOP = Dims.LIST_PAD + CHOICE_PICTURE_H + 8

        /** The height of a [choice] with [subLines] second lines: 120 with one. */
        fun choiceHeight(subLines: Int): Double =
            CHOICE_SUB_TOP + TextStyle.SUB.pitchPx * subLines + 12
    }
}

/**
 * The zone examples: one element for all rows. [sizePx]: the size the chips are drawn at. Each
 * row starts with its label, in [LABEL_STYLE] on a line of [LABEL_LINE]; its chips start
 * [CHIPS_DOWN] under the row's top, and its bars [BAR_DOWN].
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

        /** A row's bars (KE-206): 8 px under its label, as high as here and [BAR_STEP] apart. */
        val BAR_DOWN: Double = LABEL_LINE + 8
        const val BAR_H = 32
        const val BAR_STEP = BAR_H + 8
    }
}

/**
 * One row of zone examples: its label, the zone kind and the number of zones, then the chips 1 to
 * [of], [perLine] to a line, or while a field shows its zone as a bar [bars] under each
 * other, each with the rider in another zone (KE-206). [loop]: the first bar on a ride.
 */
data class ZoneRowSpec(
    val label: String,
    val kind: ZoneKind,
    val of: Int,
    val perLine: Int,
    val chips: List<ChipShot>,
    val bars: List<BarShot> = emptyList(),
    val loop: BarLoop? = null,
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
