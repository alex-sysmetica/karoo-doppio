package com.alex.karoo.doppio.ui.motion

import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.engine.PillSpec
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * Where a pill sits. The slot is what makes a pill the same pill from one frame to the next
 * (owner, 2026-12-08, KE-102): the bottom-right pill is one pill whether the static Next pill
 * draws it or the contextual pill that stands in its place. A pill comes and goes by its slot's
 * [edge].
 */
enum class PillSlot(val edge: PillEdge) {
    /** By the bottom-left key: the back pill. */
    BACK(PillEdge.LEFT),

    /** By the bottom-right key: the static Next pill, or the contextual pill in its place. */
    ACTION(PillEdge.RIGHT),

    /** The Skip pill of a first-run page, top right: it fades in and out in place (KE-93). */
    SKIP(PillEdge.FADE),
}

/** How a pill comes and goes: past the screen's left or right edge, or by a fade in place. */
enum class PillEdge { LEFT, RIGHT, FADE }

/**
 * One pill as a frame draws it: its [slot] and the [element] that draws it there. Two looks with
 * the same [face] look alike, whatever their ids and spoken texts.
 */
data class PillLook(val slot: PillSlot, val element: Element) {
    val rect: RectPx get() = element.rect

    /** What the pill draws: its shape, its word as drawn, its mark and its tone. */
    val face: PillFace = PillFace.of(element)

    /** Whether [other] draws the same pill at the same place: nothing to move or fade. */
    fun sameAs(other: PillLook?): Boolean =
        other != null && other.slot == slot && other.rect == rect && other.face == face
}

/**
 * What a pill draws: the [side] its flat edge is on, the [word] under its mark (empty when the
 * word is not drawn), its [mark] and its [tone]. The Skip pill has no side, no mark and no tone.
 * The tone counts only on an action pill: a back pill is always drawn the same.
 */
data class PillFace(
    val side: PillSide?,
    val word: String,
    val mark: MarkId?,
    val tone: PillTone?,
) {
    companion object {
        fun of(e: Element): PillFace = when (e) {
            is Pill -> PillFace(
                side = e.side,
                word = if (e.showWord) e.word else "",
                mark = e.icon,
                tone = e.tone.takeIf { e.side == PillSide.ACTION },
            )
            is SkipPill -> PillFace(side = null, word = e.word, mark = null, tone = null)
            else -> throw IllegalArgumentException("Not a pill: ${e.id.id}")
        }
    }
}

/**
 * The pills of a frame: the bottom pills and the Skip pill of its screen, which stay in place,
 * and the contextual pill, which is not in the screen and is built here from [ShellFrame.pill].
 * The host draws them over everything else, so a page that moves never carries them.
 */
object PillBar {
    /** The id of the contextual pill. No element of a screen has it. */
    val CONTEXTUAL = ElementId("host.pill")

    /** By the bottom-right key, where a static Next pill stands too. */
    val CONTEXTUAL_PLACE = RectPx(
        Dims.NEXT_X.toDouble(),
        Dims.PILL_Y.toDouble(),
        Dims.PILL.toDouble(),
        Dims.PILL.toDouble(),
    )

    /** Whether the pill bar draws [e]: a pill or a Skip pill that stays in place. */
    fun isPill(e: Element): Boolean = e.fixed && (e is Pill || e is SkipPill)

    /** The slot of [e]; `null` when it is no pill. */
    fun slotOf(e: Element): PillSlot? = when {
        !isPill(e) -> null
        e is SkipPill -> PillSlot.SKIP
        (e as Pill).side == PillSide.BACK -> PillSlot.BACK
        else -> PillSlot.ACTION
    }

    /** The contextual pill of [spec]: an action pill in the static Next pill's place. */
    fun contextual(spec: PillSpec): Pill = Pill(
        id = CONTEXTUAL,
        rect = CONTEXTUAL_PLACE,
        fixed = true,
        side = PillSide.ACTION,
        word = spec.text,
        showWord = spec.showWord,
        icon = spec.icon,
        isStatic = false,
        tone = spec.tone,
        // The word is spoken whether it is drawn or not.
        spoken = Spoken(spec.text, state = null, role = SpokenRole.BUTTON),
    )

    /** The elements the pill bar holds: the frame's pills in their order, then the contextual. */
    fun elements(frame: ShellFrame<*>): List<Element> =
        frame.screen.elements.filter(::isPill) + listOfNotNull(frame.pill?.let(::contextual))

    /**
     * The static pill the contextual pill stands in for while it shows: not drawn, but still
     * there for a screen reader. `null` when nothing stands in.
     */
    fun hidden(frame: ShellFrame<*>): ElementId? = frame.pill?.let {
        frame.screen.elements.lastOrNull { e -> isPill(e) && e is Pill && e.isStatic }?.id
    }

    /** What each slot of [frame] shows: the pill drawn there. A slot without one is absent. */
    fun looks(frame: ShellFrame<*>): Map<PillSlot, PillLook> {
        val hidden = hidden(frame)
        val looks = LinkedHashMap<PillSlot, PillLook>()
        for (e in elements(frame)) {
            if (e.id == hidden) continue
            val slot = slotOf(e) ?: continue
            looks[slot] = PillLook(slot, e)
        }
        return looks
    }
}
