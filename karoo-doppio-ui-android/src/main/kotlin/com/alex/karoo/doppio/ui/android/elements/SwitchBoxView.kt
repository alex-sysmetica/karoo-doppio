package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import com.alex.karoo.doppio.ui.SwitchBox

/** The view of [SwitchBox]: a title and the toggle, no ground. Faded while it is not enabled. */
class SwitchBoxView(context: Context) : ElementView<SwitchBox>(context) {
    private val chrome = CardChrome()
    private val texts = TitleBlock()
    private val toggle = ToggleMark()

    init {
        setWillNotDraw(false)
    }

    override val focus: FocusLook = FocusLook.Ring(outerRadius = 23)

    override fun bind(e: SwitchBox, deps: UiDeps) {
        speakOrHide(e.spoken)
        chrome.fade(this, e.enabled)
        toggle.bind(e.on, e.toggleWord, deps)
        val room = e.rect.w.toFloat() - 2 * PAD - toggle.width - GAP
        val palette = deps.palette
        texts.bind(e.title, emptyList(), room, deps.fonts, palette.text, palette.muted)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        texts.draw(canvas, PAD, height.toFloat())
        toggle.draw(canvas, width - PAD, height / 2f)
    }

    private companion object {
        const val PAD = 18f
        const val GAP = 16f
    }
}
