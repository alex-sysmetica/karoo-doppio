package com.alex.karoo.doppio.ui.android

import java.util.concurrent.Executor

/**
 * Opens the stages of moving pictures on [loader] and keeps the last one asked for, so the parts
 * of one picture are in memory at a time. A picture asked for again while it is opening is not
 * opened a second time: everyone who asked gets the same stage. A picture is known by a [K]: what
 * it shows and the look it shows it in. Main thread only; [main] runs work there.
 */
internal class StageKeeper<K : Any>(private val loader: Executor, private val main: Executor) {
    private var kept: Kept<K>? = null

    /** The picture asked for last: the one to keep. */
    private var wanted: K? = null

    /** The pictures that are opening, each with those who wait for it. */
    private val opening = HashMap<K, MutableList<(MotionStage?) -> Unit>>()

    /**
     * Hands the stage of [picture] to [ready]: at once when it is kept and not [stale], else when
     * [load] has made it on the loader, after [restart] here. `null` when it could not be made.
     * That is not remembered, so the next one who asks has it tried again: memory that was short
     * once is no reason to stand still for good.
     */
    fun open(
        picture: K,
        stale: Boolean,
        restart: () -> Unit,
        load: () -> MotionStage?,
        ready: (MotionStage?) -> Unit,
    ) {
        wanted = picture
        kept?.takeIf { it.picture == picture && !stale }?.let { return ready(it.stage) }
        opening[picture]?.let {
            it += ready
            return
        }
        // Let the kept stage go first: it is not held beside this one while it opens (a view still
        // drawing it keeps it until ready hands over the new one).
        kept = null
        restart()
        val waiting = mutableListOf(ready)
        opening[picture] = waiting
        loader.execute {
            val stage = load()
            main.execute {
                opening.remove(picture)
                if (wanted == picture) kept = stage?.let { Kept(picture, it) }
                waiting.forEach { it(stage) }
            }
        }
    }

    private class Kept<K>(val picture: K, val stage: MotionStage)
}
