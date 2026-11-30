package com.alex.karoo.doppio.app.store

import android.content.SharedPreferences
import androidx.core.content.edit
import com.alex.karoo.doppio.app.core.store.KeyValue

/**
 * [KeyValue] over one [SharedPreferences] file. A key that holds the other type reads as absent.
 * A write is one edit, applied: in memory at once and on disk later, so it never blocks the
 * caller.
 */
class PrefsKeyValue(private val prefs: SharedPreferences) : KeyValue {
    override fun string(key: String): String? = typed { prefs.getString(key, null) }

    override fun int(key: String): Int? =
        typed { if (prefs.contains(key)) prefs.getInt(key, 0) else null }

    override fun keys(): Set<String> = prefs.all.keys.toSet()

    override fun write(changes: Map<String, Any?>) = prefs.edit {
        for ((key, value) in changes) {
            when (value) {
                null -> remove(key)
                is String -> putString(key, value)
                is Int -> putInt(key, value)
                else -> throw IllegalArgumentException("$key: neither a String nor an Int")
            }
        }
    }

    private inline fun <T> typed(read: () -> T?): T? =
        try {
            read()
        } catch (_: ClassCastException) {
            null
        }
}
