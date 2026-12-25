package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.store.KeyValue

/**
 * The cities the Home ride has shown, the last [KEPT] of them, so a new ride begins with one the
 * rider has not just seen. A ride is short, often one city long: without this the same few would
 * come again and again. Kept over [kv]; an unreadable list counts as none.
 */
class HomeCities(private val kv: KeyValue) {
    /** Oldest first. */
    fun seen(): List<String> =
        kv.string(KEY)?.split(',')?.filter { it.isNotEmpty() }?.takeLast(KEPT) ?: emptyList()

    /** The ride has reached [city]. */
    fun add(city: String) {
        val was = seen()
        if (was.lastOrNull() == city) return
        kv.write(mapOf(KEY to (was - city + city).takeLast(KEPT).joinToString(",")))
    }

    companion object {
        /** The file these are kept in. */
        const val FILE = "home_ride"
        private const val KEY = "cities"

        /** Fewer than the 20 cities there are: some are always new. */
        const val KEPT = 15
    }
}
