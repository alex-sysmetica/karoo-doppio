package com.alex.karoo.doppio.app.ride

import android.app.Application
import android.content.ComponentCallbacks
import android.content.res.Configuration
import com.alex.karoo.doppio.app.core.field.Theme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Light or dark for the ride field, from the night bit of the process's `uiMode`: the Karoo sets
 * Android's night mode by its In-Ride Appearance. [app] tells each change of the configuration,
 * and [reread] reads it again at each frame, which also catches a change that was not told.
 */
class AndroidThemeSource(private val app: Application) : ThemeSource {
    private val state = MutableStateFlow(themeOf(app.resources.configuration))

    override val theme: StateFlow<Theme> = state.asStateFlow()

    init {
        app.registerComponentCallbacks(
            object : ComponentCallbacks {
                override fun onConfigurationChanged(newConfig: Configuration) {
                    state.value = themeOf(newConfig)
                }

                @Deprecated("Superseded by onTrimMemory; nothing to free here.")
                override fun onLowMemory() = Unit
            },
        )
    }

    override fun reread(): Theme = themeOf(app.resources.configuration).also { state.value = it }
}

private fun themeOf(config: Configuration): Theme =
    if (config.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES) {
        Theme.DARK
    } else {
        Theme.LIGHT
    }
