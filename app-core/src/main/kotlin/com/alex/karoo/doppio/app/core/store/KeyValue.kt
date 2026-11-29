package com.alex.karoo.doppio.app.core.store

/**
 * The storage seam: `:app-core` reaches the platform's key-value store only through it.
 *
 * [string] and [int] never throw: a key that holds the other type answers `null`, as an absent
 * key does. [write] applies all its changes together; each value is a String or an Int, and
 * `null` removes the key.
 */
interface KeyValue {
    fun string(key: String): String?
    fun int(key: String): Int?
    fun keys(): Set<String>
    fun write(changes: Map<String, Any?>)
}
