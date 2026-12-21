package com.alex.karoo.doppio.kit

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import timber.log.Timber

/**
 * Nothing to see here: the update card opens this activity, and it passes the tap on. Where to,
 * it tries in turn: the Karoo's page about this app, then the app.
 *
 * The app declares it, exported, for the action [UpdateNames.TAP_ACTION].
 */
class UpdateCardActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val places = listOfNotNull(
            Intent("io.hammerhead.action.APP_INFO").putExtra("packageName", packageName),
            packageManager.getLaunchIntentForPackage(packageName),
        )
        val reached = places.firstOrNull(::leadsTo)
        Timber.i("update card: opened ${reached?.action}")
        finish()
    }

    private fun leadsTo(place: Intent): Boolean = try {
        startActivity(place)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
