/*
 * Adapted from karoo-common 1.9.1 (FieldPacer.kt and FieldPacerTest.kt),
 * from karoo-mountaineer at commit c94ae56.
 * Copyright (c) 2026 Dubadai. MIT License, see karoo-doppio-kit/LICENSE.
 * What changed in this fork: see karoo-doppio-kit/FORK.md.
 */
package com.alex.karoo.doppio.kit

/**
 * When to send the next frame of one view. A pure decision: it holds no flow, no clock and no
 * default number. The caller passes the time and the three numbers.
 *
 * The SDK drops an `updateView` that comes less than its gate after the last accepted one; it
 * does not queue it. Its stamp is taken before the binder call, so a send that fails still uses
 * up the window. So the caller calls [onAttempt] right before each binder call, also when the
 * send then fails, and asks [decide] before each send. One pacer per view, one caller per pacer.
 *
 * - [minGapMs]: never two attempts closer than this. The gate opens [minGapMs] after the last
 *   [onAttempt].
 * - [idleMs]: with nothing changed, send again this long after the last attempt, to repair a
 *   frame that was dropped on the way.
 * - [secondLagMs]: a change of the second value alone waits at most this long for the next main
 *   frame.
 *
 * `nowMs` is the same clock in every call, one that never steps back (`elapsedRealtime`).
 */
class FramePacer(val minGapMs: Long, val idleMs: Long, val secondLagMs: Long) {
    private var lastAttemptMs: Long? = null
    private var secondSinceMs: Long? = null

    /** A send is about to be tried at [nowMs]: the gate closes, the second value's wait ends. */
    fun onAttempt(nowMs: Long) {
        lastAttemptMs = nowMs
        secondSinceMs = null
    }

    /**
     * What to do at [nowMs], given what changed since the last frame ([dirty]).
     *
     * - [Dirty.HARD], [Dirty.MAIN]: send once the gate is open.
     * - [Dirty.SECOND_ONLY]: send at the later of the gate opening and the first such call since
     *   the last attempt plus [secondLagMs], so it rides along with the next main frame.
     * - [Dirty.NONE]: [Decision.Sleep] before any attempt; after one, send at the last attempt
     *   plus [idleMs].
     */
    fun decide(nowMs: Long, dirty: Dirty): Decision {
        val last = lastAttemptMs
        val gateOpenMs = last?.plus(minGapMs)
        return when (dirty) {
            Dirty.HARD, Dirty.MAIN -> at(nowMs, gateOpenMs ?: nowMs)
            Dirty.SECOND_ONLY -> {
                val since = secondSinceMs ?: nowMs.also { secondSinceMs = it }
                val lagEndMs = since + secondLagMs
                at(nowMs, if (gateOpenMs == null) lagEndMs else maxOf(gateOpenMs, lagEndMs))
            }
            Dirty.NONE -> if (last == null) Decision.Sleep else at(nowMs, last + idleMs)
        }
    }

    private fun at(nowMs: Long, dueMs: Long): Decision =
        if (nowMs >= dueMs) Decision.SendNow else Decision.WaitMs(dueMs - nowMs)
}

/**
 * What changed since the last frame. `HARD`: the record, style, app settings, theme, locale,
 * visibility or profile changed, or a reading of the main or second value changed kind. `MAIN`:
 * the main value's live text changed. `SECOND_ONLY`: only the second value's live text changed.
 * `NONE`: nothing changed. `MAIN` and `HARD` get the same answer today; both stay so they can be
 * tuned apart.
 */
enum class Dirty { NONE, SECOND_ONLY, MAIN, HARD }

/**
 * The answer of [FramePacer.decide]. After [SendNow] the caller sends its latest frame, never the
 * one that woke it.
 */
sealed interface Decision {
    /** Send now. */
    data object SendNow : Decision

    /** Ask again in [ms] milliseconds, or sooner when something changes. */
    data class WaitMs(val ms: Long) : Decision

    /** Nothing to send until something changes: no frame has been tried yet. */
    data object Sleep : Decision
}
