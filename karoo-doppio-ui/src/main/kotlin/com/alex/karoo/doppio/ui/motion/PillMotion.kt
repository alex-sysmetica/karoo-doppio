package com.alex.karoo.doppio.ui.motion

import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.kit.Dims

/** How the page changes under the pills: not at all, sideways as a pager, or by the zoom. */
enum class PageTurn { NONE, PAGER, ZOOM }

/** What a pill does: it comes in, it goes out, or it stays and moves or changes its look. */
enum class PillAct { ENTER, LEAVE, STAY }

/**
 * A pill as it is drawn at one moment: [look], its top-left at ([x], [y]), the whole of it at
 * [opacity]. [blended]: part of it is still the look it had before, half way through a change.
 */
data class PillShown(
    val look: PillLook,
    val x: Double,
    val y: Double,
    val opacity: Double = 1.0,
    val blended: Boolean = false,
) {
    /** At its place, whole, in its own look: nothing left to move or fade. */
    val settled: Boolean
        get() = x == look.rect.x && y == look.rect.y && opacity == 1.0 && !blended

    companion object {
        /** [look] at its place. */
        fun at(look: PillLook): PillShown = PillShown(look, look.rect.x, look.rect.y)
    }
}

/**
 * How a pill is drawn at one moment: its top-left at ([x], [y]), the whole of it at [opacity],
 * and [mix], the share of its new look drawn over the picture of what it showed before (1: the
 * new look alone, 0: the picture alone). There is no scale: a pill keeps its size as it moves.
 * [morphFrom]: the word a Skip pill changes from, while it [morph]s to its new one (0: the old
 * word's width, 1: the new word's): its view draws that itself, over no picture.
 */
data class PillPose(
    val x: Double,
    val y: Double,
    val opacity: Double,
    val mix: Double,
    val morph: Double = 1.0,
    val morphFrom: String? = null,
)

/**
 * What the pill of [slot] does from [startAt], over [delayMs] and then [ms], in the host's clock
 * in ms. [PillAct.ENTER]: [to] comes in from its slot's edge. [PillAct.LEAVE]: what [from] shows
 * goes out by that edge. [PillAct.STAY]: it goes from where [from] is drawn to [to]'s place and,
 * when it [restyles], cross-fades from the picture of [from] to [to]'s look; when it [morphs], a
 * Skip pill whose word alone changes, its view goes from the old word to the new one itself.
 */
