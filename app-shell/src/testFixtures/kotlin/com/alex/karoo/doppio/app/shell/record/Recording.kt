package com.alex.karoo.doppio.app.shell.record

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle

/**
 * A [TextMeasure] that hands every question to [inner] and keeps it with its answer, each once.
 * What a recording keeps of one language run is every width its screens asked: the replay then
 * answers exactly these.
 */
class RecordingTextMeasure(private val inner: TextMeasure) : TextMeasure {
    private val kept = HashMap<TextStyle, HashMap<String, Double>>()

    override fun width(text: String, style: TextStyle): Double =
        inner.width(text, style).also { kept.getOrPut(style) { HashMap() }[text] = it }

    /** Every width asked, by style and text, both sorted. */
    fun widths(): Map<TextStyle, Map<String, Double>> = TextStyle.entries.associateWith { style ->
        kept[style].orEmpty().toSortedMap()
    }
}

/** One question of a screen to the field, and its answer. */
sealed interface ProbeAnswer {
    data class ChipWidth(
        val word: String,
        val of: Int,
        val sizePx: Int,
        val meter: Boolean,
        val width: Double,
    ) : ProbeAnswer

    data class ShownName(
        val name: FieldName,
        val icons: Int,
        val longNames: LongNames,
        val cellKey: String,
        val lines: List<String>,
    ) : ProbeAnswer

    data class ShortOf(
        val name: FieldName,
        val sizePx: Double,
        val maxW: Double,
        val text: String,
    ) : ProbeAnswer
}

/**
 * Every answer of the field a language run asked for, each once, in the order asked. [probe]
 * wraps the probe of one context so that its answers land here.
 */
class ProbeAnswers {
    private val kept = LinkedHashSet<ProbeAnswer>()

    val answers: List<ProbeAnswer> get() = kept.toList()

    fun probe(inner: FieldProbe): FieldProbe = object : FieldProbe {
        override fun chipWidth(word: String, of: Int, sizePx: Int, meter: Boolean): Double =
            inner.chipWidth(word, of, sizePx, meter).also {
                kept += ProbeAnswer.ChipWidth(word, of, sizePx, meter, it)
            }

        override fun shownName(
            name: FieldName,
            icons: Int,
            longNames: LongNames,
            cellKey: String,
        ): List<String> = inner.shownName(name, icons, longNames, cellKey).also {
            kept += ProbeAnswer.ShownName(name, icons, longNames, cellKey, it)
        }

        override fun shortOf(name: FieldName, sizePx: Double, maxW: Double): String =
            inner.shortOf(name, sizePx, maxW).also {
                kept += ProbeAnswer.ShortOf(name, sizePx, maxW, it)
            }
    }
}
