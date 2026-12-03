package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.shell.FieldProbe

/**
 * The answers of one line's [ScreenLine.probe], replayed. A question the line does not hold throws
 * [FixtureMiss]. [names] is the table the line's field names come from: an answer holds a name's
 * id, a question its texts.
 */
class FixtureFieldProbe(private val line: ScreenLine, private val names: FieldNames) : FieldProbe {
    override fun chipWidth(word: String, of: Int, sizePx: Int, meter: Boolean): Double =
        line.probe.chipWidth
            .firstOrNull {
                it.word == word && it.of == of && it.sizePx == sizePx && it.meter == meter
            }
            ?.width
            ?: miss("chipWidth(\"$word\", of $of, $sizePx px, meter $meter)")

    override fun shownName(
        name: FieldName,
        icons: Int,
        longNames: LongNames,
        cellKey: String,
    ): List<String> = line.probe.shownName
        .firstOrNull {
            names.name(it.name) == name && it.icons == icons && it.longNames == longNames &&
                it.cellKey == cellKey
        }
        ?.lines
        ?: miss("shownName(\"${name.full}\", $icons icons, $longNames, $cellKey)")

    override fun shortOf(name: FieldName, sizePx: Double, maxW: Double): String =
        line.probe.shortOf
            .firstOrNull {
                names.name(it.name) == name && it.sizePx == sizePx && it.maxW == maxW
            }
            ?.text
            ?: miss("shortOf(\"${name.full}\", $sizePx px, $maxW px)")

    private fun miss(question: String): Nothing =
        throw FixtureMiss("${line.where} has no probe answer for $question")
}
