package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The engine's numbers, once. In px, except [SCROLL_MS]. With the kit's `Dims` (the screen height
 * and the lowest y a focused element may reach) they are every number the engine reads.
 *
 * The Android half of the kit reads [DRAG_SLOP] and [SCROLL_MS]: the drag slop and the easing are
 * the host's.
 */
object EngineDims {
    /** Per ▲ or ▼ past the first or last stop (rule 12). */
    const val STEP_STOPS = 200

    /** Per ▲ or ▼ on a screen without stops (rule 11). */
    const val STEP_PAGE = 400

    /**
     * Under the lowest element, in the content height (rule 13): the screen under `Dims.BOTTOM`,
     * so that a page whose content ends there fits the screen.
     */
    const val TAIL = Dims.SCREEN_H - Dims.BOTTOM

    /** Between the top limit and the focused element (rule 13). */
    const val FOCUS_MARGIN = 16

    /** The title bar's height: the top limit of a screen with a bar (rule 13). */
    const val BAR_H = 56

    /** A focused chip is whole between [STRIP_LEFT] and [STRIP_RIGHT] (rule 14). */
    const val STRIP_LEFT = 30

    /** A focused chip is whole between [STRIP_LEFT] and [STRIP_RIGHT] (rule 14). */
    const val STRIP_RIGHT = 450

    /** From this distance a drag on the strip is not a tap (rule 23). */
    const val DRAG_SLOP = 6

    /**
     * The eased page scroll's base duration, in ms (rule 22): the Karoo's own lists, measured on a
     * Karoo 3 (owner, 2026-12-07, KE-93). A scroll of a whole screen takes twice as long.
     */
    const val SCROLL_MS = 300
}
