package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.shell.web.WebLook
import com.alex.karoo.doppio.app.shell.web.WebTones
import com.alex.karoo.doppio.ui.ColourRef
import com.alex.karoo.doppio.ui.android.UiPalette
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The app's values of the kit's palette roles, for the colour shown: the rider's, or Doppio's on
 * the introduction. The only file with a colour literal. Plain Kotlin: no Android class.
 *
 * Each role has two values, by day and at night (`NightRule`, KE-176). What is light on white by
 * day is dark on black at night, and a step between two grounds stays a step, but for a selected
 * card, which a white line marks instead. The night is grey alone, red, green and blue the
 * same, in the greys of the Karoo's own dark page, its Control Center: black under the cards,
 * `#1A1A1A` on them, `#484848` for a line, `#636363` for what is pressed, `#BCBCBC` for the small
 * words, white for the marks and for what counts most. The slate the Karoo has by day is not
 * there. The colour shown sets [accent] and [onAccent], and what is drawn in them or on them
 * ([accentOnGrey], [toggleOn] and its knob, the tape), in its light tone by day and its dark tone
 * at night; it never sets the ring.
 */
class AppPalette private constructor(
    override val accent: Int,
    private val night: Boolean,
) : UiPalette {
    override val page = tone(0xFFFFFF, 0x1A1A1A)

    /** The Karoo's own, under the white cards of its Rides page (KE-146). */
    override val greyGround = tone(0xF4F4F4, 0x000000)
    override val text = tone(0x000000, 0xFFFFFF)
    override val muted = tone(0x6A6A6A, 0xBCBCBC)
    override val line = tone(0xDDDDDD, 0x484848)
    override val fill = tone(0xEFEFEF, 0x2E2E2E)
    override val fill2 = tone(0xE3E3E3, 0x484848)
    override val selectedFill = tone(0xC9C9C9, 0x1A1A1A)
    /** The line round a selected card. At night it takes the place of a fill of its own. */
    override val selectedLine = tone(0x8F8F8F, 0xFFFFFF)
    /**
     * The Karoo's own focus ring as its Rides list draws it round a focused ride (KE-107): a grey
     * slate, lighter than the [action] slate the Settings ring had, which read as black on the
     * Karoo. At night a grey, so that the white of [selectedLine] is a selected card's alone.
     */
    override val ring = tone(0x617F8F, 0xBCBCBC)

    /**
     * The back pill and the tabs, and the main button: by day the Karoo's own two slates, at
     * night two tiles of its Control Center, the grey one and the white one with a black mark.
     * The first step's picture (`pic_step_1_*_night`) shows the same two buttons: a change here
     * is a change there.
     */
    override val pill = tone(0xA0B4BE, 0x636363)
    override val onPill = tone(0x000000, 0xFFFFFF)
    override val action = tone(0x214559, 0xFFFFFF)
    override val onAction = tone(0xFFFFFF, 0x000000)
    override val onAccent = inkOn(accent)
    override val divider = tone(0xDDDDDD, 0x363636)
    override val focusFill = tone(0xB2B2B2, 0x636363)
    /**
     * The drafting paper and its two grids. The pictures of the menu (`pic_menu_*`) hold the same
     * six values in their pixels: a change here is a change there.
     */
    override val panel = tone(0xF1F2F3, 0x1E1E1E)
    override val panelLine = tone(0xD8DBDE, 0x333333)
    override val panelLineFine = tone(0xE6E8EA, 0x282828)

    /** The line round a panel that asks for one, 2 px (KE-105). No page asks for it today. */
    override val panelBorder = tone(0x9AA3AB, 0x5E5E5E)
    override val tapeDark = accent
    override val tapeLight = TRANSPARENT
    override val qrDark = tone(0x000000, 0x000000)
    override val qrLight = tone(0xFFFFFF, 0xE4E4E4)

    override val mutedOnGrey = tone(0x333333, 0xE0E0E0)

    /** By day a selected card is grey: a light colour is deeper there, as far as it takes. */
    override val accentOnGrey = deepened(accent, selectedFill)
    override val chevron = tone(0x888888, 0xBCBCBC)
    override val rowIcon = tone(0x617F8F, 0xFFFFFF)
    override val badge = tone(0x3A3A3A, 0xFFFFFF)
    override val onBadge = tone(0xFFFFFF, 0x000000)
    override val link = tone(0x555555, 0xFFFFFF)
    /** The version between the bottom pills: the description's grey, readable on a Karoo. */
    override val version = muted
    override val dot = tone(0x8F8F8F, 0x7F7F7F)
    override val dotOn = tone(0x555555, 0xFFFFFF)
    /** One yellow by day and at night, with black on it, as the ride field's triangle (KE-216). */
    override val warning = tone(0xFFC83D, 0xFFC83D)
    override val onWarning = tone(0x000000, 0x000000)
    override val calloutArrow = tone(0x555555, 0xBCBCBC)
    override val chip = tone(0xDCDCDC, 0x636363)
    override val chipPicked = tone(0x000000, 0xFFFFFF)
    override val chipIcon = tone(0x000000, 0xFFFFFF)
    override val onChipPicked = tone(0xFFFFFF, 0x000000)
    override val sectionBand = tone(0xF2F2F2, 0x000000)
    override val sectionIcon = text
    override val foldMark = tone(0x000000, 0xFFFFFF)
    override val tickLine = tone(0x8F8F8F, 0x7D7D7D)
    override val tickFill = tone(0xFFFFFF, 0x1A1A1A)
    override val swatchLine = if (night) selectedLine else TRANSPARENT
    override val swatchGap = tone(0xFFFFFF, 0x1A1A1A)
    override val swatchRing = tone(0x8F8F8F, 0x7D7D7D)
    override val sample = tone(0x444444, 0xBCBCBC)
    override val unavailableSub = tone(0x555555, 0xBCBCBC)
    override val tapeText = accent

    /** The tape's colour, faint under its words; at night black alone. */
    override val tapeLabel = if (night) greyGround else on(page, accent, 0.14)

    /** Deeper at night, where the ground is dark already. */
    override val cellShadow = black(if (night) 0.6 else 0.16)
    override val segText = tone(0x333333, 0xE0E0E0)

    /** The picked segment; at night white with black words, as a tile that is on. */
    override val segSelectedFill = tone(0xB9B9B9, 0xFFFFFF)
    override val segSelectedText = tone(0x000000, 0x000000)
    override val toggleOff = tone(0x8F8F8F, 0x7D7D7D)
    override val toggleOn = accent
    /** White on the colour, as by day; at night dark on a colour that is white itself. */
    override val toggleKnob = if (night && accent == rgb(0xFFFFFF)) page else rgb(0xFFFFFF)
    override val toggleKnobShadow = black(0.3)
    override val toggleLabel = muted
    override val newsText = tone(0x444444, 0xE0E0E0)
    override val tabText = tone(0x000000, 0xFFFFFF)
    override val tabIdle = tone(0x4A4A4A, 0xE0E0E0)

    /** The main button of the Welcome page, in its picture's grey; at night white as [action]. */
    override val pillPicture = tone(0xBEBDB8, 0xFFFFFF)
    override val onPillPicture = tone(0x000000, 0x000000)

    override fun swatch(colour: ColourRef): Int =
        toneOf(ColourId(colour.name), night) ?: fill2

    /** The value of a role: [day] or [dark], an RGB each. */
    private fun tone(day: Int, dark: Int): Int = rgb(if (night) dark else day)

    companion object {
        private const val TRANSPARENT = 0

        /**
         * The palette for [colour], by day in its light tone, at [night] in its dark one. An id
         * this build does not know gives the default colour's, as a stored style does.
         */
        fun of(colour: ColourId, night: Boolean = false): AppPalette = AppPalette(
            toneOf(colour, night) ?: checkNotNull(toneOf(ColourIds.KAROO, night)),
            night,
        )

        /**
         * The colours of the app's pages on a phone (KE-238), which has a day and a night too. The
         * jersey in its gallery is Home's: the light tone also at night, and no plain black, on
         * which its folds would not show.
         */
        fun webLook(colour: ColourId): WebLook {
            val day = of(colour)
            return WebLook(
                day = tones(day),
                night = tones(of(colour, night = true)),
                jersey = if (day.accent == BLACK) NOIR_JERSEY else web(day.accent),
            )
        }

        private fun tones(of: AppPalette) = WebTones(
            page = web(of.page),
            ground = web(of.greyGround),
            text = web(of.text),
            muted = web(of.muted),
            line = web(of.line),
            accent = web(of.accent),
            onAccent = web(of.onAccent),
        )

        private const val BLACK = 0xFF000000.toInt()
        private const val NOIR_JERSEY = "#2C2E31"

        private fun web(colour: Int): String = "#%06X".format(colour and 0xFFFFFF)

        private fun toneOf(colour: ColourId, night: Boolean): Int? =
            ColourTableGen.byId(colour)
                ?.let { if (night) it.dark else it.light }
                ?.let { rgb(it.removePrefix("#").toInt(16)) }

        /** An opaque colour. */
        private fun rgb(rgb: Int): Int = (0xFF shl 24) or rgb

        private fun black(opacity: Double): Int = (opacity * 255).roundToInt() shl 24

        private fun channels(argb: Int) = listOf(argb shr 16, argb shr 8, argb).map { it and 0xFF }

        /** [share] of a colour, the rest [ground]. */
        private fun on(ground: Int, argb: Int, share: Double): Int {
            val (r, g, b) = channels(argb).zip(channels(ground)) { ink, under ->
                (ink * share + under * (1 - share)).roundToInt()
            }
            return rgb((r shl 16) or (g shl 8) or b)
        }

        /** White or black, whichever reads better on a colour: the higher contrast ratio. */
        private fun inkOn(argb: Int): Int {
            val white = rgb(0xFFFFFF)
            return if (contrast(white, argb) >= contrast(BLACK, argb)) white else BLACK
        }

        /**
         * [argb] where words in it read on [ground], at [WORDS] to 1; else the same colour with as
         * much black in it as that takes.
         */
        private fun deepened(argb: Int, ground: Int): Int {
            val tones = (100 downTo 0).asSequence().map { on(BLACK, argb, it / 100.0) }
            return tones.firstOrNull { contrast(it, ground) >= WORDS } ?: BLACK
        }

        private fun contrast(a: Int, b: Int): Double {
            val (one, other) = luminance(a) to luminance(b)
            return (max(one, other) + 0.05) / (min(one, other) + 0.05)
        }

        private fun luminance(argb: Int): Double {
            val (r, g, b) = channels(argb).map { channel ->
                val v = channel / 255.0
                if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * r + 0.7152 * g + 0.0722 * b
        }

        /** The least contrast of words as large as a card's second line. */
        private const val WORDS = 3.0
    }
}
