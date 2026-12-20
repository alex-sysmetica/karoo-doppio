package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.TapIcons
import com.alex.karoo.doppio.app.shell.ref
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
 * The screen `onTap`, a Blend's On tap, opened by the On tap row of its page (KE-38): the four
 * choices of [TapIds.OFFERED], None first, the one stored with the tick. ● stores a choice and
 * goes back to the Blend, as a value picker does. The page lies on grey, its cards as far apart
 * as a value picker's (KE-146). Under them a greyed More actions card, no stop, under the
 * construction tape: more come later (POI and more). Two lines at the bottom say what a tap on
 * the field does and that it costs the field the Karoo's long-press during a ride, which None
 * keeps.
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
            moreActions(this, ctx)
            // The More actions card leaves an option's gap after it too.
            y += HELP_GAP - OPTION_GAP
            help(this, ctx, "help", StringIds.ON_TAP_HELP, gapAfter = HOLD_GAP)
            help(this, ctx, "helpHold", StringIds.ON_TAP_LONG_PRESS)
            start = StopId(idOf(current))
        }.copy(onGrey = true)
    }

    /**
     * More actions: a grey note, no stop and no tick, with the update icon and "Coming in a later
     * update" as its second line.
     */
    private fun moreActions(col: Column<BuildCtx>, ctx: BuildCtx) {
        val name = ctx.t[StringIds.MORE_ACTIONS]
        val later = ctx.t[StringIds.COMING_IN_A_LATER_UPDATE]
        val lines = Lines.split(name, TextStyle.TITLE, TITLE_W, ctx.measure)
        val sub = Lines.split(later, TextStyle.SUB, TITLE_W, ctx.measure)
        col.add(
            Option(
                id = ElementId("more"),
                rect = Column.listRect(Heights.option(lines.size, sub.size, OPTION_H)),
                variant = OptionVariant.NOTE,
                title = lines,
                sub = sub,
                lead = null,
                flag = null,
                sample = emptyList(),
                selected = false,
                enabled = true,
                spoken = Speak.text(ctx.texts.joinPeriod(name, later)),
                icon = TapIcons.MORE.ref(),
                onGrey = true,
            ),
            OPTION_GAP,
        )
    }

    /** A line of help in [TextStyle.BODY], with [gapAfter] px under it. */
    private fun help(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        id: String,
        text: StringId,
        gapAfter: Int = 0,
    ) {
        val lines = Lines.split(ctx.t[text], TextStyle.BODY, Dims.COL_W.toDouble(), ctx.measure)
        col.add(
            Text(
                id = ElementId(id),
                rect = Column.rect(Heights.text(TextStyle.BODY, lines.size)),
                style = TextStyle.BODY,
                lines = lines,
            ),
            gapAfter,
        )
    }

    /** The word of [tap] on the picker and on the Blend's On tap row. Unknown: None. */
    fun nameOf(tap: TapId): StringId = when (tap) {
        TapIds.OPEN_BLEND -> StringIds.TAP_OPEN_BLEND
        TapIds.OPEN_FIELDS -> StringIds.TAP_OPEN_FIELDS
        TapIds.OPEN_STYLE -> StringIds.TAP_OPEN_STYLE
        else -> StringIds.TAP_NONE
    }

    /**
     * The icon of [tap]'s option: Open all fields and Open style settings have the icons of the
     * pages they open, Fields and Style.
     */
    internal fun iconOf(tap: TapId): IconSlot = when (tap) {
        TapIds.OPEN_BLEND -> TapIcons.OPEN_FIELD
        TapIds.OPEN_FIELDS -> RowSlots.FIELDS
        TapIds.OPEN_STYLE -> RowSlots.STYLE
        else -> TapIcons.NONE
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
                rect = Column.listRect(Heights.option(lines.size, 0, OPTION_H)),
                variant = OptionVariant.VALUE,
                title = lines,
                sub = emptyList(),
                lead = null,
                flag = null,
                sample = emptyList(),
                selected = selected,
                enabled = true,
                icon = iconOf(tap).ref(),
                onGrey = true,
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

    /** An option: 84 px at least, and as far from the next as a value picker's. */
    private const val OPTION_H = 84
    private const val OPTION_GAP = Dims.LIST_GAP

    /** The words' width: the card less its icon, the tick and their padding. */
    private const val TITLE_W = 328.0

    /** Between More actions and the line under it. */
    private const val HELP_GAP = 16

    /**
     * Between the line on what a tap does and the one on the long-press it costs: a field with a
     * tap loses the Karoo's long-press; None keeps it.
     */
    private const val HOLD_GAP = 12
}
