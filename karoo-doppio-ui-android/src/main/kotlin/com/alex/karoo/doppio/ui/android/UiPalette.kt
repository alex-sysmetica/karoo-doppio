package com.alex.karoo.doppio.ui.android

import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.TextStyle

/**
 * The colour seam of the UI kit: the roles. The values are the app's, each an ARGB `Int`. Read
 * only by views and the host's layers; a screen never names a colour.
 *
 * The first block holds the roles the whole kit shares. After it comes one role for every other
 * colour a kit element is drawn in, named for its use.
 */
interface UiPalette {
    val page: Int

    /** Under a page on grey (`ScreenFrame.onGrey`). */
    val greyGround: Int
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

    /** Words in the app's colour on a selected card. */
    val accentOnGrey: Int
    val divider: Int
    val focusFill: Int
    val panel: Int
    val panelLine: Int
    val panelLineFine: Int

    /** The line round a panel that asks for one ([com.alex.karoo.doppio.ui.Panel.border]). */
    val panelBorder: Int
    val tapeDark: Int
    val tapeLight: Int

    /** The dark modules of a QR code. */
    val qrDark: Int

    /** The light modules of a QR code. */
    val qrLight: Int

    /** Grey words and the chevron on a focused row, a selected card or a section band. */
    val mutedOnGrey: Int

    /** The chevron of a row or a card. */
    val chevron: Int

    /** A row's icon, at rest and on the focus fill. */
    val rowIcon: Int

    /** The badge of a news card. */
    val badge: Int
    val onBadge: Int

    /** The word of the skip pill and of a text link. */
    val link: Int

    /** The faint version between the bottom pills. */
    val version: Int

    /** A page dot. */
    val dot: Int

    /** The current page's dot. */
    val dotOn: Int

    /** The ground of a warning, a tag or a card, and the words and marks on it. */
    val warning: Int
    val onWarning: Int

    /** The arrow of a callout. */
    val calloutArrow: Int

    /** A category chip. */
    val chip: Int

    /** The picked chip and the ✕ chip. */
    val chipPicked: Int

    /** The icon on a [chip]. */
    val chipIcon: Int

    /** The icon or the ✕ on a [chipPicked] chip. */
    val onChipPicked: Int

    /** The band of a section header. */
    val sectionBand: Int

    /** The icon in a section header. */
    val sectionIcon: Int

    /** The fold mark of a section header. */
    val foldMark: Int

    /** The line of an empty tick circle. */
    val tickLine: Int

    /** The inside of an empty tick circle. */
    val tickFill: Int

    /** The line round the tile of a selected swatch; transparent: the tile has its fill alone. */
    val swatchLine: Int

    /** The gap between a selected swatch and its ring. */
    val swatchGap: Int

    /** The thin ring of a swatch. */
    val swatchRing: Int

    /** The sample lines of an option. */
    val sample: Int

    /** The reason under an unavailable option. */
    val unavailableSub: Int

    /** The words on a tape. */
    val tapeText: Int

    /** The band behind a tape's words. */
    val tapeLabel: Int

    /** The shadow under a field on a panel: 2 px down, 6 px blur. */
    val cellShadow: Int

    /** The word of a segment. */
    val segText: Int

    /** The picked segment. */
    val segSelectedFill: Int
    val segSelectedText: Int

    /** The toggle's track, off and on. */
    val toggleOff: Int
    val toggleOn: Int
    val toggleKnob: Int

    /** The knob's shadow: 1 px down, 2 px blur. */
    val toggleKnobShadow: Int

    /** The On / Off word beside a toggle. */
    val toggleLabel: Int

    /** The lines of a news card and its link line. */
    val newsText: Int

    /** The mark on a tab. */
    val tabText: Int

    /** The mark on a tab whose key does nothing here. */
    val tabIdle: Int

    /** The action pill in tone `PICTURE`: the colour under [PictureSlots.PILL_PICTURE]. */
    val pillPicture: Int
    val onPillPicture: Int

    /** The colour of a swatch; a name the app does not know gives [fill2]. */
    fun swatch(colour: ColourRef): Int
}

/** The role a plain text is drawn in. A style carries no colour of its own. */
fun UiPalette.colourOf(style: TextStyle): Int = when (style) {
    TextStyle.H1, TextStyle.H2, TextStyle.LABEL, TextStyle.LEAD -> text
    TextStyle.TITLE, TextStyle.CAPTION -> text
    TextStyle.EYEBROW, TextStyle.BODY, TextStyle.SMALL, TextStyle.SUB, TextStyle.SEGMENT -> muted
    TextStyle.MONO -> version
}
