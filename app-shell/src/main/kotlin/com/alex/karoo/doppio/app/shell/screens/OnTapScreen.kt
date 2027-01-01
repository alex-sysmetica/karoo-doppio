package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.BellVolume
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.TapId
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.VideoLength
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Cup
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.TapIcons
import com.alex.karoo.doppio.app.shell.blocks.EXAMPLE_FIELD
import com.alex.karoo.doppio.app.shell.blocks.FieldTag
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
 * The screen `onTap`, a field's On tap, opened by the On tap row of its page (KE-38): the
 * choices of [TapIds.OFFERED], the one stored with the tick. First comes Default action with what
 * that is now, as Settings say for all fields ([TapAllScreen], KE-238), then None. ● stores a
 * choice and goes back to the Blend, as a value picker does; only a new pick of a tap that acts on
 * the spot ([TapIds.WITH_ICON]) stays: it turns the field's icon of it on and brings its example
 * and its settings ([icon]; [volume] of the bell, KE-167; [capture], KE-216). The page lies on
 * grey, its cards as far apart as a value picker's (KE-146). Under them a greyed More actions
 * card, no stop, under the construction tape: more come later (POI and more). Two lines at the
 * bottom say what a tap on the field does and that it costs the field the Karoo's long-press
 * during a ride, which None keeps.
 *
 * A specialty field has the page too (KE-201): its first card keeps the choice. Heart rate and
 * Power have all of the settings, as a Blend (KE-206). No card of a Trio has room for the icon of
 * its tap, so a Trio has the settings without the icon's ([Cup.hasTapIcon]).
 *
 * A tap text this build does not know reads as the default ([TapIds.OFFERED]), so one of the
 * choices is always ticked.
 */
object OnTapScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val cup = Cup.of(ctx.route)
        val stored = cup.of(ctx.ui).tap
        val current = stored.takeIf { it in TapIds.OFFERED } ?: TapIds.DEFAULT
        val title = ctx.t[StringIds.ON_TAP]
        // A pick that the bottom pills cover at the page's top opens in the middle (rule 24).
        var covered = false
        return menuPage(ctx, ctx.texts.upper(title), top = Dims.TEXT_TOP, exit = ctx.root) {
            val items = TapIds.OFFERED.mapIndexed { k, tap ->
                item(ctx, cup, tap, tap == current, k, title)
            }
            val before = items.take(TapIds.OFFERED.indexOf(current))
            covered = y + before.sumOf { it.element.rect.h + OPTION_GAP } +
                items[before.size].element.rect.h > Dims.BOTTOM
            optionList(this, items, gap = OPTION_GAP)
            if (FieldTag.of(ctx, current) != null) needsOk(this, ctx)
            if (cup.hasTapIcon(ctx.ui)) Mark.of(current)?.let { icon(this, ctx, cup, it) }
            if (current == TapIds.RING_BELL) volume(this, ctx, cup)
            if (current in TapIds.CAPTURES) capture(this, ctx, cup, current)
            moreActions(this, ctx)
            // The More actions card leaves an option's gap after it too.
            y += HELP_GAP - OPTION_GAP
            settingHelp(this, ctx, "help", StringIds.ON_TAP_HELP, gapAfter = HOLD_GAP)
            settingHelp(this, ctx, "helpHold", StringIds.ON_TAP_LONG_PRESS)
            start = StopId(idOf(current))
        }.copy(onGrey = true, centreStart = covered)
    }

    /**
     * The banner under the choices while the rider has said no to the capture that is picked
     * (KE-216): what happened, and ● opens Android's question again. It is gone after a yes.
     */
    private fun needsOk(col: Column<BuildCtx>, ctx: BuildCtx) {
        val name = ctx.t[StringIds.TAP_NEEDS_OK]
        val help = ctx.t[StringIds.TAP_NEEDS_OK_HELP]
        val lines = Lines.split(name, TextStyle.TITLE, TITLE_W, ctx.measure)
        val sub = Lines.split(help, TextStyle.SUB, TITLE_W, ctx.measure)
        val id = ElementId("needsOk")
        col.add(
            Option(
                id = id,
                rect = Column.listRect(Heights.option(lines.size, sub.size, OPTION_H)),
                variant = OptionVariant.WARNING,
                title = lines,
                sub = sub,
                lead = null,
                flag = null,
                sample = emptyList(),
                selected = false,
                enabled = true,
                icon = TapIcons.WARNING.ref(),
                onGrey = true,
            ),
            OPTION_GAP,
        )
        col.stop(
            Stop(
                id = StopId(id.id),
                element = id,
                pill = PillWord.OPEN,
                spoken = Speak.button(ctx.texts.joinPeriod(name, help)),
                press = { c ->
                    c.askCapture()
                    null
                },
            ),
        )
    }

    /** The words and the element ids of a tap's icon: the bell, or the camera of a capture. */
    private enum class Mark(
        val id: String,
        val show: StringId,
        val help: StringId,
        val colour: StringId,
    ) {
        BELL(
            "bell", StringIds.TAP_BELL_ICON, StringIds.TAP_BELL_ICON_HELP,
            StringIds.TAP_BELL_COLOUR,
        ),
        CAMERA(
            "camera", StringIds.TAP_CAMERA_ICON, StringIds.TAP_CAMERA_ICON_HELP,
            StringIds.TAP_CAMERA_COLOUR,
        ),
        ;

        companion object {
            fun of(tap: TapId): Mark? = when (tap) {
                TapIds.RING_BELL -> BELL
                in TapIds.CAPTURES -> CAMERA
                else -> null
            }
        }
    }

    /**
     * The field's icon of its tap, under the options while the choice has one: the example field
     * ([example]), the switch Show the bell or Show the camera (`FieldConfig.tapIcon`), while it
     * is on the icon's colour with its strip (`FieldConfig.tapIconColour`). ● stores each, the
     * page stays and the example follows. The settings of the tap itself come after them.
     */
    private fun icon(col: Column<BuildCtx>, ctx: BuildCtx, cup: Cup, mark: Mark) {
        example(col, ctx, cup)
        val config = cup.of(ctx.ui)
        val row = switchItem(
            ctx, "${mark.id}Icon", ctx.t[mark.show], ctx.t[mark.help], on = config.tapIcon,
        ) { c -> cup.edit(c.editor) { it.copy(tapIcon = !it.tapIcon) } }
        rowList(col, listOf(row), gap = OPTION_GAP, toggleWords = false)
        if (config.tapIcon) colour(col, ctx, cup, mark)
    }

    /** Bell colour or Camera colour: its name over its strip. */
    private fun colour(col: Column<BuildCtx>, ctx: BuildCtx, cup: Cup, mark: Mark) {
        val name = ctx.t[mark.colour]
        settingLabel(col, ctx, "l-${mark.id}Colour", name, SETTING_LABEL_GAP)
        val colours = TapIconColour.entries
        greyStrip(
            col, ctx, "${mark.id}Colour", name,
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
     * The settings of a tap that captures the screen (KE-216): for a video its length
     * (`FieldConfig.videoLength`), then what the first tap of a ride does ([firstTap]), the switch
     * Beep (`FieldConfig.captureBeep`) and where the captures are kept.
     */
    private fun capture(col: Column<BuildCtx>, ctx: BuildCtx, cup: Cup, tap: TapId) {
        val video = tap == TapIds.RECORD_VIDEO
        val config = cup.of(ctx.ui)
        if (video) length(col, ctx, cup)
        firstTap(col, ctx)
        val help = if (video) StringIds.TAP_BEEP_VIDEO_HELP else StringIds.TAP_BEEP_SHOT_HELP
        val beep = switchItem(
            ctx, "captureBeep", ctx.t[StringIds.TAP_BEEP], ctx.t[help], on = config.captureBeep,
        ) { c -> cup.edit(c.editor) { it.copy(captureBeep = !it.captureBeep) } }
        rowList(col, listOf(beep), gap = HELP_GAP, toggleWords = false)
        val kept = if (video) StringIds.TAP_RECORD_VIDEO_HELP else StringIds.TAP_SCREENSHOT_HELP
        settingHelp(col, ctx, "helpCapture", kept, gapAfter = STRIP_GAP)
    }

    /**
     * What to expect of the first tap of a ride: it opens Android's question, which speaks of
     * recording and casting for a single picture too, and it only asks. Over the switch Beep and
     * not at the page's end: ▼ past the last stop scrolls the page, and with much text under it
     * that stop would leave the screen.
     */
    private fun firstTap(col: Column<BuildCtx>, ctx: BuildCtx) {
        val name = ctx.t[StringIds.TAP_FIRST]
        settingLabel(col, ctx, "l-firstTap", name, SETTING_HELP_GAP)
        settingHelp(col, ctx, "firstTapAsks", StringIds.TAP_FIRST_ASKS, gapAfter = HOLD_GAP)
        settingHelp(col, ctx, "firstTapThen", StringIds.TAP_FIRST_THEN, gapAfter = HOLD_GAP)
        settingHelp(col, ctx, "firstTapBefore", StringIds.TAP_FIRST_BEFORE, gapAfter = STRIP_GAP)
    }

    /** Video length: its name over a strip of the lengths of [VideoLength]. */
    private fun length(col: Column<BuildCtx>, ctx: BuildCtx, cup: Cup) {
        val name = ctx.t[StringIds.TAP_VIDEO_LENGTH]
        settingLabel(col, ctx, "l-videoLength", name, SETTING_LABEL_GAP)
        greyStrip(
            col, ctx, "videoLength", name,
            words = VideoLength.SECONDS.map { ctx.t.format(StringIds.TAP_VIDEO_SECONDS, it) },
            current = VideoLength.SECONDS.indexOf(cup.of(ctx.ui).videoLength),
            gapAfter = STRIP_GAP,
        ) { c, k -> cup.edit(c.editor) { it.copy(videoLength = VideoLength.SECONDS[k]) } }
    }

    /**
     * The field on its band, with the icon of its tap as it is set now. An empty Blend, or one this
     * build does not know, shows Style's example instead: an empty cup has no icon.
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
        val ride = (cup as? Cup.Card)?.let { Samples.ride(ctx, it.slot) }
        exampleBand(col, "ex", shot, spoken, BAND_GAP, ride)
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
        TapIds.DEFAULT -> StringIds.TAP_DEFAULT
        TapIds.OPEN_BLEND -> StringIds.TAP_OPEN_BLEND
        TapIds.OPEN_FIELDS -> StringIds.TAP_OPEN_FIELDS
        TapIds.OPEN_STYLE -> StringIds.TAP_OPEN_STYLE
        TapIds.RING_BELL -> StringIds.TAP_RING_BELL
        TapIds.SCREENSHOT -> StringIds.TAP_SCREENSHOT
        TapIds.RECORD_VIDEO -> StringIds.TAP_RECORD_VIDEO
        else -> StringIds.TAP_NONE
    }

    /**
     * The icon of [tap]'s option: Open all fields and Open style settings have the icons of the
     * pages they open, Fields and Style.
     */
    internal fun iconOf(tap: TapId): IconSlot = when (tap) {
        TapIds.DEFAULT -> RowSlots.SETTINGS
        TapIds.OPEN_BLEND -> TapIcons.OPEN_FIELD
        TapIds.OPEN_FIELDS -> RowSlots.FIELDS
        TapIds.OPEN_STYLE -> RowSlots.STYLE
        TapIds.RING_BELL -> TapIcons.RING_BELL
        TapIds.SCREENSHOT -> TapIcons.SCREENSHOT
        TapIds.RECORD_VIDEO -> TapIcons.RECORD_VIDEO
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
        val now = ctx.t[nameOf(ctx.ui.app.tap)].takeIf { tap == TapIds.DEFAULT }
        val place = ctx.texts.positionOptionIn(k + 1, TapIds.OFFERED.size, title)
        return option(ctx, tap, ctx.t[nameOf(tap)], now, selected, place) { c ->
            if (!selected) cup.edit(c.editor) { it.picked(tap) }
            when {
                tap in TapIds.WITH_ICON && !selected -> null
                c.root -> Outcome(leave = true)
                else -> Outcome(pop = 1)
            }
        }
    }

    /** The card of [tap] with its [name], a second line [sub] and its stop. [place]: as it is said. */
    internal fun option(
        ctx: BuildCtx,
        tap: TapId,
        name: String,
        sub: String?,
        selected: Boolean,
        place: String,
        press: (BuildCtx) -> Outcome?,
    ): PickerItem<BuildCtx> {
        val lines = Lines.split(name, TextStyle.TITLE, TITLE_W, ctx.measure)
        val more = sub?.let { Lines.split(it, TextStyle.SUB, TITLE_W, ctx.measure) }.orEmpty()
        val id = idOf(tap)
        return PickerItem(
            Option(
                id = ElementId(id),
                rect = Column.listRect(Heights.option(lines.size, more.size, OPTION_H)),
                variant = OptionVariant.VALUE,
                title = lines,
                sub = more,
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
                    ctx, if (sub == null) name else ctx.texts.joinPeriod(name, sub), selected, place,
                ),
                press = press,
            ),
        )
    }

    /** With the choice [tap]. A new pick of a tap with an icon turns the field's icon on. */
    private fun FieldConfig.picked(tap: TapId): FieldConfig =
        copy(tap = tap, tapIcon = tapIcon || tap in TapIds.WITH_ICON)

    /** An option: 84 px at least, and as far from the next as a value picker's. */
    private const val OPTION_H = 84
    internal const val OPTION_GAP = Dims.LIST_GAP

    /** The words' width: the card less its icon, the tick and their padding. */
    private const val TITLE_W = 328.0

    /** The example's band ends at the line over the switch, which is 2 px high, as a Blend's. */
    private const val BAND_GAP = 2

    /** Between a bell setting's strip and the next setting. */
    private const val STRIP_GAP = 20

    /** Between More actions and the line under it. */
    internal const val HELP_GAP = 16

    /**
     * Between the line on what a tap does and the one on the long-press it costs: a field with a
     * tap loses the Karoo's long-press; None keeps it.
     */
    internal const val HOLD_GAP = 12
}
