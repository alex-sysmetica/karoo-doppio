package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.gen.AppInfoGen
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.navItem
import com.alex.karoo.doppio.app.shell.blocks.switchItem
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `settings`: one list of rows and two plain bands from the top, then the footer.
 *
 * Light or dark app (KE-176), the switch Update notices, Language, Who rides on Home (KE-204), On
 * tap, for all fields (KE-238), the row Accessibility (its switches on a page of their own), the band Control Center with its switch
 * and Card colour, then the band About with Help build Doppio, Developer (its rows on a page of
 * their own) and Licences. A switch flips its setting and the page stays; a row opens its screen.
 * The footer names the version and the repository's short address. The page lies on grey, which
 * shows over the first row and round the footer; its rows are white by day.
 */
object SettingsScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        // The list starts where a text page's body starts, under the title bar.
        menuPage(ctx, ctx.t[StringIds.BAR_SETTINGS], top = Dims.TEXT_TOP, exit = ctx.root) {
            rowList(this, rows(ctx), gap = 0, toggleWords = false)
            y += FOOT_GAP
            val foot = ctx.t.format(
                StringIds.SETTINGS_FOOTER,
                ctx.env.dev?.settings ?: ctx.env.versionName,
                AppInfoGen.shortUrl,
            )
            add(
                Text(
                    id = ElementId("foot"),
                    rect = Column.rect(FOOT_H),
                    style = TextStyle.SMALL,
                    lines = Lines.split(foot, TextStyle.SMALL, Dims.COL_W.toDouble(), ctx.measure),
                ),
            )
        }.copy(onGrey = true)

    private fun rows(ctx: BuildCtx): List<PickerItem<BuildCtx>> {
        val app = ctx.ui.app
        val language = language(ctx)
        return listOf(
            night(ctx),
            switch(
                ctx, "sUpd", StringIds.UPDATE_NOTICES, StringIds.SETTINGS_UPDATE_NOTICES_HELP,
                app.updateNotices,
            ) { it.copy(updateNotices = !it.updateNotices) },
            nav(
                ctx, "rLang", RowSlots.LANGUAGE, StringIds.LANGUAGE, language,
                ctx.t.format(StringIds.SETTINGS_LANGUAGE_LABEL, language),
            ) { Outcome(go = Route(ScreenId.LANG_SET)) },
            rider(ctx),
            tap(ctx),
            // The Accessibility switches one level deeper, on their own page.
            nav(
                ctx, "rAcc", RowSlots.ACCESSIBILITY, StringIds.ACCESSIBILITY,
                ctx.t[StringIds.SETTINGS_ACCESSIBILITY_SUB], ctx.t[StringIds.ACCESSIBILITY],
            ) { Outcome(go = Route(ScreenId.ACCESSIBILITY)) },
        ) + cards(ctx) + listOf(
            band(ctx, "hAbout", StringIds.ABOUT),
            nav(
                ctx, "rHelp", RowSlots.HELP, StringIds.HELP_BUILD_DOPPIO,
                ctx.t[StringIds.SETTINGS_HELP_SUB],
                ctx.t[StringIds.SETTINGS_HELP_LABEL],
            ) { Outcome(go = Route(ScreenId.CONTRIB)) },
            // Its rows are on a page of their own, as Accessibility's.
            nav(
                ctx, "rDev", RowSlots.DEBUG, StringIds.DEVELOPER,
                ctx.t[StringIds.SETTINGS_DEVELOPER_SUB],
                ctx.t[StringIds.DEVELOPER],
            ) { Outcome(go = Route(ScreenId.DEVELOPER)) },
            nav(
                ctx, "rLic", RowSlots.LICENCES, StringIds.LICENCES,
                ctx.t[StringIds.SETTINGS_LICENCES_SUB],
                ctx.t[StringIds.LICENCES],
            ) { Outcome(go = Route(ScreenId.LICENCES)) },
        )
    }

    /** Light or dark app: the way picked is its second line, and its page offers the others. */
    private fun night(ctx: BuildCtx): PickerItem<BuildCtx> {
        val picked = ctx.t[NightScreen.nameOf(ctx.ui.app.nightMode)]
        return nav(
            ctx, "rNight", RowSlots.NIGHT, StringIds.NIGHT_ROW, picked,
            ctx.texts.joinPeriod(ctx.t[StringIds.NIGHT_ROW], picked),
        ) { Outcome(go = Route(ScreenId.NIGHT_SET)) }
    }

    /** Who rides on Home: the pick is its second line, and its page offers the others. */
    private fun rider(ctx: BuildCtx): PickerItem<BuildCtx> {
        val rides = ctx.t[HomeRiderScreen.nameOf(ctx.ui.app.homeRider)]
        return nav(
            ctx, "rRider", RowSlots.RIDER, StringIds.HOME_RIDER, rides,
            ctx.texts.joinPeriod(ctx.t[StringIds.HOME_RIDER], rides),
        ) { Outcome(go = Route(ScreenId.HOME_RIDER)) }
    }

    /** On tap, for all fields: the pick is its second line, and its page offers the others. */
    private fun tap(ctx: BuildCtx): PickerItem<BuildCtx> {
        val picked = ctx.t[TapAllScreen.nameOf(ctx.ui.app.tap)]
        return nav(
            ctx, "rTap", RowSlots.ON_TAP, StringIds.TAP_ALL, picked,
            ctx.texts.joinPeriod(ctx.t[StringIds.TAP_ALL], picked),
        ) { Outcome(go = Route(ScreenId.TAP_ALL)) }
    }

    /**
     * A debug build's row Debug, the last of the Developer page, which opens the Debug page: the
     * debug switch one level deeper. English only: a release build never shows it, and has no way
     * to the page. Sized and split as every nav row is.
     */
    internal fun debugRow(ctx: BuildCtx): List<PickerItem<BuildCtx>> {
        ctx.debug ?: return emptyList()
        val name = "Debug"
        val sub = "Switches and tools for testing this build."
        val row = navItem(ctx, "rDebug", name, sub, label = name, RowSlots.DEBUG.ref()) {
            Outcome(go = Route(ScreenId.DEBUG))
        }
        return listOf(row)
    }

    /**
     * The Debug page's switch, Always start at Welcome, on by default: while it is on, each cold
     * start begins the first run again. It shows the stored "remember the first run" inverted,
     * so that on means the onboarding every time. English only, as the page shows only in a
     * debug build; an empty list without the debug hooks. Its name and its help wrap at the
     * switch column and the row grows with them, as every switch row.
     */
    internal fun debugSwitch(ctx: BuildCtx): List<PickerItem<BuildCtx>> {
        val debug = ctx.debug ?: return emptyList()
        val on = !debug.rememberFirstRun
        val name = "Always start at Welcome"
        val helpText = "On: every start opens at Welcome, the first run as new."
        val row = switchItem(ctx, "sDebugFirstRun", name, helpText, on) { c ->
            // On now: remember from here on; off now: start at Welcome again.
            c.debug?.setRememberFirstRun(on)
        }
        return listOf(row)
    }

    /**
     * The Debug page's row Timing lab, under the switch (KE-116): ● opens the timing lab on its
     * own screen, which times what Bold costs the ride host for about a minute and says whether
     * it passes the pass limit; back returns here, and the page stays as it was. English only, as
     * the page shows only in a debug build; an empty list without the debug hooks. No icon, as
     * the page's switch has none. Sized and split as every nav row is.
     */
    internal fun debugTimingLab(ctx: BuildCtx): List<PickerItem<BuildCtx>> {
        ctx.debug ?: return emptyList()
        val name = "Timing lab"
        val sub = "Times Bold Off against +3/+3 on this device, for about a minute."
        val row = navItem(ctx, "rTimingLab", name, sub, ctx.texts.joinPeriod(name, sub)) { c ->
            c.debug?.startTimingLab()
            null
        }
        return listOf(row)
    }

    /**
     * The second line of Language: the app language's own name, and while Field names in English
     * is on in another language than English, the template that says so.
     */
    private fun language(ctx: BuildCtx): String {
        val lang = ctx.t.lang
        val name = LanguageTableGen.rows.first { it.id == lang }.nativeName
        return if (ctx.fieldNamesEnglish && lang != LangIds.EN) {
            ctx.t.format(StringIds.SETTINGS_LANGUAGE_SUB_ENGLISH_NAMES, name)
        } else {
            name
        }
    }

    /**
     * A row that opens a screen: its icon, its title, its [sub] line and its [spoken] label. It
     * grows when its title or its line wraps.
     */
    internal fun nav(
        ctx: BuildCtx,
        id: String,
        icon: IconSlot,
        title: StringId,
        sub: String,
        spoken: String,
        press: (BuildCtx) -> Outcome,
    ): PickerItem<BuildCtx> = navItem(ctx, id, ctx.t[title], sub, spoken, icon.ref(), press = press)

    /**
     * A switch row without an icon ([switchItem]): its name, its [help] line and the state [on].
     * ● flips the setting through [flip] and the page stays. [rowList] gives the pill. The row
     * grows when its name or its help wraps.
     */
    internal fun switch(
        ctx: BuildCtx,
        id: String,
        title: StringId,
        help: StringId,
        on: Boolean,
        flip: (AppSettings) -> AppSettings,
    ): PickerItem<BuildCtx> = switchItem(ctx, id, ctx.t[title], ctx.t[help], on) { c ->
        c.editor.app(flip)
    }

    /**
     * Control Center: its band; the switch Show in Control Center, off by default; then the row
     * Card colour with the colour picked, which opens its page with the cards' preview (KE-113).
     * Above About.
     */
    private fun cards(ctx: BuildCtx): List<PickerItem<BuildCtx>> {
        val title = ctx.t[StringIds.CARD_COLOUR]
        val sub = ctx.t[CardColourScreen.colourName(ctx.ui.app.cardColour)]
        val row = navItem(ctx, "rCards", title, sub, ctx.texts.joinPeriod(title, sub)) {
            Outcome(go = Route(ScreenId.CARD_COLOUR))
        }
        val shown = switch(
            ctx, "sCards", StringIds.SHOW_IN_CONTROL_CENTER, StringIds.SETTINGS_CARDS_HELP,
            ctx.ui.app.controlCenterCards,
        ) { it.copy(controlCenterCards = !it.controlCenterCards) }
        return listOf(band(ctx, "hCards", StringIds.CONTROL_CENTER), shown, row)
    }

    /** A plain band: the name in capitals, no icon, no count, no fold mark, no stop. */
    internal fun band(ctx: BuildCtx, id: String, name: StringId): PickerItem<BuildCtx> {
        val text = ctx.t[name]
        return PickerItem(
            Row(
                id = ElementId(id),
                rect = fullWidth(Dims.SECTION_H.toDouble()),
                kind = RowKind.SECTION,
                icon = null,
                swatch = null,
                title = listOf(ctx.texts.upper(text)),
                sub = emptyList(),
                on = null,
                toggleWord = null,
                count = null,
                open = null,
                spoken = Speak.band(ctx, text, count = null),
            ),
            stop = null,
        )
    }

    private fun fullWidth(h: Double) =
        Column.rect(h, x = 0.0, w = Dims.SCREEN_W.toDouble())

    /** The footer: 18 px under the last row, two lines high. */
    private const val FOOT_GAP = 18

    private const val FOOT_H = 60.0
}
