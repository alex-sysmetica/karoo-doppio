package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.optionList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `onTap`, a Blend's On tap, opened by the On tap row of its page (owner, 2026-12-10,
 * KE-38): the four choices of [TapIds.OFFERED], None first, the one stored with the tick. ●
 * stores a choice and goes back to the Blend, as a value picker does. A line under them says
 * what a tap on the field does.
 *
 * A tap text this build does not know reads as None ([TapIds.OFFERED]), so one of the four is
 * always ticked.
 */
object OnTapScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val slot = requireNotNull(ctx.route.slot) { "The screen onTap needs a slot" }
        val stored = ctx.ui.fields[slot.n - 1].tap
        val current = stored.takeIf { it in TapIds.OFFERED } ?: TapIds.NONE
        val title = ctx.t[StringIds.ON_TAP]
        return menuPage(ctx, ctx.texts.upper(title), top = Dims.TEXT_TOP, exit = ctx.root) {
            val items = TapIds.OFFERED.mapIndexed { k, tap ->
                item(ctx, slot, tap, tap == current, k, title)
            }
            optionList(this, items, gap = OPTION_GAP)
            // The list leaves its gap after the last option too.
            y += HELP_GAP - OPTION_GAP
            val help = ctx.t[StringIds.ON_TAP_HELP]
            val lines = Lines.split(help, TextStyle.BODY, Dims.COL_W.toDouble(), ctx.measure)
            add(
                Text(
                    id = ElementId("help"),
                    rect = Column.rect(Heights.text(TextStyle.BODY, lines.size)),
                    style = TextStyle.BODY,
                    lines = lines,
                ),
            )
            start = StopId(idOf(current))
        }
    }

    /** The word of [tap] on the picker and on the Blend's On tap row. Unknown: None. */
    fun nameOf(tap: TapId): StringId = when (tap) {
        TapIds.OPEN_BLEND -> StringIds.TAP_OPEN_BLEND
        TapIds.OPEN_FIELDS -> StringIds.TAP_OPEN_FIELDS
        TapIds.OPEN_STYLE -> StringIds.TAP_OPEN_STYLE
        else -> StringIds.TAP_NONE
    }

    /** The element and stop id of [tap]'s option: `tap-<id>`. */
    internal fun idOf(tap: TapId): String = "tap-${tap.value}"

    private fun item(
        ctx: BuildCtx,
        slot: Slot,
        tap: TapId,
        selected: Boolean,
        k: Int,
        title: String,
    ): PickerItem<BuildCtx> {
        val name = ctx.t[nameOf(tap)]
        val lines = Lines.split(name, TextStyle.TITLE, TITLE_W, ctx.measure)
        val id = idOf(tap)
        return PickerItem(
            Option(
                id = ElementId(id),
                rect = Column.rect(Heights.option(lines.size, 0, OPTION_H)),
                variant = OptionVariant.VALUE,
                title = lines,
                sub = emptyList(),
                lead = null,
                flag = null,
                sample = emptyList(),
                selected = selected,
                enabled = true,
            ),
            Stop(
                id = StopId(id),
                element = ElementId(id),
                pill = PillWord.SELECT,
                spoken = Speak.option(
                    ctx,
                    name,
                    selected,
                    ctx.texts.positionOptionIn(k + 1, TapIds.OFFERED.size, title),
                ),
                press = { c ->
                    if (!selected) c.editor.field(slot) { it.copy(tap = tap) }
                    if (c.root) Outcome(leave = true) else Outcome(pop = 1)
                },
            ),
        )
    }

    /** An option as a value picker's: 84 px at least, 8 px apart, its name split at 356 px. */
    private const val OPTION_H = 84
    private const val OPTION_GAP = 8
    private const val TITLE_W = 356.0

    /** Between the last option and the line under them. */
    private const val HELP_GAP = 16
}
