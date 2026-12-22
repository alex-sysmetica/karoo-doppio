package com.alex.karoo.doppio.app.ride

/**
 * Keeps what [make] made for the last key, and asks it again only for another key. For one
 * thread, or one lane, at a time.
 */
internal class LastMade<K : Any, V : Any>(private val make: (K) -> V) {
    private var last: Pair<K, V>? = null

    fun of(key: K): V {
        last?.let { (lastKey, made) -> if (lastKey == key) return made }
        return make(key).also { last = key to it }
    }
}
