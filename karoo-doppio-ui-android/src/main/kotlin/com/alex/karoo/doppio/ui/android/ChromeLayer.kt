package com.alex.karoo.doppio.ui.android

import android.annotation.SuppressLint
import android.content.Context
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.KeyTabs
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.Tabs
import com.alex.karoo.doppio.ui.android.elements.ElementViewFactory
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.motion.PillBar

/**
 * The layer of what stays in place over the scrolling page: every `fixed` element of the frame
 * but its pills (the title bar, the chip band with its chips, the page dots, the version), then
 * the tabs, which are in the frame and not in its screen. The pills, the contextual one among
 * them, are on the [PillLayer] over it (KE-102).
 *
 * It asks no setting and keeps no state of its own: whether the tabs show is in the frame.
 */
@SuppressLint("ViewConstructor")
internal class ChromeLayer(
    context: Context,
    factory: ElementViewFactory,
    send: (ShellEvent) -> Unit,
) : ElementLayer(context, factory, send) {
    /** The tabs: a focused chip that the strip took there is under them. */
    override var overFocus = 0
        private set

    fun show(frame: ShellFrame<*>, deps: UiDeps, presses: Presses) {
        val fixed = frame.screen.elements.filter { it.fixed && !PillBar.isPill(it) }
        val own = listOfNotNull(frame.tabs?.let(::tabs))
        overFocus = own.size
        show(fixed + own, deps, presses)
    }

    /**
     * Whether something that stays in place is at ([x], [y]): the page under it is out of a
     * finger's reach. The tabs let every touch through.
     */
    fun covers(x: Int, y: Int): Boolean = shown.any { it.element.id != TABS && it.isAt(x, y) }

    private fun tabs(tabs: Tabs): Element =
        KeyTabs(TABS, TABS_BAND, fixed = true, up = tabs.up, down = tabs.down)

    companion object {
        /** The id of the [KeyTabs] element. No element of a screen has it. */
        val TABS = ElementId("host.tabs")

        /** The band across the screen at the height of the top buttons. */
        private val TABS_BAND = RectPx(0.0, 64.0, Dims.SCREEN_W.toDouble(), 84.0)
    }
}
