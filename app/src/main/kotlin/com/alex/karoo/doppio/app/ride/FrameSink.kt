package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.FieldTap
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette

/**
 * A session's only way out: one sink per session. [send] has one caller, [standIn] another.
 *
 * [send] paints and splits the frame, calls [stamp] right before the view update, then sends.
 * It can throw: a throw before [stamp] is a paint failure, with nothing sent; a throw after it
 * is a send failure.
 */
interface FrameSink {
    suspend fun send(frame: FieldFrame, stamp: () -> Unit)

    /**
     * Shows what [frame] makes, outside the pacing, until the first [send]. [stamp] as there.
     * `null`: nothing is shown.
     *
     * The caller cancels it before the first [send]. Cancelled while [frame] waits or while it is
     * painted, it shows nothing. Once its calls to the Karoo have begun, [send] comes after them,
     * so it is never shown over a frame. A frame waits for the rest of its paint, or for those
     * calls: the header's, which the frame would have made itself, and the view update.
     */
    suspend fun standIn(stamp: () -> Unit, frame: suspend () -> FieldFrame?)
}

/**
 * All a host needs to paint and send one frame. [description] is the spoken text: the name and
 * the shown texts joined with ", ". [tap]: what a tap on the field does; `null`, the field
 * takes no tap. [safe]: the safe plan drew it, as the assembly or the plan failed; for the debug
 * log. No bitmap and no Android type.
 */
data class FieldFrame(
    val plan: FieldPlan,
    val palette: FieldPalette,
    val description: String,
    val tap: FieldTap? = null,
    val safe: Boolean = false,
)
