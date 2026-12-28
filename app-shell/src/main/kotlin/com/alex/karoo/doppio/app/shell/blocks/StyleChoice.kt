package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.values.StyleReach
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.cardsReach
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.restyle
import com.alex.karoo.doppio.app.shell.restyled
import com.alex.karoo.doppio.app.shell.style
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.max

/**
 * One setting as option cards ([settingBlock]): the [choices] with their captions, [current]
 * picked. A card draws the demo rows `style_<key>-<k>` followed by each of [demos], with the
 * [patch] of its choice; ● writes its choice through [write]. Two choices make two columns,
 * more make three, unless [columns] says otherwise. [demoRow] names a choice's demo row when
 * the setting has none of its own, and [example] draws another field in place of the rows. On
 * the page of one field every option draws that field, as [write] would leave it: of a Trio the
 * first card [on] which the setting shows. [wide]: in the full-width cell.
 */
internal fun <T> styleChoice(
    col: Column<BuildCtx>,
    ctx: BuildCtx,
    key: String,
    name: StringId,
    help: StringId,
    choices: List<Pair<T, StringId>>,
    current: T,
    patch: (T) -> StylePatch,
    demos: List<String> = ONE,
    columns: Int = if (choices.size == 2) 2 else 3,
    demoRow: (Int) -> String = { k -> "style_$key-$k" },
    example: ((StylePatch) -> FieldShot)? = null,
    wide: Boolean = false,
    on: (StyleReach) -> Boolean = { it.second },
    write: (StyleSettings, T) -> StyleSettings,
) {
    val options = choices.mapIndexed { k, (value, caption) ->
        val one = ofField(ctx, on) { s -> write(s, value) } ?: example?.invoke(patch(value))
        val fields = one?.let(::listOf) ?: demos.map {
            Samples.demo(ctx, DemoFieldsGen.of(demoRow(k) + it), patch(value))
        }
        SettingOption(
            id = StopId("$key-$k"),
            fields = if (wide) fields.map { it.copy(cellKey = SpecialCell.KEY) } else fields,
            caption = ctx.t[caption],
            selected = value == current,
            pick = { c -> c.restyle { write(it, value) } },
        )
    }
    val look = when {
        wide -> OptionLook.WIDE
        options.first().fields.first().card != null -> OptionLook.CARD
        else -> OptionLook.PREVIEW
    }
    settingBlock(col, key, name, help, options, columns, look)
}

/** The field in the route as [change] would leave it; `null` on the page of all Blends. */
private fun ofField(
    ctx: BuildCtx,
    on: (StyleReach) -> Boolean,
    change: (StyleSettings) -> StyleSettings,
): FieldShot? {
    ctx.route.special?.let {
        val shot = Samples.ofSpecial(ctx, it, style = ctx.restyled(change))
        val cards = shot.content is FieldContent.Cards
        return if (cards) shot.copy(card = cardOf(ctx, it, on)) else shot
    }
    return ctx.route.slot?.let { Samples.ofSlot(ctx, it, ctx.restyled(change)) }
}

/** The first card of the Trio in [slot] a setting shows [on]. */
private fun cardOf(ctx: BuildCtx, slot: SpecialSlot, on: (StyleReach) -> Boolean): Int =
    max(0, ctx.cardsReach(slot).indexOfFirst(on))

/** A section's heading `h-<key>`: no stop, spoken as a heading. */
internal fun sectionHeading(col: Column<BuildCtx>, ctx: BuildCtx, key: String, text: StringId) {
    val words = ctx.t[text]
    col.add(
        Text(
            id = ElementId("h-$key"),
            rect = Column.rect(HEADING_H),
            style = TextStyle.H2,
            lines = Lines.split(words, TextStyle.H2, Dims.COL_W.toDouble(), ctx.measure),
            spoken = Speak.heading(words),
        ),
        AFTER_HEADING,
    )
}

/** The demo rows of a card: one field. */
private val ONE = listOf("")

/** A heading: 40 high, 14 px over its first setting. */
private const val HEADING_H = 40.0
private const val AFTER_HEADING = 14
