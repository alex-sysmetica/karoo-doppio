package com.alex.karoo.doppio.app.probe

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import com.alex.karoo.doppio.app.R
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.format.Formatter
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNameChars
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen

/**
 * S1: do the two families resolve, and which characters do they draw.
 *
 * The probe never creates a typeface. It takes `relative` and `ibm-plex-sans-condensed` from
 * the views of `probe_faces.xml`, which name them as `android:fontFamily`, and `relative` once
 * more as `Typeface.MONOSPACE` (`fonts.xml` aliases it to `monospace`). For each face it logs
 * whether it is another object than the default face, `Paint.hasGlyph` for the field-name
 * characters of each language, for the value alphabet and for the 12-hour marks, and the
 * advance and ink box of each character of the value alphabet and of each mark.
 */
object GlyphCheck {
    /** Added to the catalogue samples: the characters of the value formats. */
    private const val EXTRA = "%/h-"

    /** The 12-hour marks of the five languages, checked whole and per character. */
    private val MARKS = listOf("A", "M", "P", "дп", "пп", "午前", "午後")

    /** The text size of the advance and ink dump, in px. */
    private const val SIZE_PX = 100f

    /** The value alphabet: every character of the catalogue's text samples, plus [EXTRA]. */
    val valueAlphabet: String by lazy {
        val samples = ValueTableGen.rows.mapNotNull {
            when (val sample = it.sample) {
                is Sample.Text -> sample.text
                is Sample.Duration -> Formatter.durationText(sample.seconds)
                is Sample.Zone -> null
            }
        }
        codePoints(samples.joinToString("") + EXTRA)
    }

    /** The faces of `probe_faces.xml` inside [root], and `Typeface.MONOSPACE`. */
    fun faces(root: View): List<Pair<String, Typeface>> = listOf(
        "relative(layout)" to root.findViewById<TextView>(R.id.probe_relative).typeface,
        "relative(MONOSPACE)" to Typeface.MONOSPACE,
        "condensed(layout)" to root.findViewById<TextView>(R.id.probe_condensed).typeface,
        "default" to Typeface.DEFAULT,
    )

    /**
     * The faces as the extension service gets them, in the process the fields draw in. Call it
     * on the main thread; [run] may then go on any thread.
     */
    fun serviceFaces(context: Context): List<Pair<String, Typeface>> {
        val themed = ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault)
        return faces(LayoutInflater.from(themed).inflate(R.layout.probe_faces, null))
    }

    /** Logs the whole check for [faces]. [where] names the caller: `svc` or `act`. */
    fun run(faces: List<Pair<String, Typeface?>>, where: String) {
        ProbeLog.i("glyph", "start where=$where values=${valueAlphabet.length} marks=$MARKS")
        for ((name, face) in faces) {
            if (face == null) {
                ProbeLog.w("glyph", "face where=$where name=$name typeface=null")
                continue
            }
            ProbeLog.i("glyph", "face where=$where name=$name ${describe(face)}")
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = face
                textSize = SIZE_PX
            }
            for (language in LanguageTableGen.rows) {
                val chars = FieldNameChars.of(language.id)
                ProbeLog.i(
                    "glyph",
                    "names where=$where face=$name lang=${language.id.value} " +
                        "chars=${count(chars)} missing=${missing(paint, chars)}",
                )
            }
            ProbeLog.i(
                "glyph",
                "values where=$where face=$name chars=${count(valueAlphabet)} " +
                    "missing=${missing(paint, valueAlphabet)}",
            )
            for (mark in MARKS) {
                ProbeLog.i(
                    "glyph",
                    "mark where=$where face=$name text=$mark whole=${paint.hasGlyph(mark)} " +
                        "missing=${missing(paint, mark)}",
                )
            }
            val bounds = Rect()
            for (text in units(valueAlphabet) + MARKS) {
                paint.getTextBounds(text, 0, text.length, bounds)
                ProbeLog.i(
                    "glyph",
                    "ink where=$where face=$name size=${SIZE_PX.toInt()} text=$text " +
                        "adv=${"%.2f".format(java.util.Locale.ROOT, paint.measureText(text))} " +
                        "box=${bounds.left},${bounds.top},${bounds.right},${bounds.bottom}",
                )
            }
        }
        ProbeLog.i("glyph", "end where=$where")
    }

    private fun describe(face: Typeface): String {
        val weight = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) face.weight else -1
        return "obj=${System.identityHashCode(face)} isDefault=${face === Typeface.DEFAULT} " +
            "isMonospace=${face === Typeface.MONOSPACE} isSans=${face === Typeface.SANS_SERIF} " +
            "style=${face.style} weight=$weight"
    }

    /** The characters of [text] that [paint] has no glyph for, as `[…]`. */
    private fun missing(paint: Paint, text: String): String =
        units(text).filterNot { paint.hasGlyph(it) }.joinToString("", "[", "]")

    private fun count(text: String): Int = text.codePointCount(0, text.length)

    /** [text] as one string per code point. */
    private fun units(text: String): List<String> =
        text.codePoints().toArray().map { String(Character.toChars(it)) }

    /** The distinct code points of [text], sorted. */
    private fun codePoints(text: String): String =
        text.codePoints().toArray().distinct().sorted()
            .joinToString("") { String(Character.toChars(it)) }
}
