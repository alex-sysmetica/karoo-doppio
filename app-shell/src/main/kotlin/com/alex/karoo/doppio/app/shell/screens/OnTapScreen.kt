package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.BellVolume
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.core.model.known
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.TapIcons
import com.alex.karoo.doppio.app.shell.blocks.EXAMPLE_FIELD
import com.alex.karoo.doppio.app.shell.blocks.exampleBand
import com.alex.karoo.doppio.app.shell.blocks.exampleLabel
import com.alex.karoo.doppio.app.shell.blocks.greyStrip
import com.alex.karoo.doppio.app.shell.blocks.switchItem
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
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
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `onTap`, a Blend's On tap, opened by the On tap row of its page (KE-38): the five
 * choices of [TapIds.OFFERED], None first, the one stored with the tick. ● stores a choice and
 * goes back to the Blend, as a value picker does; only a new pick of Ring the bell stays: it turns
 * the field's bell on and brings its example and its settings ([bell], KE-167). The page lies on
 * grey, its cards as far apart as a value picker's (KE-146). Under them a greyed More actions
 * card, no stop, under the construction tape: more come later (POI and more). Two lines at the
 * bottom say what a tap on the field does and that it costs the field the Karoo's long-press
 * during a ride, which None keeps.
 *
 * A tap text this build does not know reads as None ([TapIds.OFFERED]), so one of the five is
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
            if (current == TapIds.RING_BELL) bell(this, ctx, slot)
            moreActions(this, ctx)
            // The More actions card leaves an option's gap after it too.
            y += HELP_GAP - OPTION_GAP
            help(this, ctx, "help", StringIds.ON_TAP_HELP, gapAfter = HOLD_GAP)
            help(this, ctx, "helpHold", StringIds.ON_TAP_LONG_PRESS)
            start = StopId(idOf(current))
        }.copy(onGrey = true)
    }

    /**
     * The field's bell, under the options while Ring the bell is the choice: the example field
     * ([example]), the switch Show the bell (`FieldConfig.tapIcon`), while it is on Bell colour
     * with its strip (`FieldConfig.tapIconColour`), and Bell volume ([volume]). ● stores each, the
     * page stays and the example follows.
     */
    private fun bell(col: Column<BuildCtx>, ctx: BuildCtx, slot: Slot) {
        example(col, ctx, slot)
        val config = ctx.ui.fields[slot.n - 1]
        val row = switchItem(
            ctx, "bellIcon", ctx.t[StringIds.TAP_BELL_ICON], ctx.t[StringIds.TAP_BELL_ICON_HELP],
            on = config.tapIcon,
        ) { c -> c.editor.field(slot) { it.copy(tapIcon = !it.tapIcon) } }
        rowList(col, listOf(row), gap = OPTION_GAP, toggleWords = false)
        if (config.tapIcon) colour(col, ctx, slot)
        volume(col, ctx, slot)
    }

    /** Bell colour: its name over its strip. */
    private fun colour(col: Column<BuildCtx>, ctx: BuildCtx, slot: Slot) {
        val config = ctx.ui.fields[slot.n - 1]
        val name = ctx.t[StringIds.TAP_BELL_COLOUR]
        label(col, ctx, "l-bellColour", name, LABEL_GAP)
        val colours = TapIconColour.entries
        greyStrip(
            col, ctx, "bellColour", name,
            words = colours.map { ctx.t[wordOf(it)] },
            current = colours.indexOf(config.tapIconColour),
            gapAfter = STRIP_GAP,
        ) { c, k -> c.editor.field(slot) { it.copy(tapIconColour = colours[k]) } }
    }

    /**
     * Bell volume (`FieldConfig.bellVolume`, KE-196): its name, a line that says what a step
     * changes, and a strip of the eight steps of [BellVolume]. It stands with the switch off too: the
     * bell rings without its icon. A pick makes no sound.
     */
    private fun volume(col: Column<BuildCtx>, ctx: BuildCtx, slot: Slot) {
        val name = ctx.t[StringIds.TAP_BELL_VOLUME]
        label(col, ctx, "l-bellVolume", name, HELP_LINE_GAP)
        help(col, ctx, "d-bellVolume", StringIds.TAP_BELL_VOLUME_HELP, gapAfter = LABEL_GAP)
        val steps = BellVolume.STEPS.toList()
        greyStrip(
            col, ctx, "bellVolume", name,
            words = steps.map { it.toString() },
            current = steps.indexOf(ctx.ui.fields[slot.n - 1].bellVolume),
            gapAfter = STRIP_GAP,
        ) { c, k -> c.editor.field(slot) { it.copy(bellVolume = steps[k]) } }
    }

    /** The name [text] of a setting over its strip, with [gapAfter] px under it. */
    private fun label(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        id: String,
        text: String,
        gapAfter: Int,
    ) {
        val lines = Lines.split(text, TextStyle.LABEL, Dims.COL_W.toDouble(), ctx.measure)
        col.add(
            Text(
                id = ElementId(id),
                rect = Column.rect(Heights.text(TextStyle.LABEL, lines.size)),
                style = TextStyle.LABEL,
                lines = lines,
            ),
            gapAfter,
        )
    }

    /**
     * The Blend's own field on its band, with the bell as it is set now. An empty Blend, or one
     * this build does not know, shows Style's example instead: an empty cup has no bell.
     */
    private fun example(col: Column<BuildCtx>, ctx: BuildCtx, slot: Slot) {
        val config = ctx.ui.fields[slot.n - 1]
        val own = !config.isEmpty && config.known(ctx.catalogue)
        val demo = DemoFieldsGen.of(EXAMPLE_FIELD)
        val shot = if (own) {
            Samples.ofSlot(ctx, slot)
        } else {
            Samples.demo(ctx, demo).copy(tapIcon = TapMark.of(config))
        }
        val main = if (own) config.main else demo.main
        val second = if (own) config.second else demo.second
        val spoken = exampleLabel(
            ctx, shot, main?.let(ctx.catalogue::byId), second?.let(ctx.catalogue::byId),
        )
        exampleBand(col, "ex", shot, spoken, BAND_GAP)
    }

    private fun wordOf(colour: TapIconColour): StringId = when (colour) {
        TapIconColour.TEXT -> StringIds.TAP_BELL_BLACK
        TapIconColour.GREY -> StringIds.TAP_BELL_GREY
        TapIconColour.COLOUR -> StringIds.TAP_BELL_THEME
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
        TapIds.RING_BELL -> StringIds.TAP_RING_BELL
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
        TapIds.RING_BELL -> TapIcons.RING_BELL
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
                    if (!selected) c.editor.field(slot) { it.picked(tap) }
                    when {
                        tap == TapIds.RING_BELL && !selected -> null
                        c.root -> Outcome(leave = true)
                        else -> Outcome(pop = 1)
                    }
                },
            ),
        )
    }

    /** With the choice [tap]. A new pick of Ring the bell turns the field's bell on. */
    private fun FieldConfig.picked(tap: TapId): FieldConfig =
        copy(tap = tap, tapIcon = tapIcon || tap == TapIds.RING_BELL)

    /** An option: 84 px at least, and as far from the next as a value picker's. */
    private const val OPTION_H = 84
    private const val OPTION_GAP = Dims.LIST_GAP

    /** The words' width: the card less its icon, the tick and their padding. */
    private const val TITLE_W = 328.0

    /** The example's band ends at the line over the switch, which is 2 px high, as a Blend's. */
    private const val BAND_GAP = 2

    /** A bell's setting: its name or its help line over its strip, and the strip over the next. */
    private const val LABEL_GAP = 6
    private const val HELP_LINE_GAP = 2
    private const val STRIP_GAP = 20

    /** Between More actions and the line under it. */
    private const val HELP_GAP = 16

    /**
     * Between the line on what a tap does and the one on the long-press it costs: a field with a
     * tap loses the Karoo's long-press; None keeps it.
     */
    private const val HOLD_GAP = 12
}
