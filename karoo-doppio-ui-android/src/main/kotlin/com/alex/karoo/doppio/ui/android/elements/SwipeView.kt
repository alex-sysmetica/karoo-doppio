package com.alex.karoo.doppio.ui.android.elements

import com.alex.karoo.doppio.ui.ScreenFrame

/** A view that shows one of several things, which a finger moves sideways ([ScreenFrame.swipe]). */
interface SwipeView {
    /** What is shown stands [dx] px from its place, and its neighbours as far from theirs. */
    fun swipe(dx: Float)

    /**
     * The finger has left it [dx] px from its place at [velocity] px a second. It goes on to a
     * neighbour or back to its place, and calls [then] once a neighbour is there: `true` for the
     * next one, `false` for the one before.
     */
    fun letGo(dx: Float, velocity: Float, then: (next: Boolean) -> Unit)
}
