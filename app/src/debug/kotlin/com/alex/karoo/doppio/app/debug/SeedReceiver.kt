package com.alex.karoo.doppio.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.DoppioApp
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.store.ConfigStore

/**
 * Writes one Blend by `adb`, so a debug build gets its fields without the app UI:
 *
 * ```
 * APP=com.alex.karoo.doppio.dev
 * adb shell am broadcast -n $APP/com.alex.karoo.doppio.app.debug.SeedReceiver \
 *   -a com.alex.karoo.doppio.debug.SEED --ei slot 1 --es main SPEED --es second AVERAGE_SPEED
 * ```
 *
 * `slot` from 1; no `second`: a single shot; no `main`: the Blend is cleared. It replaces the
 * stored record without asking.
 */
class SeedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val graph = (context.applicationContext as DoppioApp).graph
        val slot = intent.getIntExtra(EXTRA_SLOT, 0)
        val main = intent.getStringExtra(EXTRA_MAIN)
        val second = intent.getStringExtra(EXTRA_SECOND)
        if (!Seed.write(graph.config, slot, main, second)) {
            graph.log.w("seed.bad slot=$slot")
        }
    }

    private companion object {
        const val ACTION = "com.alex.karoo.doppio.debug.SEED"
        const val EXTRA_SLOT = "slot"
        const val EXTRA_MAIN = "main"
        const val EXTRA_SECOND = "second"
    }
}

/** The seeding, with no `Context`. */
internal object Seed {
    /**
     * Writes Blend [slot]: [main] and [second] as given, `null` [second] a single shot, `null`
     * [main] cleared. A value id the catalogue does not know is kept as given. Returns `false`
     * for a slot that does not exist.
     */
    fun write(config: ConfigStore, slot: Int, main: String?, second: String?): Boolean {
        if (slot !in 1..BuildConfig.FIELD_COUNT) return false
        config.edit {
            field(Slot(slot)) {
                if (main == null) {
                    FieldConfig()
                } else {
                    it.copy(main = ValueId(main), second = second?.let(::ValueId))
                }
            }
        }
        return true
    }
}
