package com.alex.karoo.doppio.app.ui

import java.util.concurrent.Executor

/**
 * The pages of the Home ride's cities, countries and places that take turns: each is opened on
 * [loader] before the ride comes to it and let go behind it, so one or two are in memory at a time.
 *
 * A page that is late, or does not open, is `null`: its pieces are not drawn, and the ride goes on
 * without them. One that did not open is not tried again until the ride has left it.
 *
 * [want] and [page] on the main thread only.
 *
 * @param load opens the page of a pack; `null` or a throw when it does not open.
 * @param release what to do with a page that is let go, on the main thread or the loader.
 */
internal class HomePacks<T : Any>(
    private val names: List<String>,
    private val loader: Executor,
    private val load: (String) -> T?,
    private val release: (T) -> Unit = {},
    private val failed: (String, Throwable?) -> Unit = { _, _ -> },
) {
    /** One pack: written by the loader and the main thread, so under its own lock. */
    private inner class Slot(val name: String) {
        var wanted = false

        @Volatile
        var page: T? = null

        fun ask() {
            wanted = true
            loader.execute {
                if (!synchronized(this) { wanted && page == null }) return@execute
                val opened = opened(name)
                val late = synchronized(this) {
                    val keep = wanted && page == null
                    if (keep) page = opened
                    !keep
                }
                if (late && opened != null) release(opened)
            }
        }

        fun letGo() {
            val old = synchronized(this) {
                wanted = false
                page.also { page = null }
            }
            if (old != null) release(old)
        }
    }

    private val slots = names.map { Slot(it) }

    private fun opened(name: String): T? = try {
        load(name).also { if (it == null) failed(name, null) }
    } catch (e: Exception) {
        failed(name, e)
        null
    } catch (e: OutOfMemoryError) {
        failed(name, e)
        null
    }

    /** Opens the packs of [ids] that are not open yet and lets go of every other. */
    fun want(ids: Set<String>) {
        // Let go first: what goes and what comes need not both be in memory.
        for (s in slots) if (s.wanted && s.name !in ids) s.letGo()
        for (s in slots) if (!s.wanted && s.name in ids) s.ask()
    }

    /** The open page of the pack [index] of [names]; `null` while it is not open. */
    fun page(index: Int): T? = slots[index].page
}
