package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Reduced
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.UiCtx

/**
 * The one owner of focus, ring, scroll, tabs, the action pill and navigation. Pure: the same
 * input gives the same output. It keeps nothing between calls.
 *
 * [reduce] applies the 26 key and focus rules to one event:
 * - ▲ ▼ move the focus along the frame's stops, an explicit link first, the static Next stop
 *   last, without wrap-around. Past the ends, and on a frame without stops, they scroll.
 * - ● presses the focused stop. With the ring hidden, ● and ▲ ▼ first only show the ring, except
 *   ● on the static Next stop, which presses it. ● on a pill (the static Next, Skip) leaves the
 *   ring hidden: the page it opens starts without it, as the Karoo's own pages.
 * - ◀ runs the frame's own back action, else pops one entry, else leaves the app.
 * - A tap hides the ring and clears `Entry.moved` on every entry, then presses; a tap on the
 *   contextual pill is ●. Drags scroll the page or the chip strip and press nothing.
 * - The focused element is kept whole: between the top limit and `Dims.BOTTOM` on the page, a
 *   chip between [EngineDims.STRIP_LEFT] and [EngineDims.STRIP_RIGHT] in the strip.
 * - The outcome of a press is applied in its order: focus, scroll, view, drop, go, pop, reset,
 *   leave, say. A `centreStart` frame opens centred on a go.
 * - A frame that `showsRing` false never shows the ring nor the contextual pill: ▲ ▼ scroll it,
 *   ● presses its focus, the start stop (owner, 2026-12-08, KE-107: as the Karoo's own pages).
 *
 * `ctx` makes the context of an entry; `root` is true when that entry is the bottom of the stack
 * the engine builds it in. The engine may call it more than once in one step. A press receives
 * the context of the page it is on; the frame returned is built with a context made after it, so
 * an edit the press made shows in the same step. The context is read only as [UiCtx]: the pill's
 * text, the Top button arrows switch for the tabs, the Text on buttons switch for the pill's word.
 *
 * Throws when a stop of a frame sits on an element the frame does not hold.
 */
class ShellEngine<C : UiCtx>(private val screens: ScreenRegistry<C>) {
    fun reduce(
        state: ShellState,
        event: ShellEvent,
        ctx: (entry: Entry, root: Boolean) -> C,
    ): Reduced<C> = Reduction(screens, ctx, state).reduce(event)
}
