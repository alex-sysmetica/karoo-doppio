// STUB: owned by P1
package com.alex.karoo.doppio.ui.engine

/** The engine's numbers, once. In px, except [SCROLL_MS]. */
object EngineDims {
    /** Per ▲ or ▼ past the first or last stop. */
    const val STEP_STOPS = 200

    /** Per ▲ or ▼ on a screen without stops. */
    const val STEP_PAGE = 400

    /** Under the lowest element, in the content height. */
    const val TAIL = 137

    /** Between the top limit and the focused element. */
    const val FOCUS_MARGIN = 16

    /** The title bar's height: the top limit of a screen with a bar. */
    const val BAR_H = 56

    /** A focused chip is whole between [STRIP_LEFT] and [STRIP_RIGHT]. */
    const val STRIP_LEFT = 30

    /** A focused chip is whole between [STRIP_LEFT] and [STRIP_RIGHT]. */
    const val STRIP_RIGHT = 450

    /** From this distance a drag on the strip is not a tap. */
    const val DRAG_SLOP = 6

    /** The duration of the eased page scroll, in ms. */
    const val SCROLL_MS = 180
}
