package com.alex.karoo.doppio.ui

/**
 * The few words the kit itself needs, in the app's language. The kit holds no string table:
 * every other text arrives finished in an element.
 *
 * The state words, the position templates and the joins are what the kit's spoken-text builders
 * (`ui.kit.Speak`) and blocks put together, so one kind of control is spoken the same way on
 * every screen. A position is counted from 1.
 */
interface KitTexts {
    /** The action pill's word for [word]. */
    fun pill(word: PillWord): String

    /** The back pill's word. */
    val back: String

    /** The back pill's spoken label. */
    val backSpoken: String

    /** The toggle's word while on. */
    val on: String

    /** The toggle's word while off. */
    val off: String

    /** The spoken state of a picked option. */
    val selected: String

    /** The spoken state of a switch that is on. */
    val stateOn: String

    /** The spoken state of a switch that is off. */
    val stateOff: String

    /** The spoken state of an open section header. */
    val expanded: String

    /** The spoken state of a folded section header. */
    val collapsed: String

    /** The spoken state of the category chip that is the filter. */
    val shownAlone: String

    /** The spoken label of the ✕ chip that shows all categories. */
    val showAllCategories: String

    /** `option k of n`. */
    fun positionOption(k: Int, n: Int): String

    /** `option k of n in group`: an option of the setting or control [group]. */
    fun positionOptionIn(k: Int, n: Int, group: String): String

    /** `option k of n, group`: an option of the section [group]. */
    fun positionOptionGroup(k: Int, n: Int, group: String): String

    /** `language k of n`. */
    fun positionLanguage(k: Int, n: Int): String

    /** `colour k of n`. */
    fun positionColour(k: Int, n: Int): String

    /** `category k of n`. */
    fun positionCategory(k: Int, n: Int): String

    /** The spoken label of the page dots: page [k] of [n] of the group [group]. */
    fun pageOf(group: String, k: Int, n: Int): String

    /** The spoken label of the app's version [name]. */
    fun versionOf(name: String): String

    /** Two parts of one spoken label, joined as a list: `a, b`. */
    fun joinComma(a: String, b: String): String

    /** Two parts of one spoken label, joined as two sentences: `a. b`. */
    fun joinPeriod(a: String, b: String): String

    /** [text] in capitals, as the app's language writes them: a section's name on its band. */
    fun upper(text: String): String

    /** The spoken label of a title bar that shows [title] in capitals. */
    fun titleSpoken(title: String): String
}
