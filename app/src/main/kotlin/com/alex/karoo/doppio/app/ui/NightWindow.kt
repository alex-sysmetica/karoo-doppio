package com.alex.karoo.doppio.app.ui

import android.app.Activity
import android.content.res.Resources
import android.graphics.drawable.ColorDrawable
import android.os.Build
import com.alex.karoo.doppio.app.R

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
    /** At the activity's start. By day the theme's own background is right already. */
    fun open(activity: Activity, night: Boolean, page: Int) {
        if (night) activity.window.setBackgroundDrawable(ColorDrawable(page))
        starting(activity, night)
    }

    /** Night mode was turned on or off: the pages lie on [page] now. */
    fun change(activity: Activity, night: Boolean, page: Int) {
        activity.window.setBackgroundDrawable(ColorDrawable(page))
        starting(activity, night)
    }

    /**
     * The look of the next start, said at each start. Android 12 keeps it in memory and writes it
     * to disk only along with some other change of a package. So the first start after a reboot
     * may be white, and that start sets it again. The same goes for cleared app data. Before
     * Android 12 the starting window stays the manifest theme's.
     */
    private fun starting(activity: Activity, night: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val theme = if (night) R.style.Theme_Doppio_Night else Resources.ID_NULL
        activity.splashScreen.setSplashScreenTheme(theme)
    }
}