data class PillTrack(
    val slot: PillSlot,
    val act: PillAct,
    val from: PillShown?,
    val to: PillLook?,
    val restyles: Boolean,
    val startAt: Long,
    val delayMs: Long,
    val ms: Long,
    val morphs: Boolean = false,
) {
    init {
        require(ms > 0) { "A track takes time" }
        require(act == PillAct.ENTER || from != null) { "Only an entering pill comes from nothing" }
        require(act == PillAct.LEAVE || to != null) { "Only a leaving pill goes to nothing" }
    }

    /** When it ends, in the host's clock. */
    val endAt: Long get() = startAt + delayMs + ms

    /** It draws a picture of what the slot showed before: to take out, or to fade from. */
    val needsPicture: Boolean get() = act == PillAct.LEAVE || restyles

    /** The pose at [now]; before its delay it holds its first pose, after its end its last. */
    fun at(now: Long): PillPose {
        val t = ((now - startAt - delayMs).toDouble() / ms).coerceIn(0.0, 1.0)
        return when (act) {
            PillAct.ENTER -> {
                val to = to!!
                val e = PillMotion.ENTER_EASE.at(t)
                if (slot.edge == PillEdge.FADE) {
                    PillPose(to.rect.x, to.rect.y, opacity = e, mix = 1.0)
                } else {
                    PillPose(lerp(outside(to.rect), to.rect.x, e), to.rect.y, 1.0, 1.0)
                }
            }
            PillAct.LEAVE -> {
                val from = from!!
                val e = PillMotion.LEAVE_EASE.at(t)
                if (slot.edge == PillEdge.FADE) {
                    PillPose(from.x, from.y, opacity = from.opacity * (1 - e), mix = 0.0)
                } else {
                    PillPose(lerp(from.x, outside(from.look.rect), e), from.y, from.opacity, 0.0)
                }
            }
            PillAct.STAY -> {
                val from = from!!
                val to = to!!
                val e = PillMotion.STAY_EASE.at(t)
                PillPose(
                    x = lerp(from.x, to.rect.x, e),
                    y = lerp(from.y, to.rect.y, e),
                    opacity = lerp(from.opacity, 1.0, e),
                    mix = if (restyles) e else 1.0,
                    morph = if (morphs) e else 1.0,
                    morphFrom = if (morphs) from.look.face.word else null,
                )
            }
        }
    }

    /** What the slot shows at [now], while the track runs. */
    fun shownAt(now: Long): PillShown {
        val pose = at(now)
        return if (act == PillAct.LEAVE) {
            val from = from!!
            PillShown(from.look, pose.x, pose.y, pose.opacity, from.blended)
        } else {
            PillShown(to!!, pose.x, pose.y, pose.opacity, blended = pose.mix < 1.0)
        }
    }

    /** The x of [rect] once it is wholly past its slot's edge; its own x for a fade. */
    private fun outside(rect: RectPx): Double = when (slot.edge) {
        PillEdge.LEFT -> -rect.w
        PillEdge.RIGHT -> Dims.SCREEN_W.toDouble()
        PillEdge.FADE -> rect.x
    }

    private fun lerp(a: Double, b: Double, f: Double): Double = a + (b - a) * f
}

/**
 * The pills' motion from one frame to the next, slot by slot (owner, 2026-12-07 and 2026-12-08,
 * KE-93 and KE-102):
 *
 * - A pill that was not on screen comes in from its slot's edge: the back pill from the left, the
 *   action pill from the right, Skip by a fade. On a zoom to a new page it starts a little into
 *   the zoom and lands with it.
 * - A pill that was on screen and still is never comes in again. Where its place, its word, its
 *   mark or its colour changes, it moves and cross-fades to the new look in one motion, at its
 *   own size: no scale, no overshoot, no bounce. Where nothing changes it stands still.
 * - Skip, whose width follows its word, morphs where only its word changes (a new app language):
 *   one pill whose width slides to the new word's, the new word in it at once (owner,
 *   2026-12-08, KE-105), no picture of the old pill under it.
 * - A pill that goes goes out the way it came. The others do not notice.
 * - A new frame in the middle of a motion goes on from what is drawn then: a slot whose pill is
 *   the same keeps its motion, the others start from where and how they are drawn.
 * - [go] with `still` (the Reduce animation switch, the system animator scale 0) puts every pill
 *   at its place at once.
 *
 * Pure: the host gives the time, draws the [poses], and keeps the picture each track
 * [needs][PillTrack.needsPicture].
 */
class PillMotion {
    /** What each slot shows once the motion ends: the pills of the last frame. */
    var looks: Map<PillSlot, PillLook> = emptyMap()
        private set

    /** The tracks of the motion, at most one per slot; those that ended do nothing. */
    var tracks: List<PillTrack> = emptyList()
        private set

    /** Whether a track still runs at [now]. */
    fun running(now: Long): Boolean = tracks.any { now < it.endAt }

    /** The poses of the slots whose tracks run at [now]. A slot without one is at its place. */
    fun poses(now: Long): Map<PillSlot, PillPose> =
        tracks.filter { now < it.endAt }.associate { it.slot to it.at(now) }

