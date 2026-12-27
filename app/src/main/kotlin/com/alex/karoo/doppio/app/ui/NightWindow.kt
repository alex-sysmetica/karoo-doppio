package com.alex.karoo.doppio.app.ui

import android.app.Activity
import android.content.res.Resources
import android.graphics.drawable.ColorDrawable
import android.os.Build
import com.alex.karoo.doppio.app.R
import com.alex.karoo.doppio.app.core.model.NightMode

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
     * The look of the next start, said at each start and when the rider picks another [mode]. With
     * the Karoo it is a theme that has both looks: the system takes the one of that moment, so the
     * first start after dusk is dark although the last one was light.
     *
     * Android 12 keeps it in memory and writes it to disk only along with some other change of a
     * package. So the first start after a reboot may be white, and that start sets it again. The
     * same goes for cleared app data. Before Android 12 the starting window stays the manifest
     * theme's.
     */
    fun starting(activity: Activity, mode: NightMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val theme = when (mode) {
            NightMode.OFF -> Resources.ID_NULL
            NightMode.ON -> R.style.Theme_Doppio_Night
            NightMode.KAROO -> R.style.Theme_Doppio_Karoo
        }
        activity.splashScreen.setSplashScreenTheme(theme)
    }
}
