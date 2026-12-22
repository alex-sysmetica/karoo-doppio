package com.alex.karoo.doppio.app.values

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.alex.karoo.doppio.app.core.values.derived.BootTime

/**
 * The time since the device started, with Android's count of its starts to tell them apart. A
 * device without that count gives `null`: its starts cannot be told apart.
 */
class BootClock(context: Context) : () -> BootTime? {
    private val boot: Long? by lazy {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
            .takeIf { it > 0 }?.toLong()
    }

    override fun invoke(): BootTime? = boot?.let { BootTime(it, SystemClock.elapsedRealtime()) }
}
