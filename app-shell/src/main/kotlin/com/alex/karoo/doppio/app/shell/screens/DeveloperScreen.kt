package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `developer`, opened by Settings › Developer: the switches Record debug logs
 * (`AppSettings.debugLogs`) and Longer cities (`AppSettings.longCities`), then the two parts of
 * the first run, each in a band of its own, and last, in a debug build alone, the row Debug.
 *
 * - Welcome tour: `welcome` and the introduction's four pages.
 * - Welcome setup: the pages from the language to All set.
 *
 * Each band has the row Show now, which opens its part alone, and the switch Show each time,
 * which opens it at each cold start of the app. The page lies on grey, as Settings.
 */
object DeveloperScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val app = ctx.ui.app
        val title = ctx.texts.upper(ctx.t[StringIds.DEVELOPER])
        val logs = SettingsScreen.switch(
            ctx, "sLogs", StringIds.RECORD_DEBUG_LOGS, StringIds.SETTINGS_DEBUG_LOGS_HELP,
            app.debugLogs,
        ) { it.copy(debugLogs = !it.debugLogs) }
        val cities = SettingsScreen.switch(
            ctx, "sCities", StringIds.LONGER_CITIES, StringIds.SETTINGS_LONGER_CITIES_HELP,
            app.longCities,
        ) { it.copy(longCities = !it.longCities) }
        val tour = Part(
            "Tour", StringIds.WELCOME_TOUR, StringIds.SETTINGS_INTRO_SUB, ScreenId.WELCOME,
            StringIds.SETTINGS_TOUR_EACH_TIME_HELP, app.tourEachTime,
        ) { it.copy(tourEachTime = !it.tourEachTime) }
        val setup = Part(
            "Setup", StringIds.WELCOME_SETUP, StringIds.SETTINGS_SETUP_SUB, ScreenId.LANG,
            StringIds.SETTINGS_SETUP_EACH_TIME_HELP, app.setupEachTime,
        ) { it.copy(setupEachTime = !it.setupEachTime) }
        return menuPage<BuildCtx>(ctx, title, top = Dims.TEXT_TOP) {
            rowList(
                this,
                listOf(logs, cities) + rows(ctx, tour) + rows(ctx, setup) +
                    SettingsScreen.debugRow(ctx),
                gap = 0,
                toggleWords = false,
            )
        }.copy(onGrey = true)
    }

    /**
     * One part of the first run: the end of its ids [key], its [name], the line [sub] of its row,
     * the screen [first] it starts at, and its switch: the line [help], the state [on], [flip].
     */
    private class Part(
        val key: String,
        val name: StringId,
        val sub: StringId,
        val first: ScreenId,
        val help: StringId,
        val on: Boolean,
        val flip: (AppSettings) -> AppSettings,
    )

    /** The band of [part], its row `r<key>` and its switch `s<key>`. */
    private fun rows(ctx: BuildCtx, part: Part): List<PickerItem<BuildCtx>> = listOf(
        SettingsScreen.band(ctx, "h${part.key}", part.name),
        SettingsScreen.nav(
            ctx, "r${part.key}", RowSlots.INTRO, StringIds.SHOW_NOW, ctx.t[part.sub],
            // The band's name too: two rows of this page are called Show now.
            ctx.texts.joinPeriod(ctx.t[part.name], ctx.t[StringIds.SHOW_NOW]),
        ) { Outcome(go = Route(part.first)) },
        SettingsScreen.switch(
            ctx, "s${part.key}", StringIds.SHOW_EACH_TIME, part.help, part.on, part.flip,
        ),
    )
}
