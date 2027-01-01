package com.alex.karoo.doppio.kit

/** What differs between the frame a view shows and the one it could show now. */
enum class Change {
    /** Nothing. */
    NOTHING,

    /** The second value and nothing else. */
    SECOND_VALUE,

    /**
     * The second value and nothing else, at the moment the main one comes too when it changes
     * ([PairRhythm]). The next main value is a whole beat away.
     */
    SECOND_IN_STEP,

    /** The main value, with or without the second. */
    MAIN_VALUE,

    /** More than a value: the look, the setup, whether there is a value at all. */
    LOOK,
}

/** What a view does next. */
sealed interface NextSend {
    /** Send the latest frame now. */
    data object Now : NextSend

    /** Nothing before [ms] have passed, always 1 or more. A change meanwhile: ask again. */
    data class After(val ms: Long) : NextSend

    /** Nothing is due at any time: wait for a change. */
    data object OnChange : NextSend
}

/**
 * When one view sends its frames. It holds times only: the caller tells it each change and each
 * send, and does the waiting. Times are in ms, on a clock that never steps back.
 *
 * - Two sends are never closer than [gapMs]: the Karoo drops the later one.
 * - A frame that stands for [idleMs] is sent again, which repairs one the Karoo dropped.
 * - A second value that changes alone waits up to [secondWaitMs] for the main value to change
 *   too, so one frame carries both.
 * - In step with the main value ([PairRhythm]) it goes at once, as the next main value is a whole
 *   beat away. If the gap does not let it, it goes with that one: the frame would come right before
 *   it and hold it back. Should none come, it goes [secondWaitMs] after the gap.
 *
 * Not for several threads at once: each view has its own.
 */
class SendRhythm(
    private val gapMs: Long,
    private val idleMs: Long,
    private val secondWaitMs: Long,
) {
    /** The last send. `null`: none yet. */
    private var sentAt: Long? = null

    /** Since when the second value alone is out of date. `null`: it is not. */
    private var secondSince: Long? = null

    /** What to do at [now], with [change] between the shown frame and the latest one. */
    fun next(now: Long, change: Change): NextSend {
        secondSince = if (change == Change.SECOND_VALUE) secondSince ?: now else null
        val sent = sentAt
            ?: return if (change == Change.NOTHING) NextSend.OnChange else NextSend.Now
        val due = when (change) {
            Change.NOTHING -> sent + idleMs
            Change.SECOND_VALUE -> (secondSince ?: now) + secondWaitMs
            Change.SECOND_IN_STEP ->
                if (now >= sent + gapMs) now else sent + gapMs + secondWaitMs
            Change.MAIN_VALUE, Change.LOOK -> now
        }
        val wait = maxOf(due, sent + gapMs) - now
        return if (wait > 0) NextSend.After(wait) else NextSend.Now
    }

    /** A frame goes out at [now]. Told right before the send, as the Karoo's own gate counts. */
    fun sent(now: Long) {
        sentAt = now
        secondSince = null
    }
}
