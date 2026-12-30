package com.alex.karoo.doppio.ui.android

import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.kit.Dims
import kotlin.math.max
import kotlin.math.min

/**
 * The page scroll an eased move to [goal] starts from, on a page [height] px high that was
 * [oldHeight] px high in the frame before and stands at [shown] on screen.
 *
 * Never from under the end of a page whose height changes with this frame: what the rider saw there
 * is gone. A page that was as high before and stands past its end, as after a fold, starts from
 * where the rider sees it: from its end the move would be a jump (KE-163).
 *
 * [anchored] px of the move are none to see: the page followed a stop that its own press moved
 * ([ShellFrame.anchored]), and is there with its new content at once (KE-223).
 *
 * Plain Kotlin, so a JVM test reaches it.
 */
internal fun glideStart(
    shown: Int,
    goal: Int,
    height: Int,
    oldHeight: Int,
    anchored: Int = 0,
): Int {
    val from = shown + anchored
    return if (height != oldHeight) min(from, max(goal, height - Dims.SCREEN_H)) else from
}
