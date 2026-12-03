package com.alex.karoo.doppio.ui.android

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.View
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.KeyTabs
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.Tabs
import com.alex.karoo.doppio.ui.android.elements.ElementViewFactory
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.engine.PillSpec
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The layer of what stays in place over the scrolling page: every `fixed` element of the frame
 * (the title bar, the chip band with its chips, the pills, the version), then the tabs and the
 * contextual pill, which are in the frame and not in its screen.
 *
 * It asks no setting and keeps no state of its own: which pill shows, and whether with its word,
 * is in the frame.
 */
@SuppressLint("ViewConstructor")
internal class ChromeLayer(
    context: Context,
    factory: ElementViewFactory,
    send: (ShellEvent) -> Unit,
) : ElementLayer(context, factory, send) {
    /** The static Next pill while the contextual one stands in its place. */
    private var stoodInFor: View? = null

    /** The tabs and the contextual pill: a focused chip that the strip took there is under them. */
    override var overFocus = 0
        private set

    fun show(frame: ShellFrame<*>, deps: UiDeps, presses: Presses) {
        val fixed = frame.screen.elements.filter { it.fixed }
        val own = listOfNotNull(frame.tabs?.let(::tabs), frame.pill?.let(::pill))
        overFocus = own.size
        show(fixed + own, deps, presses)
        val next = fixed.lastOrNull { it is Pill && it.isStatic }?.takeIf { frame.pill != null }
        val view = next?.let { view(it.id) }
        if (view !== stoodInFor) invalidate()
        stoodInFor = view
    }

    /**
     * Whether something that stays in place is at ([x], [y]): the page under it is out of a
     * finger's reach. The tabs let every touch through.
     */
    fun covers(x: Int, y: Int): Boolean = shown.any { it.element.id != TABS && it.isAt(x, y) }

    /**
     * Leaves out the static pill the contextual one stands in for. Only its drawing: the view
     * stays in the tree, so a screen reader still reaches Next.
     */
    override fun drawChild(canvas: Canvas, child: View, drawingTime: Long): Boolean =
        child !== stoodInFor && super.drawChild(canvas, child, drawingTime)

    private fun tabs(tabs: Tabs): Element =
        KeyTabs(TABS, TABS_BAND, fixed = true, up = tabs.up, down = tabs.down)

    private fun pill(pill: PillSpec): Element = Pill(
        id = PILL,
        rect = PILL_PLACE,
        fixed = true,
        side = PillSide.ACTION,
        word = pill.text,
        showWord = pill.showWord,
        icon = pill.icon,
        isStatic = false,
        tone = pill.tone,
        // The word is spoken whether it is drawn or not.
        spoken = Spoken(pill.text, state = null, role = SpokenRole.BUTTON),
    )

    companion object {
        /** The id of the [KeyTabs] element. No element of a screen has it. */
        val TABS = ElementId("host.tabs")

        /** The id of the contextual [Pill]. No element of a screen has it. */
        val PILL = ElementId("host.pill")

        /** The band across the screen at the height of the top buttons. */
        private val TABS_BAND = RectPx(0.0, 64.0, Dims.SCREEN_W.toDouble(), 84.0)

        /** By the bottom-right button, where a static Next pill stands too. */
        private val PILL_PLACE =
            RectPx(Dims.SCREEN_W - 100.0, Dims.PILL_Y.toDouble(), 100.0, 100.0)
    }
}
