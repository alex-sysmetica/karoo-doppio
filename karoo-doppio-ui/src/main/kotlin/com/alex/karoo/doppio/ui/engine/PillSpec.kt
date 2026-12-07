package com.alex.karoo.doppio.ui.engine

import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.UiCtx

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

/**
 * The pill of [word] in the context [ui]: the word's own mark, its text from the app's words,
 * drawn with the app's Text on buttons switch. The text is filled also while it is not drawn.
 */
internal fun pillOf(word: PillWord, ui: UiCtx): PillSpec =
    PillSpec(word, word.mark, ui.texts.pill(word), ui.buttonText)
