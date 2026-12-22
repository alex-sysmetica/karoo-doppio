package com.alex.karoo.doppio.app.ui

import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * The previews waiting to be planned, first come, first served (KE-163). They wait here and not on
 * [lane], which the ride's fields plan on too: one worker takes them one by one and gives the lane
 * free before each, so a ride's frame waits for one preview at most, however many are asked for.
 *
 * The answers come in [answers], the main thread in the app. A plan that throws, and an answer
 * that does, goes to [failed]: the asker hears nothing, the next plan runs, and the process, which
 * hosts the ride's fields too, goes on.
 *
 * Plain Kotlin, so a JVM test reaches it.
 */
internal class PlanQueue(
    private val lane: CoroutineDispatcher,
    answers: CoroutineContext,
    private val failed: (Throwable) -> Unit,
) {
    private class Asked<T>(val plan: () -> T, val onReady: (T) -> Unit) : Cancellable {
        @Volatile
        var dropped = false

        override fun cancel() {
            dropped = true
        }
    }

    private val waiting = Channel<Asked<*>>(Channel.UNLIMITED)
    private val scope = CoroutineScope(
        SupervisorJob() + answers + CoroutineExceptionHandler { _, e -> failed(e) },
    )

    init {
        scope.launch(lane) {
            for (asked in waiting) {
                if (asked.dropped) continue
                // Whatever waits on the lane goes first: the ride's frames.
                yield()
                if (!asked.dropped) serve(asked)
            }
        }
    }

    /**
     * Runs [plan] on the lane when its turn comes and gives what it made to [onReady]. A cancelled
     * one is never answered, and not planned either unless its turn has come. After [close]
     * nothing is.
     */
    fun <T> ask(plan: () -> T, onReady: (T) -> Unit): Cancellable =
        Asked(plan, onReady).also { waiting.trySend(it) }

    /** Nothing is planned or answered any more. */
    fun close() {
        waiting.close()
        scope.cancel()
    }

    private fun <T> serve(asked: Asked<T>) {
        val made = try {
            asked.plan()
        } catch (e: Throwable) {
            // An error too: the worker serves every preview after this one.
            failed(e)
            return
        }
        // Not waited for: a busy main thread holds back no plan.
        scope.launch { if (!asked.dropped) asked.onReady(made) }
    }
}
