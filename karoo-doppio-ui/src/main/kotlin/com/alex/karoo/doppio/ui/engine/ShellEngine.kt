package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.Reduced
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.UiCtx

/**
 * The one keeper of focus, ring, scroll, tabs, the action pill and navigation. Pure: the same
 * input gives the same output. It keeps nothing between calls.
 *
 * [reduce] applies the key and focus rules to one event:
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
 * - A page that got shorter while it stood further down, as after a fold, stays where it is. The
 *   finger and the keys then only move it back towards its end, each as far as it moves (KE-163).
 * - The outcome of a press is applied in its order: focus, scroll, view, drop, go, pop, reset,
 *   leave, under, say. A `centreStart` frame opens centred on a go.
 * - A frame that `showsRing` false never shows the ring nor the contextual pill: ▲ ▼ scroll it,
 *   ● presses its focus, the start stop, as the Karoo's own pages do (KE-107).
 * - After a page drag, while the rider does not see all of the focus, ▲ ▼ and ● land it with the
 *   ring on the first stop that scrolls and shows whole, else on one cut on the key's side,
 *   else ▲ ▼ scroll on; they press nothing, and the contextual pill hides (rule 27). Past the
 *   page's end ▼ cannot scroll on: it lands on the last stop that scrolls (KE-163).
 * - A switch may be one stop as a whole, its options inside it ([Stop.within]): ● goes inside,
 *   ▲ ▼ then move along its options only, ● picks one and comes back out, ◀ comes out without a
 *   pick. A tap on an option picks it at once (rule 28, KE-118).
 * - A press that puts something over its stop, or takes it away, scrolls the page by as much, so
 *   the stop stays where the rider pressed it (rule 29, KE-223).
 * - Beside a static Next, ◀ on a whole switch that has the ring, and ▲ past the first stop of a
 *   page at its top, only hide the ring: ● is then Next again (rule 30, KE-214).
 *
 * `ctx` makes the context of an entry; `root` is true when that entry is the bottom of the stack
 * the engine builds it in. The engine may call it more than once in one step. A press receives
 * the context of the page it is on; the frame returned is built with a context made after it, so
 * an edit the press made shows in the same step. The context is read only as [UiCtx]: the pill's
 * text, the Top button arrows switch for the tabs, the Text on buttons switch for the pill's word.
 * A context depends on its entry's route, view and `root`, never on the entry's scroll, focus,
 * `moved` or `dragged`, nor on the ring: so a page drag, which changes the scroll and `dragged`
 * alone, never changes what a screen builds, and a strip drag or ▲ ▼ change it only through the
 * strip scroll of the view.
 *
 * `shown` is the screen of the frame on display, which the last `reduce` returned for this same
 * `state`, given only while nothing a context is made from has changed since. The events of
 * [readsShown] read it instead of building the screen (KE-115):
 * - a page drag scrolls it as it is: one drag event per animation frame then costs no build;
 * - a strip drag and ▲ ▼ show it as it is too, unless they move the chip strip, which the chips
 *   are built at: then they build the page once, for the frame that follows.
 *
 * Every other event ignores it and builds the page it is on. After a press the page that shows is
 * built once, also when the outcome opens it or places its focus, scroll or view (KE-163). It is
 * built again only when the outcome then moves the strip, leaves the page or makes it the root.
 * Without `shown`, the events of [readsShown] build the page they read, and the frame that follows
 * builds again only when they moved the strip. The frame returned shows `shown` itself, or a
 * screen built in the last context made in the step.
 *
 * Throws when a stop of a frame sits on an element the frame does not hold.
 */
class ShellEngine<C : UiCtx>(private val screens: ScreenRegistry<C>) {
    fun reduce(
        state: ShellState,
        event: ShellEvent,
        ctx: (entry: Entry, root: Boolean) -> C,
        shown: ScreenFrame<C>? = null,
    ): Reduced<C> = Reduction(screens, ctx, state, shown).reduce(event)

    companion object {
        /**
         * Whether [event] reads `shown` when it is given: a page drag, a strip drag, ▲ and ▼,
         * which press nothing and change no route, view filter, fold or stored record (KE-115).
         */
        fun readsShown(event: ShellEvent): Boolean = when (event) {
            is ShellEvent.PageDrag, is ShellEvent.StripDrag -> true
            is ShellEvent.Press -> event.key == Key.UP || event.key == Key.DOWN
            else -> false
        }
    }
}
