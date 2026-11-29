// STUB: owned by F1
package com.alex.karoo.doppio.app.field

import android.content.Context
import android.graphics.Typeface
import com.alex.karoo.doppio.app.core.field.Face

/**
 * The only class that creates a [Typeface]: [typeface] serves the field's faces, [plex] the
 * app's own text. Immutable and shared.
 *
 * The stub loads no font and creates no typeface: both calls answer the system's default
 * typeface and never throw, so the app's text can be built on it before the bundled fonts land.
 */
@Suppress("UNUSED_PARAMETER")
class FontBook(context: Context) {
    fun typeface(face: Face): Typeface = Typeface.DEFAULT

    fun plex(family: PlexFamily, weight: Int): Typeface = Typeface.DEFAULT
}

/** The three bundled IBM Plex families. */
enum class PlexFamily { CONDENSED, SANS, MONO }
