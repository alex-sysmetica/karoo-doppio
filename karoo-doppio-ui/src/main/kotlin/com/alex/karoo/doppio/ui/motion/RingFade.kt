package com.alex.karoo.doppio.ui.motion

/**
 * The focus ring going away while its view stays, as round Next or Skip when ● opens the next
 * page (rule 26): it fades out where it was, [MS] ms, quick at first, as a pill that leaves
 * (owner, 2026-12-08, KE-107). Never with Reduce animation or the animator scale at 0: then it
 * goes at once. Plain Kotlin, so a JVM test reaches it.
 */
object RingFade {
    const val MS = PillMotion.LEAVE_MS
    val EASE = Ease(0.0, 0.0, 0.2, 1.0)

    /** How opaque the ring is [elapsedMs] after it went: 1 at the start, 0 from [MS] on. */
    fun opacity(elapsedMs: Long): Double = 1.0 - EASE.at(elapsedMs.toDouble() / MS)
}
