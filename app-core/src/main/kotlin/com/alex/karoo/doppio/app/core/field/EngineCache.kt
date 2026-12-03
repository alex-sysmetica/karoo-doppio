package com.alex.karoo.doppio.app.core.field

/**
 * The key of one entry of [EngineCache], and the type of its value.
 *
 * A key is a data class of the fields of the question, never a text. [metricsId] is
 * `FieldMetrics.id`, so two metrics never share an entry. A layout file declares its own keys
 * beside the code that asks.
 */
internal interface CacheKey<V : Any> {
    val metricsId: String
}

/**
 * One cache for everything the engine measures or decides once. Not thread-safe: it belongs to
 * one [FieldEngine], whose calls never overlap.
 *
 * Two kinds of entries:
 *
 * - A [FitKey] holds the shape of the texts, and in one style a live text. A long ride makes
 *   many of them, so only the [maxFits] used last are kept.
 * - Every other key is made of characters, sizes, cells and settings: a small set that stays.
 *   The one main size of a cell is among them. It is expensive, and a hit on a fit does not read
 *   it, so it must not age out.
 */
internal class EngineCache(private val maxFits: Int = MAX_FITS) {
    private val kept = HashMap<CacheKey<*>, Any>()
    private val fits = object : LinkedHashMap<CacheKey<*>, Any>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CacheKey<*>, Any>) =
            size > maxFits
    }

    /**
     * The value of [key], made by [make] the first time. [make] may ask the cache itself. What
     * throws is not kept.
     */
    fun <V : Any> of(key: CacheKey<V>, make: () -> V): V {
        val map: MutableMap<CacheKey<*>, Any> = if (key is FitKey<*>) fits else kept
        @Suppress("UNCHECKED_CAST")
        map[key]?.let { return it as V }
        return make().also { map[key] = it }
    }

    private companion object {
        const val MAX_FITS = 512
    }
}
