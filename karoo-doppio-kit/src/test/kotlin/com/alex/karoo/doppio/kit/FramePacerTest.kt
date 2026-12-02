/*
 * Adapted from karoo-common 1.9.1 (FieldPacer.kt and FieldPacerTest.kt),
 * from karoo-mountaineer at commit c94ae56.
 * Copyright (c) 2026 Dubadai. MIT License, see karoo-doppio-kit/LICENSE.
 * What changed in this fork: see karoo-doppio-kit/FORK.md.
 */
package com.alex.karoo.doppio.kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FramePacerTest {
    private val gapMs = 920L
    private val idleMs = 5_000L
    private val lagMs = 1_000L

    private fun pacer(secondLagMs: Long = lagMs) = FramePacer(gapMs, idleMs, secondLagMs)

    // The two cases of the reference's nextMs, with its numbers.

    @Test fun `a change waiting gets the rest of the gap`() {
        val pacer = pacer()
        pacer.onAttempt(10_000)
        assertEquals(Decision.WaitMs(620), pacer.decide(10_300, Dirty.MAIN))
    }

    @Test fun `nothing changed gets the rest of the idle time`() {
        val pacer = pacer()
        pacer.onAttempt(10_000)
        assertEquals(Decision.WaitMs(4_700), pacer.decide(10_300, Dirty.NONE))
    }

    // New in the fork.

    @Test fun `sleep comes only with NONE before any attempt`() {
        val pacer = pacer()
        assertEquals(Decision.Sleep, pacer.decide(0, Dirty.NONE))
        assertEquals(Decision.SendNow, pacer.decide(0, Dirty.MAIN))
        assertEquals(Decision.SendNow, pacer.decide(0, Dirty.HARD))
        assertEquals(Decision.WaitMs(lagMs), pacer.decide(0, Dirty.SECOND_ONLY))
        pacer.onAttempt(0)
        assertEquals(Decision.WaitMs(idleMs), pacer.decide(0, Dirty.NONE))
    }

    @Test fun `MAIN and HARD send once the gate is open`() {
        for (dirty in listOf(Dirty.MAIN, Dirty.HARD)) {
            val pacer = pacer()
            pacer.onAttempt(1_000)
            assertEquals(Decision.WaitMs(gapMs), pacer.decide(1_000, dirty))
            assertEquals(Decision.WaitMs(1), pacer.decide(1_919, dirty))
            assertEquals(Decision.SendNow, pacer.decide(1_920, dirty))
            assertEquals(Decision.SendNow, pacer.decide(4_000, dirty))
        }
    }

    @Test fun `MAIN and HARD get the same answer`() {
        val main = pacer()
        val hard = pacer()
        main.onAttempt(500)
        hard.onAttempt(500)
        for (now in listOf(500L, 900L, 1_419L, 1_420L, 9_000L)) {
            assertEquals(main.decide(now, Dirty.MAIN), hard.decide(now, Dirty.HARD))
        }
    }

    @Test fun `SECOND_ONLY waits for its lag from its first call`() {
        val pacer = pacer()
        pacer.onAttempt(0)
        assertEquals(Decision.WaitMs(1_000), pacer.decide(100, Dirty.SECOND_ONLY))
        assertEquals(Decision.WaitMs(600), pacer.decide(500, Dirty.SECOND_ONLY))
        assertEquals(Decision.WaitMs(1), pacer.decide(1_099, Dirty.SECOND_ONLY))
        assertEquals(Decision.SendNow, pacer.decide(1_100, Dirty.SECOND_ONLY))
    }

    @Test fun `SECOND_ONLY never sends before the gate opens`() {
        val pacer = pacer(secondLagMs = 300)
        pacer.onAttempt(0)
        assertEquals(Decision.WaitMs(820), pacer.decide(100, Dirty.SECOND_ONLY))
        assertEquals(Decision.WaitMs(1), pacer.decide(919, Dirty.SECOND_ONLY))
        assertEquals(Decision.SendNow, pacer.decide(920, Dirty.SECOND_ONLY))
    }

    @Test fun `a main change sends SECOND_ONLY along at the gate`() {
        val pacer = pacer()
        pacer.onAttempt(0)
        assertEquals(Decision.WaitMs(1_000), pacer.decide(100, Dirty.SECOND_ONLY))
        assertEquals(Decision.SendNow, pacer.decide(950, Dirty.MAIN))
    }

    @Test fun `an attempt starts the SECOND_ONLY lag again`() {
        val pacer = pacer()
        pacer.onAttempt(0)
        assertEquals(Decision.WaitMs(1_000), pacer.decide(100, Dirty.SECOND_ONLY))
        assertEquals(Decision.SendNow, pacer.decide(1_100, Dirty.SECOND_ONLY))
        pacer.onAttempt(1_100)
        assertEquals(Decision.WaitMs(1_000), pacer.decide(1_200, Dirty.SECOND_ONLY))
        assertEquals(Decision.SendNow, pacer.decide(2_200, Dirty.SECOND_ONLY))
    }

    @Test fun `NONE resends at the last attempt plus the idle time`() {
        val pacer = pacer()
        pacer.onAttempt(1_000)
        assertEquals(Decision.WaitMs(1), pacer.decide(5_999, Dirty.NONE))
        assertEquals(Decision.SendNow, pacer.decide(6_000, Dirty.NONE))
        pacer.onAttempt(6_000)
        assertEquals(Decision.WaitMs(idleMs), pacer.decide(6_000, Dirty.NONE))
    }

    /** The caller's order: [FramePacer.onAttempt] right before the binder call, as the SDK. */
    private fun send(pacer: FramePacer, nowMs: Long, binderCall: () -> Unit): Result<Unit> {
        pacer.onAttempt(nowMs)
        return runCatching(binderCall)
    }

    @Test fun `an attempt counts also when the send then fails`() {
        val failed = pacer()
        val sent = pacer()
        assertEquals(Decision.SendNow, failed.decide(0, Dirty.HARD))
        assertTrue(send(failed, 0) { error("the binder call failed") }.isFailure)
        assertTrue(send(sent, 0) {}.isSuccess)
        // The gate is closed from the attempt, as the SDK's own stamp is, whatever the send did.
        for (dirty in Dirty.entries) {
            assertEquals(sent.decide(100, dirty), failed.decide(100, dirty))
        }
        assertEquals(Decision.WaitMs(820), failed.decide(100, Dirty.HARD))
        assertEquals(Decision.WaitMs(4_900), failed.decide(100, Dirty.NONE))
    }
}
