package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.OptionGroup
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * One setting of `style`: its name `l-<key>`, its help line `d-<key>` 2 px under it, and one
 * option card `<key>-<k>` per option in [columns] columns, each drawing the field with that option
 * and the rider's other settings.
 *
 * The cards are one stop as a whole, `<key>` on the box `box-<key>` round them, as a strip is
 * (rule 28): ▲ ▼ pass the setting in one step. ● goes inside, to the current card; ● on a card
 * picks it and comes back out, the current one too. A tap on a card picks it at once.
 *
 * The cards of a setting are as tall as its longest caption needs, and their fields fill the
 * card's width, at 70 % at most ([OptionLook]). Without a help line the cards follow the name. The
 * page lies on grey, so the cards stand as a list's do: [Dims.LIST_GAP] from the screen's sides and
 * apart.
 */
fun settingBlock(
    col: Column<BuildCtx>,
    key: String,
    name: StringId,
    help: StringId?,
    options: List<SettingOption>,
    columns: Int,
    look: OptionLook = OptionLook.PREVIEW,
) {
    require(options.isNotEmpty()) { "The setting $key has no option" }
    val ctx = col.ctx
    val title = ctx.t[name]
    val label = Lines.split(title, TextStyle.LABEL, Dims.COL_W.toDouble(), ctx.measure)
    col.add(
        Text(
            ElementId("l-$key"),
            Column.rect(Heights.text(TextStyle.LABEL, label.size)),
            style = TextStyle.LABEL,
            lines = label,
        ),
        if (help == null) BEFORE_CARDS else LABEL_GAP,
    )
    if (help != null) {
        val lines = Lines.split(ctx.t[help], TextStyle.SUB, Dims.COL_W.toDouble(), ctx.measure)
        col.add(
            Text(
                ElementId("d-$key"),
                Column.rect(ceil(SUB_PITCH * lines.size) + 1),
                style = TextStyle.SUB,
                lines = lines,
            ),
            BEFORE_CARDS,
        )
    }
    val w = (Dims.LIST_W - GAP * (columns - 1)).toDouble() / columns
    val fields = options.first().fields.size
    val scale = min(look.maxScale, (w - INSET - (fields - 1) * FIELD_GAP) / fields / look.w)
    val captions = options.map {
        Lines.split(it.caption, TextStyle.CAPTION, w - CAPTION_OFF, ctx.measure)
    }
    val captionLines = captions.maxOf { it.size }
    val h = roundHalfUp(
        CARD_TOP + look.h * scale + CARD_GAP + CAPTION_PITCH * captionLines + CARD_BOTTOM,
    )
    val top = col.y
    val rows = (options.size + columns - 1) / columns
    val whole = StopId(key)
    val box = ElementId("box-$key")
    val current = options[max(0, options.indexOfFirst { it.selected })]
    col.put(OptionGroup(box, Column.listRect(rows * (h + GAP) - GAP).copy(y = top)))
    col.stop(
        Stop(
            id = whole,
            element = box,
            pill = PillWord.CHANGE,
            spoken = Speak.button(ctx.texts.joinPeriod(title, current.caption)),
            press = { Outcome(focus = current.id) },
        ),
    )
    options.forEachIndexed { k, option ->
        val id = ElementId(option.id.id)
        col.put(
            FieldOptionCard(
                id = id,
                rect = RectPx(
                    Dims.LIST_GAP + k % columns * (w + GAP),
                    top + k / columns * (h + GAP),
                    w,
                    h,
                ),
                fields = option.fields,
                caption = captions[k],
                tickAt = TickAt.BY_NAME,
                selected = option.selected,
                scale = scale,
                onGrey = true,
                fieldW = look.w,
                fieldH = look.h,
            ),
        )
        col.stop(
            Stop(
                id = option.id,
                element = id,
                within = whole,
                pill = PillWord.SELECT,
                spoken = Speak.option(
                    ctx,
                    option.caption,
                    option.selected,
                    ctx.texts.positionOptionIn(k + 1, options.size, title),
                ),
                press = { c ->
                    option.pick(c)
                    null
                },
            ),
        )
    }
    col.y = top + rows * (h + GAP) - GAP + AFTER
}

/**
 * One option of a [settingBlock]: its stop [id], the field or fields its card draws, its
 * [caption] as drawn, whether it is the current one, and the edit that picks it.
 */
data class SettingOption(
    val id: StopId,
    val fields: List<FieldShot>,
    val caption: String,
    val selected: Boolean,
    val pick: (BuildCtx) -> Unit,
)

/** The fields on a setting's cards: laid out at [w] × [h], and shown at [maxScale] at most. */
class OptionLook(val w: Int, val h: Int, val maxScale: Double) {
    companion object {
        /** A field in the cell of every preview, at 70 % at most. */
        val PREVIEW = OptionLook(PreviewCell.W, PreviewCell.H, 0.7)

        /** One card of a Trio, 140 px wide. */
        val CARD = OptionLook(SpecialCell.CARD_W, SpecialCell.H, 140.0 / SpecialCell.CARD_W)

        /** A field in the full-width cell of a specialty field, for what needs its room. */
        val WIDE = OptionLook(SpecialCell.W, SpecialCell.H, 0.7)
    }
}

/** As the design rounds a card's height: half up. */
private fun roundHalfUp(x: Double): Double = floor(x + 0.5)

/** The name: as high as its lines, 2 px over its help line. */
private const val LABEL_GAP = 2

/** The help line's pitch: a Home row's sub line. */
private val SUB_PITCH = TextStyle.SUB.sizePx * TextStyle.SUB.pitch

/** Between the help line and the cards, between two cards both ways, and after the block. */
private const val BEFORE_CARDS = 10
private const val GAP = Dims.LIST_GAP
private const val AFTER = 28

/** A card: its border and inset, 24 px in all; 6 px between two fields. */
private const val INSET = 24
private const val FIELD_GAP = 6

/** A card's height: 10 above the fields, 6 under them, the caption lines, 12 under them. */
private const val CARD_TOP = 10.0
private const val CARD_GAP = 6.0
private val CAPTION_PITCH = TextStyle.CAPTION.pitchPx
private const val CARD_BOTTOM = 12.0

/**
 * The caption's room: the card less its left edge (border and inset, 14 px) and the tick by the
 * name (36 px from the right), with 4 px between the caption and the tick.
 */
private const val CAPTION_OFF = 54.0
