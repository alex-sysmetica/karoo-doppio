package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.FieldProbe

/**
 * The field's answers of one language run ([ScreenFixtures.probe]), replayed. A question the run
 * never asked throws [FixtureMiss].
 */
class FixtureFieldProbe(private val lang: Lang) : FieldProbe {
    private val probe get() = ScreenFixtures.probe(lang)

    override fun chipWidth(word: String, of: Int, sizePx: Int, meter: Boolean): Double =
        probe.chipWidth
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
    ): List<String> = probe.shownName
        .firstOrNull {
            it.name == name && it.icons == icons && it.longNames == longNames &&
                it.cellKey == cellKey
        }
        ?.lines
        ?: miss("shownName(\"${name.full}\", $icons icons, $longNames, $cellKey)")

    override fun shortOf(name: FieldName, sizePx: Double, maxW: Double): String =
        probe.shortOf
            .firstOrNull { it.name == name && it.sizePx == sizePx && it.maxW == maxW }
            ?.text
            ?: miss("shortOf(\"${name.full}\", $sizePx px, $maxW px)")

    private fun miss(question: String): Nothing = throw FixtureMiss(
        "${ScreenFixtures.textFile(lang)} has no probe answer for $question: record again",
    )
}
