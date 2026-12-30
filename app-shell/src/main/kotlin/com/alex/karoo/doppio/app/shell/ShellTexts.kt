package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.ui.KitTexts
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.kit.sentenceCase
import java.util.Locale

/**
 * The kit's words over the app's texts [t], in the app language. The back pill's word and its
 * spoken label are both `Back`; there is no Close word.
 */
class ShellTexts(private val t: Strings) : KitTexts {
    private val locale: Locale = Locale.forLanguageTag(t.lang.value)

    override fun pill(word: PillWord): String = t[PillWords.text(word)]

    override val back: String get() = t[StringIds.BACK]
    override val backSpoken: String get() = t[StringIds.BACK]
    override val on: String get() = t[StringIds.ON]
    override val off: String get() = t[StringIds.OFF]
    override val selected: String get() = t[StringIds.STATE_SELECTED]
    override val stateOn: String get() = t[StringIds.STATE_ON]
    override val stateOff: String get() = t[StringIds.STATE_OFF]
    override val expanded: String get() = t[StringIds.STATE_EXPANDED]
    override val collapsed: String get() = t[StringIds.STATE_COLLAPSED]
    override val shownAlone: String get() = t[StringIds.STATE_SHOWN_ALONE]
    override val showAllCategories: String get() = t[StringIds.SHOW_ALL_CATEGORIES_LABEL]

    override fun positionOption(k: Int, n: Int): String = t.format(StringIds.POSITION_OPTION, k, n)

    override fun positionOptionIn(k: Int, n: Int, group: String): String =
        t.format(StringIds.POSITION_OPTION_IN, k, n, group)

    override fun positionOptionGroup(k: Int, n: Int, group: String): String =
        t.format(StringIds.POSITION_OPTION_GROUP, k, n, group)

    override fun positionLanguage(k: Int, n: Int): String =
        t.format(StringIds.POSITION_LANGUAGE, k, n)

    override fun positionColour(k: Int, n: Int): String = t.format(StringIds.POSITION_COLOUR, k, n)

    override fun positionCategory(k: Int, n: Int): String =
        t.format(StringIds.POSITION_CATEGORY, k, n)

    override fun pageOf(group: String, k: Int, n: Int): String =
        t.format(StringIds.PAGE_DOTS_LABEL, group, k, n)

    override fun versionOf(name: String): String = t.format(StringIds.VERSION_LINE, name)

    override fun joinComma(a: String, b: String): String = t.format(StringIds.JOIN_COMMA, a, b)

    override fun joinPeriod(a: String, b: String): String = t.format(StringIds.JOIN_PERIOD, a, b)

    override fun upper(text: String): String = text.uppercase(locale)

    /** The title with its first letter kept, the rest in lower case, the app's name as written. */
    override fun titleSpoken(title: String): String {
        val name = t[StringIds.DOPPIO]
        return sentenceCase(title).replace(Regex(Regex.escape(name), RegexOption.IGNORE_CASE), name)
    }
}

/** The string id of the word of each [PillWord]. */
object PillWords {
    fun text(word: PillWord): StringId = when (word) {
        PillWord.OPEN -> StringIds.OPEN
        PillWord.SELECT -> StringIds.SELECT
        PillWord.FILTER -> StringIds.FILTER
        PillWord.TURN_ON -> StringIds.TURN_ON
        PillWord.TURN_OFF -> StringIds.TURN_OFF
        PillWord.SHOW_ALL -> StringIds.SHOW_ALL
        PillWord.COLLAPSE -> StringIds.COLLAPSE
        PillWord.EXPAND -> StringIds.EXPAND
        PillWord.CLEAR -> StringIds.CLEAR
        PillWord.DELETE -> StringIds.DELETE
        PillWord.SETUP -> StringIds.PILL_SETUP
        PillWord.HOME -> StringIds.HOME
        PillWord.CHANGE -> StringIds.CHANGE
    }
}
