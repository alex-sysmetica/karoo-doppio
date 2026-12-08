package com.alex.karoo.doppio.app.ui

import android.content.Context
import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.shell.DebugHooks
import com.alex.karoo.doppio.app.shell.ScreenId

/**
 * A debug build's Debug switches, in a preferences file of their own: never part of the stored
 * settings, never read by a release build.
 */
internal class DebugFirstRun(context: Context) : DebugHooks {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override val rememberFirstRun: Boolean get() = prefs.getBoolean(REMEMBER_FIRST_RUN, false)

    override fun setRememberFirstRun(on: Boolean) {
        prefs.edit().putBoolean(REMEMBER_FIRST_RUN, on).apply()
    }

    /** The build's debug start when it is a setup page after Language: Next goes back there. */
    override val startPage: ScreenId?
        get() = ScreenId.entries.firstOrNull { it.id == BuildConfig.DEBUG_START }
            ?.takeIf { it in MainActivity.SETUP_PAGES && it != ScreenId.LANG }

    private companion object {
        const val FILE = "doppio_debug"
        const val REMEMBER_FIRST_RUN = "rememberFirstRun"
    }
}
