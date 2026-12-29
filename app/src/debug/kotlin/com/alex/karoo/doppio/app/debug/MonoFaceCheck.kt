package com.alex.karoo.doppio.app.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringsEn
import com.alex.karoo.doppio.app.core.i18n.gen.StringsJa
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.PlexFamily
import java.nio.ByteBuffer
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

/**
 * DEBUG BUILDS ONLY: the mono face's bold, read from pixels (KE-32). The field lab's `fonts`
 * mode shows its lines below the font report.
 *
 * - Japanese: each Japanese word the app draws in the mono face gives the very pixels it gives
 *   in the sans face at the same weight. Both chains draw it with the same Plex Sans JP file; a
 *   fake bold on the mono chain's Japanese, or a fall to the system's font, parts them.
 * - The file: "オン" is [PLEX_ON_EM] em wide in Plex Sans JP, its kana kerned; a full-width
 *   system font gives 2 em. Were both chains to fall to the system's font, only this line says so.
 * - Latin: the mono face carries more ink from 600 up than at 500, the system's fake bold on the
 *   one Plex Mono file, and as much at 600 as at 700.
 */
internal object MonoFaceCheck {
    private const val SIZE_PX = 32f

    /** Room round the text, for a fake bold's ink past the advance. */
    private const val PAD = 32
    private const val HEIGHT = 64
    private const val BASELINE = 48f
    private const val MEDIUM = 500
    private const val SEMIBOLD = 600
    private const val BOLD = 700
    private const val BYTE = 0xFF

    /** "オン" in the bundled Plex Sans JP files, as HarfBuzz shapes them: 1970 units of 1000. */
    private const val PLEX_ON_EM = 1.97
    private val WEIGHTS = listOf(MEDIUM, SEMIBOLD, BOLD)

    /** The words the app draws in the mono face. */
    private val WORDS = listOf(
        StringIds.DONE_EYEBROW,
        StringIds.ON,
        StringIds.OFF,
        StringIds.BADGE_NEW,
        StringIds.COMING_IN_A_LATER_UPDATE,
        StringIds.EMPTY_CUP,
        StringIds.SPECIALTY_CUP,
    )

    fun run(fonts: FontBook): List<String> {
        val japanese = WORDS.map { StringsJa[it] }
        val lines = WEIGHTS.map { weight ->
            val mono = fonts.plex(PlexFamily.MONO, weight)
            val sans = fonts.plex(PlexFamily.SANS, weight)
            val apart = japanese.filterNot { same(it, mono, sans) }
            val verdict = if (apart.isEmpty()) "yes, ${japanese.size} words" else "NO: $apart"
            "Japanese at $weight, mono = sans: $verdict"
        }
        val latin = StringsEn[StringIds.DONE_EYEBROW].uppercase(Locale.ROOT)
        val ink = WEIGHTS.associateWith { ink(latin, fonts.plex(PlexFamily.MONO, it)) }
        val medium = ink.getValue(MEDIUM)
        val inks = WEIGHTS.joinToString(" / ") { weight ->
            val more = (ink.getValue(weight) - medium) * 100.0 / medium
            when (weight) {
                MEDIUM -> "$medium"
                else -> String.format(Locale.ROOT, "%d (%+.1f %%)", ink.getValue(weight), more)
            }
        }
        val latinLine = "\"$latin\" ink in mono ${WEIGHTS.joinToString(" / ")}: $inks"
        val on = StringsJa[StringIds.ON]
        val em = advance(on, fonts.plex(PlexFamily.MONO, SEMIBOLD)) / SIZE_PX
        val onLine = String.format(
            Locale.ROOT,
            "\"%s\" in mono at %d: %.3f em; Plex Sans JP %.3f, a full-width font 2.000",
            on,
            SEMIBOLD,
            em,
            PLEX_ON_EM,
        )
        return listOf("Mono face (KE-32)") + lines + onLine + latinLine
    }

    private fun advance(text: String, typeface: Typeface): Float =
        paint(typeface).getRunAdvance(text, 0, text.length, 0, text.length, false, text.length)

    /** [text] gives the same pixels in [a] as in [b]. */
    private fun same(text: String, a: Typeface, b: Typeface): Boolean {
        val width = ceil(max(advance(text, a), advance(text, b))).toInt()
        return draw(text, a, width).sameAs(draw(text, b, width))
    }

    /** The alpha of [text] in [typeface], summed over its pixels. */
    private fun ink(text: String, typeface: Typeface): Long {
        val bitmap = draw(text, typeface, ceil(advance(text, typeface)).toInt())
        val alpha = ByteBuffer.allocate(bitmap.byteCount)
        bitmap.copyPixelsToBuffer(alpha)
        return alpha.array().sumOf { (it.toInt() and BYTE).toLong() }
    }

    private fun draw(text: String, typeface: Typeface, width: Int): Bitmap {
        val bitmap = createBitmap(width + 2 * PAD, HEIGHT, Bitmap.Config.ALPHA_8)
        Canvas(bitmap).drawText(text, PAD.toFloat(), BASELINE, paint(typeface))
        return bitmap
    }

    /** The flags of the kit's text: anti-aliased, at fractional places. */
    private fun paint(typeface: Typeface) =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            textSize = SIZE_PX
        }
}
