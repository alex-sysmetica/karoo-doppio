package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ViewInfo
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

// What a ride session reads from the device besides the values. A change of any of them is a
// hard change of the frame.

/**
 * Light or dark, as the Karoo's ride pages are: for the ride field, and for the app's own pages
 * while night mode goes with the Karoo (`NightRule`). [reread] reads it again: a session calls it
 * at each frame, the app each time it reads its stores.
 */
interface ThemeSource {
    val theme: StateFlow<Theme>

    fun reread(): Theme
}

/**
 * Whether a view is on the ride page that is on screen, with the display on. [typeId] is the full
 * data type id, `TYPE_EXT::<extension>::<typeId>`, the key of the page's field grids. [view]
 * gives the grid size of the view.
 */
interface PageSource {
    fun visible(typeId: String, view: ViewInfo): Flow<Boolean>
}

/**
 * Whether the Karoo's display is on. The rider can put it to sleep in a ride: the Karoo keeps the
 * views started then and tells no other page.
 */
interface DisplaySource {
    val on: StateFlow<Boolean>
}

/**
 * The Karoo's language and clock setting. [system] is the Karoo's language tag as this process
 * sees it. [clock24h] is the 12/24 h setting and [zone] the time zone, each read again on each
 * call: a Karoo with the automatic time zone changes it on a trip. [timeChanges] counts the
 * changes of either so far: a trigger to read both again, for what is drawn from a value that
 * stays the same.
 */
interface LocaleSource {
    val system: StateFlow<String>

    val timeChanges: StateFlow<Int>

    fun clock24h(): Boolean

    fun zone(): ZoneId
}
