package com.alex.karoo.doppio.app.core.field

/**
 * A map from [Long] keys, by open addressing: a lookup boxes nothing. For the field engine's
 * searches, which look up packed states thousands of times. Not thread-safe.
 */
internal class LongMap<V : Any> {
    private var keys = LongArray(INITIAL)
    private var values = arrayOfNulls<Any>(INITIAL)
    private var count = 0

    operator fun get(key: Long): V? {
        val mask = keys.size - 1
        var i = slot(key, mask)
        while (true) {
            val value = values[i] ?: return null
            @Suppress("UNCHECKED_CAST")
            if (keys[i] == key) return value as V
            i = (i + 1) and mask
        }
    }

    operator fun set(key: Long, value: V) {
        if ((count + 1) * 2 > keys.size) grow()
        put(key, value)
    }

    private fun put(key: Long, value: Any) {
        val mask = keys.size - 1
        var i = slot(key, mask)
        while (values[i] != null && keys[i] != key) i = (i + 1) and mask
        if (values[i] == null) count++
        keys[i] = key
        values[i] = value
    }

    private fun grow() {
        val oldKeys = keys
        val oldValues = values
        keys = LongArray(oldKeys.size * 2)
        values = arrayOfNulls(oldKeys.size * 2)
        count = 0
        for (i in oldKeys.indices) oldValues[i]?.let { put(oldKeys[i], it) }
    }

    private companion object {
        const val INITIAL = 64

        /** A spread of [key]'s bits over the table. */
        fun slot(key: Long, mask: Int): Int =
            ((key * -7046029254386353131L) ushr 40).toInt() and mask
    }
}
