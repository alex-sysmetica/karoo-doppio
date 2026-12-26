package com.alex.karoo.doppio.ui.blocks

import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.UiCtx
import com.alex.karoo.doppio.ui.VersionLabel
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak
import com.alex.karoo.doppio.ui.kit.back as backPill
import com.alex.karoo.doppio.ui.kit.bar

// The three page scaffolds: a page with a title bar and stops, a page of text, and a first-run
// page. Each takes finished texts and callbacks, and no app type.

/**
 * The title-bar page: a title bar, a body from [top] down, and the back pill unless [back] is
 * `false`. [onBack]: the page's own ◀ action. [exit]: the back pill closes the app (the page is
 * the bottom of the stack, opened alone from outside), so it draws the exit mark. The body may
 * set [Column.start]; else the first stop has the focus on a fresh entry.
 */
fun <C> menuPage(
    ui: UiCtx,
    title: String,
    top: Int,
    back: Boolean = true,
    onBack: ((C) -> Outcome)? = null,
    exit: Boolean = false,
    body: Column<C>.() -> Unit,
): ScreenFrame<C> {
    val col = Column<C>(ui, top)
    col.put(bar(title, ui.texts.titleSpoken(title)))
    col.body()
    if (back) col.put(backPill(ui).let { if (exit) it.copy(icon = MarkIds.EXIT) else it })
    return col.frame(onBack = onBack)
}

/** A page with a title bar and text, without stops: it only scrolls. */
fun <C> textPage(ui: UiCtx, title: String, body: Column<C>.() -> Unit): ScreenFrame<C> {
    val col = Column<C>(ui, Dims.TEXT_TOP)
    col.put(bar(title, ui.texts.titleSpoken(title)))
    col.body()
    col.put(backPill(ui))
    return col.frame(start = null)
}

/**
 * A first-run page: the page dots and the faint [version] when given, the Skip pill when given (its
 * stop first), the back pill unless [back] is `false`, and the static Next pill, whose stop is
 * always last. The page's title and everything else are its own [body], which starts at
 * [Dims.INTRO_TOP]. [start]: the stop that has the focus on a fresh entry; `null` takes the one
 * the body set, else the first stop. [exit]: the back pill closes the app (the bottom of the
 * stack), so it draws the exit mark. No `onBack`: ◀ pops, or leaves on a one-entry stack.
 * [showsRing] `false`: the page never shows the focus ring ([ScreenFrame.showsRing]).
 *
 * The version stays between the bottom pills on a page that fits the screen. On a page that
 * scrolls it follows the content, [Dims.VER_UNDER] under it, in the tail: it never sits over the
 * content, and at the end of the scroll it rests where it stays on a page that fits.
 */
fun <C> introPage(
    ui: UiCtx,
    dots: PageDots?,
    skip: IntroSkip<C>?,
    next: NextPill<C>,
    version: String?,
    start: StopId?,
    back: Boolean = true,
    exit: Boolean = false,
    showsRing: Boolean = true,
    body: Column<C>.() -> Unit,
): ScreenFrame<C> {
    val col = Column<C>(ui, Dims.INTRO_TOP)
    if (dots != null) {
        col.put(
            Dots(
                id = ElementId("dots"),
                rect = rect(Dims.DOTS_X, Dims.DOTS_Y, Dims.DOTS_W, Dims.DOTS_H),
                count = dots.count,
                current = dots.current,
                gone = dots.gone,
                spoken = Speak.text(ui.texts.pageOf(dots.group, dots.current + 1, dots.count)),
            ),
        )
    }
    if (skip != null) {
        val id = ElementId("skip")
        // The pill's room: the view draws the pill as wide as its word needs, at its right.
        val roomX = Dims.SKIP_X + Dims.SKIP_W - Dims.SKIP_ROOM
        val at = rect(roomX, Dims.SKIP_Y, Dims.SKIP_ROOM, Dims.SKIP_H)
        // Fixed: it stays put while the page scrolls or slides (KE-93).
        val touch = rect(Dims.SKIP_TOUCH_X, Dims.SKIP_TOUCH_Y, Dims.SKIP_TOUCH_W, Dims.SKIP_TOUCH_H)
        col.put(SkipPill(id, at, fixed = true, word = skip.word, touch = touch))
        col.stop(
            Stop(
                id = StopId(id.id),
                element = id,
                pill = skip.pill,
                spoken = Speak.button(skip.spoken ?: skip.word),
                press = skip.press,
            ),
        )
    }
    col.body()
    col.growBody()
    val bottom = col.bottom
    if (version != null) {
        val scrolls = col.scrolls(bottom)
        val versionY = if (scrolls) bottom + Dims.VER_UNDER else Dims.VER_Y.toDouble()
        col.put(
            VersionLabel(
                id = ElementId("appver"),
                rect = RectPx(
                    Dims.VER_X.toDouble(),
                    versionY,
                    Dims.VER_W.toDouble(),
                    Dims.VER_H.toDouble(),
                ),
                fixed = !scrolls,
                text = version,
                spoken = Speak.text(ui.texts.versionOf(version)),
            ),
        )
    }
    if (back) col.put(backPill(ui).let { if (exit) it.copy(icon = MarkIds.EXIT) else it })
    val nextId = ElementId("next")
    col.put(
        Pill(
            id = nextId,
            rect = rect(Dims.NEXT_X, Dims.PILL_Y, Dims.PILL, Dims.PILL),
            fixed = true,
            side = PillSide.ACTION,
            word = next.word,
            showWord = ui.buttonText,
            icon = next.mark,
            isStatic = true,
            tone = next.tone,
        ),
    )
    col.stop(
        Stop(
            id = StopId(nextId.id),
            element = nextId,
            isNext = true,
            pill = null,
            spoken = Speak.button(next.spoken ?: next.word),
            press = next.press,
        ),
    )
    return col.frame(start = start ?: col.start, bottom = bottom, showsRing = showsRing)
}

/**
 * The Skip pill of an [introPage]: its [word], the [pill] the contextual pill says while Skip has
 * the ring, its spoken label when it differs from the word, and what ● does.
 */
data class IntroSkip<C>(
    val word: String,
    val pill: PillWord?,
    val spoken: String? = null,
    val press: (C) -> Outcome?,
)

/**
 * The page dots of an [introPage]: page [current] (from 0) of [count] of the group [group], the
 * group's finished name for the spoken label. [gone]: the places of the pages the group may still
 * add, in rising order, among `count + gone.size` dots ([Dots.gone]).
 */
data class PageDots(
    val count: Int,
    val current: Int,
    val group: String,
    val gone: List<Int> = emptyList(),
)

/**
 * The static Next pill of a first-run page: its finished [word], its [mark], its spoken label
 * when it differs from the word, its [tone], and what ● does. It has no `showWord`: the block
 * reads [UiCtx.buttonText].
 */
data class NextPill<C>(
    val word: String,
    val mark: MarkId,
    val spoken: String? = null,
    val tone: PillTone = PillTone.ACTION,
    val press: (C) -> Outcome?,
)

private fun rect(x: Int, y: Int, w: Int, h: Int) =
    RectPx(x.toDouble(), y.toDouble(), w.toDouble(), h.toDouble())
