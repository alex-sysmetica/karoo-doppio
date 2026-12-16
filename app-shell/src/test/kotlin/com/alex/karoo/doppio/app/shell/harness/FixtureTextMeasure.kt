package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle

/**
 * A question the recording never asked, so no fixture holds the answer: the code lays out
 * something it did not lay out when the fixtures were recorded. Record them again.
 */
class FixtureMiss(message: String) : AssertionError(message)

/**
 * The text widths the recording measured in one run, replayed. A text it never measured in that
 * style throws [FixtureMiss]: the code under test lays out something the recorded code did not.
 * There is no fallback.
 *
 * [widths] is one `text-<lang>.json.gz`, [file] its name in a message.
 */
class FixtureTextMeasure(
    private val file: String,
    private val widths: Map<TextStyle, Map<String, Double>>,
) : TextMeasure {
    /**
     * [lang] is the language of the run, [ScreenLine.lang]. It is not always the language the
     * page shows: the state `english` of a German run is measured there.
     */
    constructor(lang: Lang) : this(ScreenFixtures.textFile(lang), ScreenFixtures.widths(lang))

    override fun width(text: String, style: TextStyle): Double =
        widths[style]?.get(text) ?: throw FixtureMiss(
            "$file has no width of \"$text\" in $style: record again",
        )
}
