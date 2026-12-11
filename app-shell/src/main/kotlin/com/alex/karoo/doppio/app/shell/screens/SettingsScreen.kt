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
import com.alex.karoo.doppio.app.shell.gen.ReleasesGen
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `settings`: one list of rows and three plain bands from the top, then the footer.
 *
 * Language, the switch Update notices, What's new (owner, 2026-12-08: under Update notices),
 * the row Accessibility (its switches on a page of their own: owner, 2026-12-07), the band
 * Developer with Show introduction and, in a debug build, Debug, then the band About with Help
 * build Doppio and Licences. A switch flips its setting and the page stays; a row opens its
 * screen. The footer names the version and the repository's short address.
 */
object SettingsScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        // The list starts where a text page's body starts, under the title bar.
        menuPage(ctx, ctx.t[StringIds.BAR_SETTINGS], top = Dims.TEXT_TOP, exit = ctx.root) {
            rowList(this, rows(ctx), gap = 0)
            y += FOOT_GAP
            val foot = ctx.t.format(
                StringIds.SETTINGS_FOOTER,
                ctx.env.versionName,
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
        }

    private fun rows(ctx: BuildCtx): List<PickerItem<BuildCtx>> {
        val app = ctx.ui.app
        val language = language(ctx)
        val newest = ReleasesGen.all.first()
        return listOf(
            nav(
                ctx, "rLang", RowSlots.LANGUAGE, StringIds.LANGUAGE, language,
                ctx.t.format(StringIds.SETTINGS_LANGUAGE_LABEL, language),
            ) { Outcome(go = Route(ScreenId.LANG_SET)) },
            switch(
                ctx, "sUpd", StringIds.UPDATE_NOTICES, StringIds.SETTINGS_UPDATE_NOTICES_HELP,
                app.updateNotices,
            ) { it.copy(updateNotices = !it.updateNotices) },
            // Owner, 2026-12-08: What's new under Update notices, above Accessibility.
            nav(
                ctx, "rNew", RowSlots.WHATS_NEW, StringIds.WHATS_NEW,
                ctx.t.format(StringIds.VERSION_LINE, newest.version),
                ctx.t.format(StringIds.SETTINGS_WHATS_NEW_LABEL, newest.version),
            ) { c ->
                // Opening the notes clears the badge: What's new itself writes nothing.
                c.editor.state { it.copy(whatsNewSeen = newest.version) }
                Outcome(go = Route(ScreenId.WHATS_NEW))
            },
            // Owner, 2026-12-07: the Accessibility switches one level deeper, on their own page.
            nav(
                ctx, "rAcc", RowSlots.ACCESSIBILITY, StringIds.ACCESSIBILITY,
                ctx.t[StringIds.SETTINGS_ACCESSIBILITY_SUB], ctx.t[StringIds.ACCESSIBILITY],
            ) { Outcome(go = Route(ScreenId.ACCESSIBILITY)) },
        ) + cards(ctx) + listOf(
            // Owner, 2026-12-07: Show introduction and Debug in a band of their own, above About.
            band(ctx, "hDev", StringIds.DEVELOPER),
            nav(
                ctx, "rIntro", RowSlots.INTRO, StringIds.SHOW_INTRODUCTION,
                ctx.t[StringIds.SETTINGS_INTRO_SUB],
                ctx.t[StringIds.SHOW_INTRODUCTION],
            ) { Outcome(go = Route(ScreenId.WELCOME)) },
        ) + debugRow(ctx) + listOf(
            band(ctx, "hAbout", StringIds.ABOUT),
            nav(
                ctx, "rHelp", RowSlots.HELP, StringIds.HELP_BUILD_DOPPIO,
                ctx.t[StringIds.SETTINGS_HELP_SUB],
                ctx.t[StringIds.SETTINGS_HELP_LABEL],
            ) { Outcome(go = Route(ScreenId.CONTRIB)) },
            nav(
                ctx, "rLic", RowSlots.LICENCES, StringIds.LICENCES,
                ctx.t[StringIds.SETTINGS_LICENCES_SUB],
                ctx.t[StringIds.LICENCES],
            ) { Outcome(go = Route(ScreenId.LICENCES)) },
        )
    }

    /**
     * A debug build's row Debug, under Show introduction, which opens the Debug page (owner,
     * 2026-12-07: the debug switch one level deeper). English only: a release build never shows
     * it, and has no way to the page. Sized and split as every nav row is.
     */
    private fun debugRow(ctx: BuildCtx): List<PickerItem<BuildCtx>> {
        ctx.debug ?: return emptyList()
        val name = "Debug"
        val sub = "Switches and tools for testing this build."
        val element = ElementId("rDebug")
        val titleLines = Lines.split(name, TextStyle.TITLE, ROW_SUB_W, ctx.measure)
        val subLines = Lines.split(sub, TextStyle.SUB, ROW_SUB_W, ctx.measure)
        return listOf(
            PickerItem(
                Row(
                    id = element,
                    rect = fullWidth(Heights.row(titleLines.size, subLines.size)),
                    kind = RowKind.NAV,
                    icon = RowSlots.DEBUG.ref(),
                    swatch = null,
                    title = titleLines,
                    sub = subLines,
                    on = null,
                    toggleWord = null,
                    count = null,
                    open = null,
                ),
                Stop(
                    id = StopId("rDebug"),
                    element = element,
                    pill = PillWord.OPEN,
                    spoken = Speak.button(name),
                    press = { Outcome(go = Route(ScreenId.DEBUG)) },
                ),
            ),
        )
    }

    /**
     * The Debug page's switch, Always start at Welcome, on by default: while it is on, each cold
     * start begins the first run again. It shows the stored "remember the first run" inverted,
     * as the owner reads the switch (2026-12-07: on means always the onboarding). English only,
     * as the page shows only in a debug build; an empty list without the debug hooks. Its name
     * and its help wrap at the switch column and the row grows with them, as every switch row.
     */
    internal fun debugSwitch(ctx: BuildCtx): List<PickerItem<BuildCtx>> {
        val debug = ctx.debug ?: return emptyList()
        val on = !debug.rememberFirstRun
        val name = "Always start at Welcome"
        val helpText = "On: every start opens at Welcome, the first run as new."
        val titleLines = Lines.split(name, TextStyle.TITLE, SWITCH_HELP_W, ctx.measure)
        val lines = Lines.split(helpText, TextStyle.SUB, SWITCH_HELP_W, ctx.measure)
        val element = ElementId("sDebugFirstRun")
        val row = PickerItem<BuildCtx>(
            Row(
                id = element,
                rect = fullWidth(Heights.row(titleLines.size, lines.size)),
                kind = RowKind.SWITCH,
                icon = null,
                swatch = null,
                title = titleLines,
                sub = lines,
                on = on,
                toggleWord = null,
                count = null,
                open = null,
            ),
            Stop<BuildCtx>(
                id = StopId("sDebugFirstRun"),
                element = element,
                pill = null,
                spoken = Speak.switch(ctx, ctx.texts.joinPeriod(name, helpText), on),
                press = { c: BuildCtx ->
                    // On now: remember from here on; off now: start at Welcome again.
                    c.debug?.setRememberFirstRun(on)
                    null
                },
            ),
        )
        return listOf(row)
    }

    /**
     * The Debug page's row Timing lab, under the switch (owner, 2026-12-11, KE-116): ● opens the
     * timing lab on its own screen, which times what Bold costs the ride host for about a minute
     * and says whether it passes the pass limit; back returns here, and the page stays as it was.
     * English only, as the page shows only in a debug build; an empty list without the debug
     * hooks. No icon, as the page's switch has none. Sized and split as every nav row is.
     */
    internal fun debugTimingLab(ctx: BuildCtx): List<PickerItem<BuildCtx>> {
        ctx.debug ?: return emptyList()
        val name = "Timing lab"
        val sub = "Times Bold Off against +3/+3 on this device, for about a minute."
        val titleLines = Lines.split(name, TextStyle.TITLE, ROW_SUB_W, ctx.measure)
        val subLines = Lines.split(sub, TextStyle.SUB, ROW_SUB_W, ctx.measure)
        val element = ElementId("rTimingLab")
        val row = PickerItem<BuildCtx>(
            Row(
                id = element,
                rect = fullWidth(Heights.row(titleLines.size, subLines.size)),
                kind = RowKind.NAV,
                icon = null,
                swatch = null,
                title = titleLines,
                sub = subLines,
                on = null,
                toggleWord = null,
                count = null,
                open = null,
            ),
            Stop<BuildCtx>(
                id = StopId("rTimingLab"),
                element = element,
                pill = PillWord.OPEN,
                spoken = Speak.button(ctx.texts.joinPeriod(name, sub)),
                press = { c: BuildCtx ->
                    c.debug?.startTimingLab()
                    null
                },
            ),
        )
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
    ): PickerItem<BuildCtx> {
        val element = ElementId(id)
        val titleLines = Lines.split(ctx.t[title], TextStyle.TITLE, ROW_SUB_W, ctx.measure)
        val subLines = Lines.split(sub, TextStyle.SUB, ROW_SUB_W, ctx.measure)
        return PickerItem(
            Row(
                id = element,
                rect = fullWidth(Heights.row(titleLines.size, subLines.size)),
                kind = RowKind.NAV,
                icon = icon.ref(),
                swatch = null,
                title = titleLines,
                sub = subLines,
                on = null,
                toggleWord = null,
                count = null,
                open = null,
            ),
            Stop(
                id = StopId(id),
                element = element,
                pill = PillWord.OPEN,
                spoken = Speak.button(spoken),
                press = press,
            ),
        )
    }

    /**
     * A switch row without an icon: its name, its [help] line and the state [on]. ● flips the
     * setting through [flip] and the page stays. [rowList] gives the toggle's word and the pill.
     * The row grows when its name or its help wraps.
     */
    internal fun switch(
        ctx: BuildCtx,
        id: String,
        title: StringId,
        help: StringId,
        on: Boolean,
        flip: (AppSettings) -> AppSettings,
    ): PickerItem<BuildCtx> {
        val element = ElementId(id)
        val name = ctx.t[title]
        val helpText = ctx.t[help]
        val titleLines = Lines.split(name, TextStyle.TITLE, SWITCH_HELP_W, ctx.measure)
        val lines = Lines.split(helpText, TextStyle.SUB, SWITCH_HELP_W, ctx.measure)
        return PickerItem(
            Row(
                id = element,
                rect = fullWidth(Heights.row(titleLines.size, lines.size)),
                kind = RowKind.SWITCH,
                icon = null,
                swatch = null,
                title = titleLines,
                sub = lines,
                on = on,
                toggleWord = null,
                count = null,
                open = null,
            ),
            Stop(
                id = StopId(id),
                element = element,
                pill = null,
                spoken = Speak.switch(ctx, ctx.texts.joinPeriod(name, helpText), on),
                press = { c ->
                    c.editor.app(flip)
                    null
                },
            ),
        )
    }

    /**
     * Control Center: its band; the switch Show in Control Center, on by default; then the row
     * Card colour with the colour picked, which opens its page with the cards' preview (owner,
     * 2026-12-10, KE-113). Above Developer.
     */
    private fun cards(ctx: BuildCtx): List<PickerItem<BuildCtx>> {
        val title = ctx.t[StringIds.CARD_COLOUR]
        val sub = ctx.t[CardColourScreen.colourName(ctx.ui.app.cardColour)]
        val titleLines = Lines.split(title, TextStyle.TITLE, ROW_SUB_W, ctx.measure)
        val subLines = Lines.split(sub, TextStyle.SUB, ROW_SUB_W, ctx.measure)
        val element = ElementId("rCards")
        val row = PickerItem(
            Row(
                id = element,
                rect = fullWidth(Heights.row(titleLines.size, subLines.size)),
                kind = RowKind.NAV,
                icon = null,
                swatch = null,
                title = titleLines,
                sub = subLines,
                on = null,
                toggleWord = null,
                count = null,
                open = null,
            ),
            Stop<BuildCtx>(
                id = StopId("rCards"),
                element = element,
                pill = PillWord.OPEN,
                spoken = Speak.button(ctx.texts.joinPeriod(title, sub)),
                press = { Outcome(go = Route(ScreenId.CARD_COLOUR)) },
            ),
        )
        val shown = switch(
            ctx, "sCards", StringIds.SHOW_IN_CONTROL_CENTER, StringIds.SETTINGS_CARDS_HELP,
            ctx.ui.app.controlCenterCards,
        ) { it.copy(controlCenterCards = !it.controlCenterCards) }
        return listOf(band(ctx, "hCards", StringIds.CONTROL_CENTER), shown, row)
    }

    /** A plain band: the name in capitals, no icon, no count, no fold mark, no stop. */
    private fun band(ctx: BuildCtx, id: String, name: StringId): PickerItem<BuildCtx> {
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

    /**
     * The width a row's title and second line wrap at: the row less its padding, the icon, the
     * chevron and the gaps between them (`480 − 2 × 24 − 44 − 12.171875 − 2 × 18`).
     */
    private const val ROW_SUB_W = 339.828125

    /**
     * A switch's title and help column: `480 − 2 × 24` less the toggle (66), its word (36) and
     * two gaps.
     */
    private const val SWITCH_HELP_W = 298.0

    /** The footer: 18 px under the last row, two lines high. */
    private const val FOOT_GAP = 18

    private const val FOOT_H = 60.0
}
