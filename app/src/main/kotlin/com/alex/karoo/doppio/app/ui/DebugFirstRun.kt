package com.alex.karoo.doppio.app.ui

import android.content.Context
import com.alex.karoo.doppio.app.shell.DebugHooks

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

    private companion object {
        const val FILE = "doppio_debug"
        const val REMEMBER_FIRST_RUN = "rememberFirstRun"
    }
}
