package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Lang

/**
 * The one rule for the two languages that are live at once: the app language and the
 * field-names language. `system` is the Karoo's language tag as the process sees it. No other
 * class compares language tags, and no answer is a [Lang] outside the five of [StringTables].
 */
object LangRule {
    /** The picked language, else the Karoo's when it is one of the five, else English. */
    fun app(app: AppSettings, system: String): Lang =
        app.language?.takeIf { it in StringTables.langs } ?: of(system) ?: StringTables.english

    /** English while Field names in English is on, else [app]. */
    fun field(app: AppSettings, system: String): Lang =
        if (app.fieldNamesEnglish) StringTables.english else app(app, system)

    /**
     * The tag as one of the five languages, else `null`: the text before the first `-` or `_`,
     * lower-cased. `uk-UA` gives `uk`, `en-US` gives `en`.
     */
    fun of(tag: String): Lang? {
        val part = tag.substringBefore('-').substringBefore('_').lowercase()
        return StringTables.langs.firstOrNull { it.value == part }
    }
}