    /** What each slot shows at [now], where it is drawn. A slot that shows nothing is absent. */
    fun shown(now: Long): Map<PillSlot, PillShown> {
        val shown = LinkedHashMap<PillSlot, PillShown>()
        for (slot in PillSlot.entries) {
            val track = tracks.firstOrNull { it.slot == slot && now < it.endAt }
            val at = when {
                track != null -> track.shownAt(now)
                else -> looks[slot]?.let(PillShown::at)
            }
            if (at != null) shown[slot] = at
        }
        return shown
    }

    /**
     * Goes to the pills [next] at [now], the page turning by [turn] under them. [newDress]: every
     * pill is drawn in new colours, so each one on screen cross-fades. [still]: no motion at all.
     *
     * Returns the tracks that start now; the host takes their pictures before it draws [next].
     * A slot whose pill stays the same keeps the track it had.
     */
    fun go(
        next: Map<PillSlot, PillLook>,
        now: Long,
        turn: PageTurn,
        newDress: Boolean = false,
        still: Boolean = false,
    ): List<PillTrack> {
        if (still) {
            looks = next
            tracks = emptyList()
            return emptyList()
        }
        val before = shown(now)
        val kept = ArrayList<PillTrack>()
        val fresh = ArrayList<PillTrack>()
        for (slot in PillSlot.entries) {
            val to = next[slot]
            val target = looks[slot]
            // A pill on its way out goes on going whatever the colours: it shows the old ones.
            val same = if (to == null) target == null else !newDress && to.sameAs(target)
            if (same) {
                tracks.firstOrNull { it.slot == slot && now < it.endAt }?.let(kept::add)
                continue
            }
            track(slot, before[slot], to, now, turn, newDress)?.let(fresh::add)
        }
        looks = next
        tracks = kept + fresh
        return fresh
    }

    /** What the pill of [slot] does from what is drawn there, [from], to [to]. */
    private fun track(
        slot: PillSlot,
        from: PillShown?,
        to: PillLook?,
        now: Long,
        turn: PageTurn,
        newDress: Boolean,
    ): PillTrack? = when {
        from == null && to == null -> null
        from == null -> {
            val delay = if (turn == PageTurn.ZOOM) ENTER_ZOOM_DELAY_MS else 0L
            PillTrack(slot, PillAct.ENTER, null, to, false, now, delay, ENTER_MS - delay)
        }
        to == null -> PillTrack(slot, PillAct.LEAVE, from, null, false, now, 0L, LEAVE_MS)
        else -> {
            val changes = newDress || from.blended || from.look.face != to.face
            val morphs = changes && !newDress && !from.blended && wordOnly(from.look, to)
            val restyles = changes && !morphs
            val moves = from.x != to.rect.x || from.y != to.rect.y || from.opacity != 1.0
            if (!changes && !moves) {
                null
            } else {
                PillTrack(slot, PillAct.STAY, from, to, restyles, now, 0L, STAY_MS, morphs)
            }
        }
    }

    /** Two Skip pills that differ in their word alone: one morphs into the other. */
    private fun wordOnly(from: PillLook, to: PillLook): Boolean =
        from.element is SkipPill && to.element is SkipPill && from.rect == to.rect &&
            from.face.copy(word = to.face.word) == to.face

    companion object {
        /**
         * A pill coming in: 280 ms, as the zoom of a new page, fast out of the start and with a
         * long settle (KE-93's pill slide).
         */
        const val ENTER_MS = 280L
        val ENTER_EASE = Ease(0.2, 0.8, 0.2, 1.0)

        /** On a zoom, the pills start this far into it, 15 % of it, and land with it (KE-93). */
        const val ENTER_ZOOM_DELAY_MS = 42L

        /** A pill going out: quicker, picking up speed as it goes. */
        const val LEAVE_MS = 200L
        val LEAVE_EASE = Ease(0.4, 0.0, 1.0, 1.0)

        /** A pill that stays and moves or changes its look: KE-93's 250 ms cross-fade. */
        const val STAY_MS = 250L
        val STAY_EASE = Ease(0.4, 0.0, 0.2, 1.0)
    }
}
