package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.BellVolume
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Cup
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.TapIcons
import com.alex.karoo.doppio.app.shell.blocks.EXAMPLE_FIELD
import com.alex.karoo.doppio.app.shell.blocks.SETTING_HELP_GAP
import com.alex.karoo.doppio.app.shell.blocks.SETTING_LABEL_GAP
import com.alex.karoo.doppio.app.shell.blocks.exampleBand
import com.alex.karoo.doppio.app.shell.blocks.exampleLabel
import com.alex.karoo.doppio.app.shell.blocks.greyStrip
import com.alex.karoo.doppio.app.shell.blocks.settingHelp
import com.alex.karoo.doppio.app.shell.blocks.settingLabel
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
 * The screen `onTap`, a field's On tap, opened by the On tap row of its page (KE-38): the five
 * choices of [TapIds.OFFERED], None first, the one stored with the tick. ● stores a choice and
 * goes back to the Blend, as a value picker does; only a new pick of Ring the bell stays: it turns
 * the field's bell on and brings its example and its settings ([bell], KE-167). The page lies on
 * grey, its cards as far apart as a value picker's (KE-146). Under them a greyed More actions
 * card, no stop, under the construction tape: more come later (POI and more). Two lines at the
 * bottom say what a tap on the field does and that it costs the field the Karoo's long-press
 * during a ride, which None keeps.
 *
 * A specialty field has the page too (KE-201): its first card keeps the choice. Heart rate and
 * Power have all of the bell's settings, as a Blend (KE-206). No card of a Trio has room for a bell
 * icon, so a Trio has Bell volume alone ([Cup.hasBell]).
 *
 * A tap text this build does not know reads as None ([TapIds.OFFERED]), so one of the five is
 * always ticked.
 */
object OnTapScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val cup = Cup.of(ctx.route)
        val stored = cup.of(ctx.ui).tap
        val current = stored.takeIf { it in TapIds.OFFERED } ?: TapIds.NONE
        val title = ctx.t[StringIds.ON_TAP]
        return menuPage(ctx, ctx.texts.upper(title), top = Dims.TEXT_TOP, exit = ctx.root) {
            val items = TapIds.OFFERED.mapIndexed { k, tap ->
                item(ctx, cup, tap, tap == current, k, title)
            }
            optionList(this, items, gap = OPTION_GAP)
            if (current == TapIds.RING_BELL) {
                if (cup.hasBell(ctx.ui)) bell(this, ctx, cup)
                volume(this, ctx, cup)
            }
            moreActions(this, ctx)
            // The More actions card leaves an option's gap after it too.
            y += HELP_GAP - OPTION_GAP
            settingHelp(this, ctx, "help", StringIds.ON_TAP_HELP, gapAfter = HOLD_GAP)
            settingHelp(this, ctx, "helpHold", StringIds.ON_TAP_LONG_PRESS)
            start = StopId(idOf(current))
        }.copy(onGrey = true)
    }

    /**
     * The field's bell, under the options while Ring the bell is the choice: the example field
     * ([example]), the switch Show the bell (`FieldConfig.tapIcon`), while it is on Bell colour
     * with its strip (`FieldConfig.tapIconColour`). ● stores each, the page stays and the example
     * follows. Bell volume ([volume]) comes after them.
     */
    private fun bell(col: Column<BuildCtx>, ctx: BuildCtx, cup: Cup) {
        example(col, ctx, cup)
        val config = cup.of(ctx.ui)
        val row = switchItem(
            ctx, "bellIcon", ctx.t[StringIds.TAP_BELL_ICON], ctx.t[StringIds.TAP_BELL_ICON_HELP],
            on = config.tapIcon,
        ) { c -> cup.edit(c.editor) { it.copy(tapIcon = !it.tapIcon) } }
        rowList(col, listOf(row), gap = OPTION_GAP, toggleWords = false)
        if (config.tapIcon) colour(col, ctx, cup)
    }

    /** Bell colour: its name over its strip. */
    private fun colour(col: Column<BuildCtx>, ctx: BuildCtx, cup: Cup) {
        val name = ctx.t[StringIds.TAP_BELL_COLOUR]
        settingLabel(col, ctx, "l-bellColour", name, SETTING_LABEL_GAP)
        val colours = TapIconColour.entries
        greyStrip(
            col, ctx, "bellColour", name,
            words = colours.map { ctx.t[wordOf(it)] },
            current = colours.indexOf(cup.of(ctx.ui).tapIconColour),
            gapAfter = STRIP_GAP,
        ) { c, k -> cup.edit(c.editor) { it.copy(tapIconColour = colours[k]) } }
    }

    /**
     * Bell volume (`FieldConfig.bellVolume`, KE-196): its name, a line that says what a step
     * changes, and a strip of the eight steps of [BellVolume]. It stands with the switch off too:
     * the bell rings without its icon. A pick makes no sound.
     */
    private fun volume(col: Column<BuildCtx>, ctx: BuildCtx, cup: Cup) {
        val name = ctx.t[StringIds.TAP_BELL_VOLUME]
        settingLabel(col, ctx, "l-bellVolume", name, SETTING_HELP_GAP)
        settingHelp(
            col, ctx, "d-bellVolume", StringIds.TAP_BELL_VOLUME_HELP, gapAfter = SETTING_LABEL_GAP,
        )
        val steps = BellVolume.STEPS.toList()
        greyStrip(
            col, ctx, "bellVolume", name,
            words = steps.map { it.toString() },
            current = steps.indexOf(cup.of(ctx.ui).bellVolume),
            gapAfter = STRIP_GAP,
        ) { c, k -> cup.edit(c.editor) { it.copy(bellVolume = steps[k]) } }
    }

    /**
     * The field on its band, with the bell as it is set now. An empty Blend, or one this build does
     * not know, shows Style's example instead: an empty cup has no bell.
     */
    private fun example(col: Column<BuildCtx>, ctx: BuildCtx, cup: Cup) {
        val config = cup.of(ctx.ui)
        val own = cup.shot(ctx)
        val demo = DemoFieldsGen.of(EXAMPLE_FIELD)
        val shot = own ?: Samples.demo(ctx, demo).copy(tapIcon = TapMark.of(config))
        val main = if (own == null) demo.main else config.main
        val second = if (own == null) demo.second else config.second
        val spoken = exampleLabel(
            ctx, shot, main?.let(ctx.catalogue::byId), second?.let(ctx.catalogue::byId),
        )
        // In Baseline the bar of the power zones can leave the bell no room at half width.
        val narrow = shot.style.layout == Layout.BASELINE &&
            (shot.content as? FieldContent.Values)?.bar?.kind == ZoneKind.POWER
        val drawn = if (narrow) shot.copy(cellKey = SpecialCell.KEY) else shot
        val ride = (cup as? Cup.Card)?.let { Samples.ride(ctx, it.slot) }
        exampleBand(col, "ex", drawn, spoken, BAND_GAP, ride)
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
        cup: Cup,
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
                    if (!selected) cup.edit(c.editor) { it.picked(tap) }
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

    /** Between a bell setting's strip and the next setting. */
    private const val STRIP_GAP = 20

    /** Between More actions and the line under it. */
    private const val HELP_GAP = 16

    /**
     * Between the line on what a tap does and the one on the long-press it costs: a field with a
     * tap loses the Karoo's long-press; None keeps it.
     */
    private const val HOLD_GAP = 12
}
