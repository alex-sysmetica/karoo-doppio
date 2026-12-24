package com.alex.karoo.doppio.app.ride

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.format.DateFormat
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The Karoo's language and clock setting as this process sees them. [system] is the language tag
 * of the first locale of the configuration of [app], which tells each change. [clock24h] reads
 * the 12/24 h setting again on each call, and [zone] the process's time zone, which Android
 * resets in every process when the Karoo's zone changes. Android sends no configuration change
 * for either: [timeChanges] counts the broadcasts of a new zone and the writes of the setting.
 */
class AndroidLocaleSource(private val app: Application) : LocaleSource {
    private val state = MutableStateFlow(tagOf(app.resources.configuration))
    private val changes = MutableStateFlow(0)

    override val system: StateFlow<String> = state.asStateFlow()

    override val timeChanges: StateFlow<Int> = changes.asStateFlow()

    init {
        app.registerComponentCallbacks(
            object : ComponentCallbacks {
                override fun onConfigurationChanged(newConfig: Configuration) {
                    state.value = tagOf(newConfig)
                }

                @Deprecated("Superseded by onTrimMemory; nothing to free here.")
                override fun onLowMemory() = Unit
            },
        )
        // A protected system broadcast: no permission, and no app can send it.
        app.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    changes.update { it + 1 }
                }
            },
            IntentFilter(Intent.ACTION_TIMEZONE_CHANGED),
        )
        // The setting itself: the Karoo writes it and sends no broadcast.
        app.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.TIME_12_24),
            false,
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    changes.update { it + 1 }
                }
            },
        )
    }

    override fun clock24h(): Boolean = DateFormat.is24HourFormat(app)

    override fun zone(): ZoneId = ZoneId.systemDefault()
}

/** The first locale of [config]; the process's default when the list is empty. */
private fun tagOf(config: Configuration): String =
    (config.locales.get(0) ?: Locale.getDefault()).toLanguageTag()
