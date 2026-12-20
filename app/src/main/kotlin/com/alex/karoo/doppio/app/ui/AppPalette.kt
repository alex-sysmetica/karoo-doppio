package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.android.UiPalette
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The app's values of the kit's palette roles, for the colour shown: the rider's, or Doppio's on
 * the introduction. The only file with a colour literal. Plain Kotlin: no Android class.
 *
 * Light only, one value per role: the app has no dark theme. The colour shown sets [accent] and
 * [onAccent], and what is drawn in them ([toggleOn] and the tape); it never sets the ring.
 */
class AppPalette private constructor(override val accent: Int) : UiPalette {
    override val page = rgb(0xFFFFFF)

    /** The Karoo's own, under the white cards of its Rides page (KE-146). */
    override val greyGround = rgb(0xF4F4F4)
    override val text = rgb(0x000000)
    override val muted = rgb(0x6A6A6A)
    override val line = rgb(0xDDDDDD)
    override val fill = rgb(0xEFEFEF)
    override val fill2 = rgb(0xE3E3E3)
    override val selectedFill = rgb(0xC9C9C9)
    override val selectedLine = rgb(0x8F8F8F)
    /**
     * The Karoo's own focus ring as its Rides list draws it round a focused ride (KE-107): a grey
     * slate, lighter than the [action] slate the Settings ring had, which read as black on the
     * Karoo. The colour of [rowIcon].
     */
    override val ring = rgb(0x617F8F)
    override val pill = rgb(0xA0B4BE)
    override val onPill = rgb(0x000000)
    override val action = rgb(0x214559)
    override val onAction = rgb(0xFFFFFF)
    override val onAccent = inkOn(accent)
    override val divider = rgb(0xDDDDDD)
    override val focusFill = rgb(0xB2B2B2)
    override val panel = rgb(0xF1F2F3)
    override val panelLine = rgb(0xD8DBDE)
    override val panelLineFine = rgb(0xE6E8EA)

    /** The line round a panel that asks for one, 2 px (KE-105). No page asks for it today. */
    override val panelBorder = rgb(0x9AA3AB)
    override val tapeDark = accent
    override val tapeLight = TRANSPARENT
    override val qrDark = rgb(0x000000)
    override val qrLight = rgb(0xFFFFFF)

    override val mutedOnGrey = rgb(0x333333)
    override val chevron = rgb(0x888888)
    override val rowIcon = rgb(0x617F8F)
    override val badge = rgb(0x3A3A3A)
    override val onBadge = rgb(0xFFFFFF)
    override val link = rgb(0x555555)
    /** The version between the bottom pills: the description's grey, readable on a Karoo. */
    override val version = muted
    override val dot = rgb(0x8F8F8F)
    override val dotOn = rgb(0x555555)
    override val calloutArrow = rgb(0x555555)
    override val chip = rgb(0xDCDCDC)
    override val chipPicked = rgb(0x000000)
    override val chipIcon = rgb(0x000000)
    override val onChipPicked = rgb(0xFFFFFF)
    override val sectionBand = rgb(0xF2F2F2)
    override val sectionIcon = text
    override val foldMark = rgb(0x000000)
    override val tickLine = rgb(0x8F8F8F)
    override val tickFill = rgb(0xFFFFFF)
    override val swatchGap = rgb(0xFFFFFF)
    override val swatchRing = rgb(0x8F8F8F)
    override val sample = rgb(0x444444)
    override val unavailableSub = rgb(0x555555)
    override val tapeText = accent
    override val tapeLabel = onWhite(accent, 0.14)
    override val cellShadow = black(0.16)
    override val segText = rgb(0x333333)
    override val segSelectedFill = rgb(0xB9B9B9)
    override val segSelectedText = rgb(0x000000)
    override val toggleOff = rgb(0x8F8F8F)
    override val toggleOn = accent
    override val toggleKnob = rgb(0xFFFFFF)
    override val toggleKnobShadow = black(0.3)
    override val toggleLabel = muted
    override val newsText = rgb(0x444444)
    override val tabText = rgb(0x000000)
    override val tabIdle = rgb(0x4A4A4A)
    override val pillPicture = rgb(0xBEBDB8)
    override val onPillPicture = rgb(0x000000)

    override fun swatch(colour: ColourRef): Int = light(ColourId(colour.name)) ?: fill2

    companion object {
        private const val TRANSPARENT = 0

        /**
         * The palette for [colour] in its light tone. An id this build does not know gives the
         * default colour's, as a stored style does.
         */
        fun of(colour: ColourId): AppPalette =
            AppPalette(light(colour) ?: checkNotNull(light(ColourIds.KAROO)))

        private fun light(colour: ColourId): Int? =
            ColourTableGen.byId(colour)?.let { rgb(it.light.removePrefix("#").toInt(16)) }

        /** An opaque colour. */
        private fun rgb(rgb: Int): Int = (0xFF shl 24) or rgb

        private fun black(opacity: Double): Int = (opacity * 255).roundToInt() shl 24

        private fun channels(argb: Int) = listOf(argb shr 16, argb shr 8, argb).map { it and 0xFF }

        /** [share] of a colour, the rest white. */
        private fun onWhite(argb: Int, share: Double): Int {
            val (r, g, b) = channels(argb).map { (it * share + 255 * (1 - share)).roundToInt() }
            return rgb((r shl 16) or (g shl 8) or b)
        }

        /** White or black, whichever reads better on a colour: the higher contrast ratio. */
        private fun inkOn(argb: Int): Int {
            val (r, g, b) = channels(argb).map { channel ->
                val v = channel / 255.0
                if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
            }
            val luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
            val white = 1.05 / (luminance + 0.05)
            val black = (luminance + 0.05) / 0.05
            return if (white >= black) rgb(0xFFFFFF) else rgb(0x000000)
        }
    }
}
