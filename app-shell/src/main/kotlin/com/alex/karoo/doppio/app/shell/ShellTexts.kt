// STUB: owned by P2
package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.ui.KitTexts
import com.alex.karoo.doppio.ui.PillWord

/** The kit's words over the app's texts [t]. The stub answers "" for every member. */
class ShellTexts(private val t: Strings) : KitTexts {
    override fun pill(word: PillWord): String = ""
    override val back: String = ""
    override val backSpoken: String = ""
    override val on: String = ""
    override val off: String = ""
}
