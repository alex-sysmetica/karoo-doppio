package com.alex.karoo.doppio.app.shell

/**
 * The picture at the top of Trim the peaks (KE-240), in px: the app draws it, the page writes the
 * names of its two warm peaks on it.
 */
object TrimGeometry {
    const val W = 480
    const val H = 150

    /** Where the name of the first peak starts, and its top in the picture. */
    const val HOME_X = 46
    const val HOME_Y = 14

    /** The middle of the second peak, over whose top its name stands, and the name's top. */
    const val CAFE_X = 312
    const val CAFE_Y = 6

    /** The room a name has. */
    const val NAME_W = 200
}
