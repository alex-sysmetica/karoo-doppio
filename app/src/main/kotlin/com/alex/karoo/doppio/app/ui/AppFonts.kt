package com.alex.karoo.doppio.app.ui

import android.graphics.Typeface
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.PlexFamily
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.UiFonts

/**
 * The app's typefaces for the UI kit, and the only map of a [TextFamily] to a [PlexFamily]. It
 * holds no loading code: every typeface comes from [book], the shared one it is built over.
 */
class AppFonts(val book: FontBook) : UiFonts {
    override fun typeface(family: TextFamily, weight: Int): Typeface =
        book.plex(plex(family), weight)

    private fun plex(family: TextFamily): PlexFamily = when (family) {
        TextFamily.SANS -> PlexFamily.SANS
        TextFamily.CONDENSED -> PlexFamily.CONDENSED
        TextFamily.MONO -> PlexFamily.MONO
    }
}
