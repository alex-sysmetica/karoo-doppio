package com.alex.karoo.doppio.app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.alex.karoo.doppio.app.shell.DebugHooks

/**
 * A debug build's Debug page. Its switch lives in a preferences file of its own: never part of
 * the stored settings, never read by a release build. Its Timing lab row opens the debug source
 * set's field lab in the mode `timing` (KE-116), by class name, as `src/main` cannot name it. A
 * build without the lab, such as the ride build R0, says so and stays on the page.
 */
internal class DebugTools(private val context: Context) : DebugHooks {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override val rememberFirstRun: Boolean get() = prefs.getBoolean(REMEMBER_FIRST_RUN, false)

    override fun setRememberFirstRun(on: Boolean) {
        prefs.edit().putBoolean(REMEMBER_FIRST_RUN, on).apply()
    }

    override fun startTimingLab() {
        val lab = Intent()
            .setClassName(context, FIELD_LAB)
            .putExtra(EXTRA_MODE, MODE_TIMING)
        if (context !is Activity) lab.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(lab)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No timing lab in this build.", Toast.LENGTH_SHORT).show()
        }
    }

    private companion object {
        const val FILE = "doppio_debug"
        const val REMEMBER_FIRST_RUN = "rememberFirstRun"

        /** The debug source set's `FieldLabActivity`, its extra and its mode. */
        const val FIELD_LAB = "com.alex.karoo.doppio.app.debug.FieldLabActivity"
        const val EXTRA_MODE = "mode"
        const val MODE_TIMING = "timing"
    }
}
