// STUB: owned by P1
package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.Reduced
import com.alex.karoo.doppio.ui.ScreenRegistry
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.UiCtx

/**
 * The one owner of focus, ring, scroll, tabs, the action pill and navigation. Pure: the same
 * input gives the same output.
 *
 * [reduce]'s `ctx` makes the context of an entry; `root` is true when that entry is the bottom
 * of the stack the engine builds it in.
 */
class ShellEngine<C : UiCtx>(private val screens: ScreenRegistry<C>) {
    fun reduce(
        state: ShellState,
        event: ShellEvent,
        ctx: (entry: Entry, root: Boolean) -> C,
    ): Reduced<C> = TODO()
}
