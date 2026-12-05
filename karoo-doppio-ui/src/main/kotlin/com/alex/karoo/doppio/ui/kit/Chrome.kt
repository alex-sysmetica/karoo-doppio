package com.alex.karoo.doppio.ui.kit

import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.UiCtx
import kotlin.math.min

// The parts every page shares: the title bar, the back pill, and the widths of a segmented
// control's options.

/**
 * The title bar of a page: id `bar`, fixed, across the top. [title] as given, in capitals as the
 * app writes it; [spoken] its spoken heading, by default [sentenceCase] of it. A block passes
 * `ui.texts.titleSpoken(title)`.
 */
fun bar(title: String, spoken: String = sentenceCase(title)): TitleBar = TitleBar(
    id = ElementId("bar"),
    rect = RectPx(0.0, 0.0, Dims.SCREEN_W.toDouble(), Dims.BAR_H.toDouble()),
    fixed = true,
    text = title,
    spoken = Speak.heading(spoken),
)

/**
 * The back pill: id `back`, fixed, bottom left. Its word and spoken label come from
 * [UiCtx.texts]; the word shows under the mark only with [UiCtx.buttonText]. Never a stop: what
 * ◀ does is the page's `onBack`, or the engine's rule when it has none.
 */
fun back(ui: UiCtx): Pill = Pill(
    id = ElementId("back"),
    rect = RectPx(0.0, Dims.PILL_Y.toDouble(), Dims.PILL.toDouble(), Dims.PILL.toDouble()),
    fixed = true,
    side = PillSide.BACK,
    word = ui.texts.back,
    showWord = ui.buttonText,
    icon = MarkIds.BACK,
    isStatic = false,
    spoken = Speak.button(ui.texts.backSpoken),
)

/** [text] with its first character kept and the rest in lower case: `House blends`. */
fun sentenceCase(text: String): String {
    if (text.isEmpty()) return text
    val first = Character.charCount(text.codePointAt(0))
    return text.substring(0, first) + text.substring(first).lowercase()
}

/**
 * The widths of a segmented control's [options] in the [room] inside its box (its width less
 * [Dims.SEG_INSET] at each side and [Dims.SEG_GAP] between two options).
 *
 * The options share the room equally; one whose word, measured in [TextStyle.SEGMENT], needs
 * more than its share takes its word plus [Dims.SEG_PAD] at each side, and the others share the
 * rest. When the words together are too long for that, the padding is what is left, the same on
 * every side. Words are measured bold, as a picked option draws them, so a pick never moves the
 * others.
 */
fun segWidths(options: List<String>, room: Double, measure: TextMeasure): List<Double> {
    val need = options.map { measure.width(it, TextStyle.SEGMENT) }
    val sum = need.fold(0.0) { a, b -> a + b }
    val pad = min(Dims.SEG_PAD.toDouble(), (room - sum) / (2 * options.size))
    val least = need.map { it + 2 * pad }
    val fixed = LinkedHashSet<Int>()
    while (true) {
        val left = room - fixed.fold(0.0) { a, k -> a + least[k] }
        val n = options.size - fixed.size
        val even = if (n > 0) left / n else 0.0
        val over = least.indices.firstOrNull { it !in fixed && least[it] > even + OVER_EVEN }
        if (over == null || n == 0) {
            return least.indices.map { if (it in fixed) least[it] else even }
        }
        fixed += over
    }
}

/** How far over its equal share an option's word may reach before it takes its own width. */
private const val OVER_EVEN = 0.01
