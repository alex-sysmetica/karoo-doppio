package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.TapTarget
import com.alex.karoo.doppio.app.core.field.FieldPlan
import com.alex.karoo.doppio.app.core.field.colour.FieldPalette

/**
 * A session's only way out: one sink per session, one caller per sink.
 *
 * [send] paints and splits the frame, calls [stamp] right before the view update, then sends.
 * It can throw: a throw before [stamp] is a paint failure, with nothing sent; a throw after it
 * is a send failure.
 */
interface FrameSink {
    suspend fun send(frame: FieldFrame, stamp: () -> Unit)
}

/**
 * All a host needs to paint and send one frame. [description] is the spoken text: the name and
 * the shown texts joined with ", ". [tap]: what a tap on the field opens; `null`, the field
 * takes no tap. [safe]: the safe plan drew it, as the assembly or the plan failed; for the debug
 * log. No bitmap and no Android type.
 */
data class FieldFrame(
    val plan: FieldPlan,
    val palette: FieldPalette,
    val description: String,
    val tap: TapTarget? = null,
    val safe: Boolean = false,
)
