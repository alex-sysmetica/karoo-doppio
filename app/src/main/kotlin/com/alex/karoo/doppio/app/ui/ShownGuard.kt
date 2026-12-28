package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.engine.ShellEngine

/**
 * What the frame on screen was built from, and whether an event may read that screen as it is
 * instead of building it again (KE-115). [B]: what a context reads, compared by equality: the
 * stores, the languages, the zone and the device's settings. [ShellController] keeps one; plain
 * Kotlin, so the guard is tested on the JVM.
 */
internal class ShownGuard<B : Any> {
    /** What the frame on screen was built from; `null` before the first frame. */
    var built: B? = null
        private set

    /** What the last context read: a screen built from then on is built from it. */
    var lastRead: B? = null

    /**
     * [screen], the one on display, for an event that reads it ([ShellEngine.readsShown]) while
     * [now] reads what that screen was built from; else `null`, and the event builds. [now] runs
     * only for such an event.
     */
    fun <S : Any> shownFor(event: ShellEvent, screen: S?, now: () -> B): S? =
        screen?.takeIf { ShellEngine.readsShown(event) && now() == built }

    /**
     * Whether the frame on screen was built from anything else than [now] reads: a change that no
     * event made, so it has to be built again (KE-163). `false` before the first frame.
     */
    fun stale(now: () -> B): Boolean = built.let { it != null && it != now() }

    /**
     * After an event that shows [screen]: a screen other than [shown] was built in the last
     * context, so from [lastRead]. A screen shown as it was is still built from what it was
     * built from, even when a context read something newer since: a change that came from
     * another thread is then still to show, and its Refresh still comes.
     */
    fun showing(screen: Any, shown: Any?) {
        if (screen !== shown) built = lastRead
    }
}

/**
 * Whether the debug log gets a line for [event]. Not for a drag, which comes once per animation
 * frame. And not for the `Refresh` of a [stale] frame: what changed has a line of its own, and
 * where it has none it is the sun or the Karoo's theme (KE-176), whose time says where the
 * Karoo is.
 */
internal fun isLogged(event: ShellEvent, stale: Boolean): Boolean =
    !stale && event !is ShellEvent.PageDrag && event !is ShellEvent.StripDrag
