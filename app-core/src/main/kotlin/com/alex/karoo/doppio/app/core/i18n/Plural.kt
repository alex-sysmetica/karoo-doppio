// STUB: owned by G2
package com.alex.karoo.doppio.app.core.i18n

import com.alex.karoo.doppio.app.core.model.Lang

/** The plural rule per language. */
object Plural {
    /** The plural category of [n] in [lang]. The return type is provisional. */
    fun category(lang: Lang, n: Int): String = "other"
}
