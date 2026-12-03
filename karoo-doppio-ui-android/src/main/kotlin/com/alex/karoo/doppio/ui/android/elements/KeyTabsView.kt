package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.alex.karoo.doppio.ui.KeyTabs
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.TabMark

/**
 * The view of [KeyTabs]: the two tabs at the ends of the band, flat on the screen's edge and
 * round on the inner side. Nothing between them.
 */
class KeyTabsView(context: Context) : ElementView<KeyTabs>(context) {
    private val ground = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shape = Path()
    private var tabs: KeyTabs? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: KeyTabs, deps: UiDeps) {
        speakOrHide(e.spoken)
        tabs = e
        this.deps = deps
        ground.color = deps.palette.pill
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val tabs = tabs ?: return
        val deps = deps ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        shape.rewind()
        shape.addRoundRect(0f, 0f, TAB_W, h, ROUND_RIGHT, Path.Direction.CW)
        shape.addRoundRect(w - TAB_W, 0f, w, h, ROUND_LEFT, Path.Direction.CW)
        canvas.drawPath(shape, ground)
        drawMark(canvas, deps, tabs.up, TAB_W / 2, h / 2)
        drawMark(canvas, deps, tabs.down, w - TAB_W / 2, h / 2)
    }

    private fun drawMark(canvas: Canvas, deps: UiDeps, tab: TabMark, x: Float, y: Float) {
        val palette = deps.palette
        val ink = if (tab == TabMark.IDLE) palette.tabIdle else palette.tabText
        Marks.draw(canvas, deps.icons, markOf(tab), MarkSlot.TAB, x, y, ink)
    }

    private fun markOf(tab: TabMark): MarkId = when (tab) {
        TabMark.UP -> MarkIds.TAB_UP
        TabMark.DOWN -> MarkIds.TAB_DOWN
        TabMark.LEFT -> MarkIds.TAB_LEFT
        TabMark.RIGHT -> MarkIds.TAB_RIGHT
        TabMark.IDLE -> MarkIds.TAB_IDLE
    }

    private companion object {
        const val TAB_W = 20f

        // The design's 30 px corners do not fit beside each other on a tab this narrow, so they
        // are drawn as large as it is wide. The radii from the top left corner, x and y each.
        val ROUND_RIGHT = floatArrayOf(0f, 0f, TAB_W, TAB_W, TAB_W, TAB_W, 0f, 0f)
        val ROUND_LEFT = floatArrayOf(TAB_W, TAB_W, 0f, 0f, 0f, 0f, TAB_W, TAB_W)
    }
}
