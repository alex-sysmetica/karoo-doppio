package com.alex.karoo.doppio.app.ui

import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The queue the previews wait in (KE-163), on a lane and a main thread that run by hand. */
class PlanQueueTest {
    /** Runs what it is given one by one, in order, when it is told to: a lane of one thread. */
    private class ByHand : CoroutineDispatcher() {
        private val tasks = ArrayDeque<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) = tasks.addLast(block)

        fun post(task: () -> Unit) = tasks.addLast(Runnable(task))

        fun runUntil(done: () -> Boolean) {
            while (!done()) tasks.removeFirst().run()
        }

        fun runAll() = runUntil { tasks.isEmpty() }
    }

    private val lane = ByHand()
    private val main = ByHand()
    private val failures = mutableListOf<String?>()
    private val queue = PlanQueue(lane, main) { failures += it.message }

    /** What happened, in order: `plan 1`, `ready 1`, `ride`. */
    private val log = mutableListOf<String>()

    private fun ask(n: Int): Cancellable =
        queue.ask({ n.also { log += "plan $n" } }) { log += "ready $it" }

    private fun runAll() {
        lane.runAll()
        main.runAll()
    }

    @Test
    fun thePreviewsArePlannedAndAnsweredInTheirOrder() {
        (1..3).forEach(::ask)
        assertEquals(emptyList<String>(), log)
        runAll()
        assertEquals((1..3).map { "plan $it" } + (1..3).map { "ready $it" }, log)
    }

    /** Fourteen previews wait and the second is planned when a ride's frame comes to the lane. */
    @Test
    fun aRideFrameWaitsForOnePreviewAtMost() {
        (1..14).forEach(::ask)
        lane.runUntil { "plan 1" in log }
        lane.post { log += "ride" }
        lane.runAll()
        assertTrue("$log", log.indexOf("ride") <= log.indexOf("plan 2") + 1)
        assertEquals(15, log.size)
    }

    /** The answers wait for a busy main thread, the plans do not. */
    @Test
    fun aBusyMainThreadHoldsBackNoPlan() {
        (1..3).forEach(::ask)
        lane.runAll()
        assertEquals((1..3).map { "plan $it" }, log)
    }

    @Test
    fun aDroppedPreviewIsNeitherPlannedNorAnswered() {
        ask(1)
        ask(2).cancel()
        ask(3)
        runAll()
        assertEquals(listOf("plan 1", "plan 3", "ready 1", "ready 3"), log)
    }

    @Test
    fun aPreviewDroppedAfterItsPlanIsNotAnswered() {
        val first = ask(1)
        lane.runAll()
        first.cancel()
        main.runAll()
        assertEquals(listOf("plan 1"), log)
    }

    /** The plan and its safe plan both throw: one line, no answer, and the next one is planned. */
    @Test
    fun aPlanThatCannotBeMadeEndsNothing() {
        val unsafe: (String) -> String = { error("no fit") }
        val broken: (String) -> String = { error("no safe plan") }
        queue.ask({ SafePreview.plan("spec", unsafe, broken) {} }) { log += "ready $it" }
        ask(2)
        runAll()
        assertEquals(listOf("no safe plan"), failures)
        assertEquals(listOf("plan 2", "ready 2"), log)
    }

    @Test
    fun anAnswerThatThrowsEndsNothing() {
        queue.ask({ 1 }) { error("a view failed") }
        ask(2)
        runAll()
        assertEquals(listOf("a view failed"), failures)
        assertEquals(listOf("plan 2", "ready 2"), log)
    }

    @Test
    fun afterCloseNothingIsPlannedOrAnswered() {
        ask(1)
        lane.runAll()
        ask(2)
        queue.close()
        ask(3)
        runAll()
        assertEquals(listOf("plan 1"), log)
        assertEquals(emptyList<String>(), failures)
    }
}
