// STUB: owned by G2
package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.Lang

/**
 * The one rule for the two languages that are live at once: the app language and the
 * field-names language. [system] is the Karoo's language tag as the process sees it.
 */
object LangRule {
    /** The picked language, else the Karoo's when it is one of the five, else English. */
    fun app(app: AppSettings, system: String): Lang = Lang("en")

    /** English while Field names in English is on, else [app]. */
    fun field(app: AppSettings, system: String): Lang = Lang("en")

    /** The tag as one of the five languages, else `null`. The stub answers `null`. */
    fun of(tag: String): Lang? = null
}
