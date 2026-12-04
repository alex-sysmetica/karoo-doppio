package com.alex.karoo.doppio.app.ride

import android.app.Application
import android.content.ComponentCallbacks
import android.content.res.Configuration
import android.text.format.DateFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The Karoo's language and clock setting as this process sees them. [system] is the language tag
 * of the first locale of the configuration of [app], which tells each change. [clock24h] reads
 * the 12/24 h setting again on each call.
 */
class AndroidLocaleSource(private val app: Application) : LocaleSource {
    private val state = MutableStateFlow(tagOf(app.resources.configuration))

    override val system: StateFlow<String> = state.asStateFlow()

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
    }

    override fun clock24h(): Boolean = DateFormat.is24HourFormat(app)
}

private fun tagOf(config: Configuration): String = config.locales[0].toLanguageTag()
