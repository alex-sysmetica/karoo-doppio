package com.alex.karoo.doppio.app.ui

import android.app.Activity
import android.content.res.Resources
import android.graphics.drawable.ColorDrawable
import android.os.Build
import com.alex.karoo.doppio.app.R
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.NightNow
import com.alex.karoo.doppio.app.core.model.NightRule

/**
 * What shows of Doppio where its pages do not, in the look they wear (KE-176): the window under
 * the first frame, and the window the system draws while the app starts, which would be a white
 * flash in the dark.
 *
 * Only this activity's window and the app's own starting window. The process's day and night
 * setting stays the Karoo's: a ride field reads its theme there (`AndroidThemeSource`), so
 * `UiModeManager.setApplicationNightMode` is never the way.
 */
internal object NightWindow {
    /** The window under the pages, which lie on [page]. By day the theme's own is right already. */
    fun under(activity: Activity, page: Int) =
        activity.window.setBackgroundDrawable(ColorDrawable(page))

    /**
     * The theme of the next start's window: the look of the pages as things are [now]. Light and
     * dark stay what they are until the rider picks again. Automatic turns by itself, and nobody
     * runs at that moment to say so. While the pages can turn and look as the Karoo's ride pages
     * do, it is a theme with both looks, and the system takes the one of the start: a Karoo that
     * turns at dusk then starts Doppio dark, although the last start was light. Else it is the look
     * they wear.
     */
    fun startingTheme(app: AppSettings, now: NightNow): Int {
        val night = NightRule.night(app, now)
        val turns = NightRule.bySun(app) || (now.riding && !NightRule.fixed(app))
        return when {
            turns && night == now.karoo -> R.style.Theme_Doppio_Karoo
            night -> R.style.Theme_Doppio_Night
            else -> Resources.ID_NULL
        }
    }

    /**
     * Says the [theme] of the next start ([startingTheme]), at each start and when it changes.
     *
     * Android 12 keeps it in memory and writes it to disk only along with some other change of a
     * package. So the first start after a reboot may be white, and that start sets it again. The
     * same goes for cleared app data. Before Android 12 the starting window stays the manifest
     * theme's.
     */
    fun starting(activity: Activity, theme: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        activity.splashScreen.setSplashScreenTheme(theme)
    }
}
