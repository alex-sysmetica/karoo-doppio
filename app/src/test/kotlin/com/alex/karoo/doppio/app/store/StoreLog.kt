package com.alex.karoo.doppio.app.store

import org.junit.rules.ExternalResource
import timber.log.Timber

/** Catches the lines the stores write through Timber, as `<level letter> <message>`. */
class StoreLog : ExternalResource() {
    private val caught = mutableListOf<String>()

    val lines: List<String> @Synchronized get() = caught.toList()

    @Synchronized
    fun clear() = caught.clear()

    @Synchronized
    private fun add(line: String) {
        caught += line
    }

    override fun before() = Timber.plant(
        object : Timber.Tree() {
            override fun log(priority: Int, tag: String?, message: String, t: Throwable?) =
                add((if (priority == WARN) "W" else "$priority") + " " + message)
        },
    )

    override fun after() = Timber.uprootAll()

    private companion object {
        /** The platform's number for the warning level, which Timber hands on. */
        const val WARN = 5
    }
}
