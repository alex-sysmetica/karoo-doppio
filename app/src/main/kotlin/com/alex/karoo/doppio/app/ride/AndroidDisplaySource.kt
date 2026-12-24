package com.alex.karoo.doppio.app.ride

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope

/**
 * Whether the display is on, from Android's own sleep: the Karoo's Sleep Display and its power
 * button put the device to sleep, in a ride too. The broadcasts only say when to ask again, so
 * one that comes late leaves no wrong answer, and [DisplayState] gets over one that never comes.
 */
class AndroidDisplaySource private constructor(app: Application, private val state: DisplayState) :
    DisplaySource by state {

    constructor(app: Application, scope: CoroutineScope) : this(app, stateOf(app, scope))

    init {
        // Protected system broadcasts: no permission, and no app can send them.
        app.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) = state.read()
            },
            IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) },
        )
        // After the receiver, so no change falls between the two.
        state.read()
    }
}

private fun stateOf(app: Application, scope: CoroutineScope): DisplayState {
    val power = app.getSystemService(PowerManager::class.java)
    return DisplayState(scope) { power.isInteractive }
}
