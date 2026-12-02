// STUB: owned by P1
package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.PillWord

/**
 * The contextual action pill: the word, the mark and the text of what ● does on the focused
 * stop, whether the text is drawn, and its tone. The engine makes it from `Stop.pill`; the host
 * draws the text it is given. [text] is always the word; [showWord] (`UiCtx.buttonText`) decides
 * whether it is drawn under the mark.
 */
data class PillSpec(
    val word: PillWord,
    val icon: MarkId,
    val text: String,
    val showWord: Boolean,
    val tone: PillTone = PillTone.ACTION,
)
