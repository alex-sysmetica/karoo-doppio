package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import com.alex.karoo.doppio.ui.SwitchBox
import com.alex.karoo.doppio.ui.kit.Dims

/** The view of [SwitchBox]: a title and the toggle, no ground. Faded while it is not enabled. */
class SwitchBoxView(context: Context) : ElementView<SwitchBox>(context) {
    private val chrome = CardChrome()
    private val texts = TitleBlock()
    private val toggle = ToggleMark()

    init {
        setWillNotDraw(false)
    }

    /** Round a box of the swatches' corner, 16, as the design draws it. */
    override val focus: FocusLook = FocusLook.Ring(outerRadius = 16 + Dims.RING_GAP + Dims.RING)

    override fun bind(e: SwitchBox, deps: UiDeps) {
        speakOrHide(e.spoken)
        chrome.fade(this, e.enabled)
        toggle.bind(e.on, e.toggleWord, deps, this)
        val palette = deps.palette
        texts.bind(e.title, emptyList(), deps.fonts, palette.text, palette.muted)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        texts.draw(canvas, PAD, height.toFloat())
        toggle.draw(canvas, width - PAD, height / 2f)
    }

    private companion object {
        const val PAD = 18f
    }
}
