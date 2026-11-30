package com.alex.karoo.doppio.app.store

import com.alex.karoo.doppio.app.core.store.KeyValue

/**
 * [KeyValue] over a map, in the place of a preferences file. [write] applies all its changes at
 * once. Any thread.
 */
class MemoryKeyValue(vararg entries: Pair<String, Any>) : KeyValue {
    private var stored: Map<String, Any> = entries.toMap()
    private val written = mutableListOf<Map<String, Any?>>()

    /** What the file holds now. */
    val values: Map<String, Any> @Synchronized get() = stored

    /** The changes of every [write] so far, the oldest first. */
    val writes: List<Map<String, Any?>> @Synchronized get() = written.toList()

    override fun string(key: String): String? = values[key] as? String

    override fun int(key: String): Int? = values[key] as? Int

    override fun keys(): Set<String> = values.keys

    @Synchronized
    override fun write(changes: Map<String, Any?>) {
        val next = LinkedHashMap(stored)
        for ((key, value) in changes) {
            require(value == null || value is String || value is Int) { "$key: $value" }
            if (value == null) next.remove(key) else next[key] = value
        }
        stored = next
        written += changes.toMap()
    }
}
