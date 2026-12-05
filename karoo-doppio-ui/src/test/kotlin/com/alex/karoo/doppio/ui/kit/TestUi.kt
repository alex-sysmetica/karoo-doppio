package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.KitTexts
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.UiCtx

// Hand-made inputs for the kit's tests: words that show where each one comes from, and text that
// is 10 px a character.

/** Every character 10 px wide. It records every text it is asked. */
class TenPx : TextMeasure {
    val asked = mutableListOf<String>()

    override fun width(text: String, style: TextStyle): Double {
        asked += text
        return text.codePointCount(0, text.length) * 10.0
    }
}

/** The kit's words, each telling its own name. */
object TestTexts : KitTexts {
    override fun pill(word: PillWord): String = "pill:${word.name}"
    override val back: String = "Back"
    override val backSpoken: String = "Go back"
    override val on: String = "On"
    override val off: String = "Off"
    override val selected: String = "selected"
    override val stateOn: String = "on"
    override val stateOff: String = "off"
    override val expanded: String = "expanded"
    override val collapsed: String = "collapsed"
    override val shownAlone: String = "alone"
    override val showAllCategories: String = "Show all categories"
    override fun positionOption(k: Int, n: Int): String = "option $k of $n"
    override fun positionOptionIn(k: Int, n: Int, group: String) = "option $k of $n in $group"
    override fun positionOptionGroup(k: Int, n: Int, group: String) = "option $k of $n, $group"
    override fun positionLanguage(k: Int, n: Int): String = "language $k of $n"
    override fun positionColour(k: Int, n: Int): String = "colour $k of $n"
    override fun positionCategory(k: Int, n: Int): String = "category $k of $n"
    override fun pageOf(group: String, k: Int, n: Int): String = "$group, page $k of $n"
    override fun versionOf(name: String): String = "Version $name"
    override fun joinComma(a: String, b: String): String = "$a, $b"
    override fun joinPeriod(a: String, b: String): String = "$a. $b"
    override fun upper(text: String): String = text.uppercase()
    override fun titleSpoken(title: String): String = "spoken:${sentenceCase(title)}"
}

/** A context of the kit alone. */
data class TestUi(
    override val screen: String = "test",
    override val measure: TextMeasure = TenPx(),
    override val texts: KitTexts = TestTexts,
    override val topButtonArrows: Boolean = false,
    override val buttonText: Boolean = false,
) : UiCtx
