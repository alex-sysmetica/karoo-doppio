// STUB: owned by U1a
package com.alex.karoo.doppio.ui.android

import com.alex.karoo.doppio.ui.ColourRef

/**
 * The colour seam of the UI kit: the roles. The values are the app's, each an ARGB `Int`. Read
 * only by views and the host's layers; a screen never names a colour.
 */
interface UiPalette {
    val page: Int
    val text: Int
    val muted: Int
    val line: Int
    val fill: Int
    val fill2: Int
    val selectedFill: Int
    val selectedLine: Int
    val ring: Int

    /** The back pill and the tabs. */
    val pill: Int
    val onPill: Int

    /** The action pill in tone `ACTION`. */
    val action: Int
    val onAction: Int

    /** The app's colour. */
    val accent: Int
    val onAccent: Int
    val divider: Int
    val focusFill: Int
    val panel: Int
    val panelLine: Int
    val panelLineFine: Int
    val tapeDark: Int
    val tapeLight: Int

    /** The dark modules of a QR code. */
    val qrDark: Int

    /** The light modules of a QR code. */
    val qrLight: Int

    /** The colour of a swatch; a name the app does not know gives [fill2]. */
    fun swatch(colour: ColourRef): Int
}
