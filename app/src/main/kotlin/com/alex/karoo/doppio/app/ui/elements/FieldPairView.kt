package com.alex.karoo.doppio.app.ui.elements

import android.annotation.SuppressLint
import android.content.Context
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.ui.android.elements.ElementView
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.android.elements.speakOrHide

/**
 * The view of [FieldPair]: two fields side by side at one scale, [FieldPair.pad] from each side,
 * the gap between them what is left. The registry makes the view with the field deps; no layout
 * file inflates it.
 */
@SuppressLint("ViewConstructor")
class FieldPairView(context: Context, fieldDeps: FieldDeps) : ElementView<FieldPair>(context) {
    private val slots = List(2) { PreviewSlot(fieldDeps, context) {} }
    private val shown = arrayOfNulls<FieldShot>(2)
    private var scale = 0.0

    /** The grey of a skeleton's shapes, the palette's `fill`. */
    private var bone = 0

    init {
        clipChildren = false
        slots.forEach { addView(it.host) }
    }

    override fun bind(e: FieldPair, deps: UiDeps) {
        speakOrHide(e.spoken)
        bone = deps.palette.fill
        place(e)
        if (e.scale != scale) shown.fill(null)
        scale = e.scale
        show(0, e.a, e)
        show(1, e.b, e)
    }

    /** The two fields at their places: the gap between them is what the pads leave. */
    private fun place(e: FieldPair) {
        val scale = e.scale.toFloat()
        val w = PreviewCell.W * scale
        val h = PreviewCell.H * scale
        val gap = e.rect.w.toFloat() - 2 * e.pad - 2 * w
        slots.forEachIndexed { i, slot ->
            slot.host.layoutParams = childParams(w, h)
            slot.host.translationX = e.pad + i * (w + gap)
        }
    }

    private fun show(i: Int, shot: FieldShot, e: FieldPair) {
        if (shown[i] == shot) return
        shown[i] = shot
        slots[i].show(shot, CardLook.CARD, e.scale.toFloat(), bone = bone)
    }
}
