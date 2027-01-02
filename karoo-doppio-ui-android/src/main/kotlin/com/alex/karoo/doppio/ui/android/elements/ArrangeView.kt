package com.alex.karoo.doppio.ui.android.elements

import com.alex.karoo.doppio.ui.ScreenFrame

/**
 * A view with parts in a row, of which a finger lifts one and puts it elsewhere
 * ([ScreenFrame.arrange]). It moves them by itself while the finger is down.
 */
interface ArrangeView {
    /** Lifts the part at ([x], [y]) of the view. Whether there is one that can be moved now. */
    fun lift(x: Float, y: Float): Boolean

    /** What was lifted is [dx] px from where it stood. */
    fun carry(dx: Float)

    /**
     * The finger has left it: it settles at the nearest place, and [then] gets the one it came from
     * and the new one when they are two. Not [keep]: it goes back. Without a part in the air this
     * does nothing.
     */
    fun put(keep: Boolean, then: (from: Int, to: Int) -> Unit)
}
