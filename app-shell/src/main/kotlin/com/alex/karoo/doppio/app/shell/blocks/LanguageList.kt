package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.SwitchBox
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.optionList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.ceil

/**
 * The language list of `lang` and `langSet`: the five languages `L0` … `L4` through the kit's
 * [optionList], the switch Field names in English `sEn` and its help `sEnH`.
 *
 * The picked language is the one the app speaks now. A pick of another applies at once; with
 * [wizard] the focus moves to `next`, else it stays. While English is picked, `sEn` is greyed and
 * no stop, and a tap on it says why.
 */
fun languageList(col: Column<BuildCtx>, wizard: Boolean) {
    val ctx = col.ctx
    val current = ctx.t.lang
    val rows = LanguageTableGen.rows
    optionList(
        col,
        rows.mapIndexed { i, def ->
            val id = ElementId("L$i")
            val selected = def.id == current
            val name = ctx.t[def.name]
            // One line, never two (owner, 2026-12-08, KE-105): the native name, and on its line
            // at the right, before the tick, its name in the app language in small text, left
            // out where the two would not fit side by side.
            val title = listOf(def.nativeName)
            val room = SUB_W - ctx.measure.width(def.nativeName, TextStyle.TITLE) - ASIDE_GAP
            val fits = ctx.measure.width(name, TextStyle.SMALL) <= room
            val sub = if (selected || !fits) emptyList() else listOf(name)
            PickerItem(
                Option(
                    id = id,
                    rect = Column.rect(Heights.option(1, 0, OPTION_H), x = EDGE, w = EDGE_W),
                    variant = OptionVariant.LANGUAGE,
                    title = title,
                    sub = sub,
                    lead = null,
                    flag = def.flagSlot.ref(),
                    sample = emptyList(),
                    selected = selected,
                    enabled = true,
                ),
                Stop(
                    id = StopId(id.id),
                    element = id,
                    pill = if (selected) null else PillWord.SELECT,
                    spoken = Speak.option(
                        ctx,
                        if (selected) def.nativeName else ctx.texts.joinComma(def.nativeName, name),
                        selected,
                        ctx.texts.positionLanguage(i + 1, rows.size),
                    ),
                    press = { c ->
                        if (!selected) c.editor.app { it.copy(language = def.id) }
                        if (wizard) Outcome(focus = NEXT) else null
                    },
                ),
            )
        },
        GAP,
    )

    val english = current == LangIds.EN
    val on = english || ctx.ui.app.fieldNamesEnglish
    val label = ctx.t[StringIds.FIELD_NAMES_IN_ENGLISH_LABEL]
    val switch = ElementId("sEn")
    val switchTitle = Lines.split(
        ctx.t[StringIds.FIELD_NAMES_IN_ENGLISH],
        TextStyle.TITLE,
        SWITCH_TITLE_W,
        ctx.measure,
    )
    col.y += SWITCH_ABOVE
    col.add(
        SwitchBox(
            id = switch,
            rect = Column.rect(Heights.switchBox(switchTitle.size), x = SWITCH_X, w = SWITCH_W),
            title = switchTitle,
            on = on,
            enabled = !english,
            // No On / Off word: the title keeps one line in every language (owner, KE-105).
            toggleWord = "",
            spoken = if (english) {
                Speak.switch(ctx, label, on, ctx.t[StringIds.STATE_UNAVAILABLE_ENGLISH])
            } else {
                null
            },
        ),
        SWITCH_BELOW,
    )
    if (english) {
        val why = Said(StringIds.SAID_LANGUAGE_ALREADY_ENGLISH)
        col.touch(TouchTarget(switch) { Outcome(say = why) })
    } else {
        col.stop(
            Stop(
                id = StopId(switch.id),
                element = switch,
                pill = if (on) PillWord.TURN_OFF else PillWord.TURN_ON,
                spoken = Speak.switch(ctx, label, on),
                press = { c ->
                    c.editor.app { it.copy(fieldNamesEnglish = !it.fieldNamesEnglish) }
                    null
                },
            ),
        )
    }
    val help = ctx.t[StringIds.FIELD_NAMES_IN_ENGLISH_HELP]
    if (wizard && !col.scrolls()) {
        // The setup's page fits one screen: the help runs on into the band of the pills, full
        // width above the Next pill and short of it beside it (owner, 2026-12-08, KE-105). It
        // stays put, so the page does not scroll for it.
        val lines = besideNext(help, col.y, ctx)
        col.put(
            Text(
                id = ElementId("sEnH"),
                rect = RectPx(HELP_X, col.y, HELP_W, ceil(lines.size * TextStyle.BODY.pitchPx)),
                fixed = true,
                style = TextStyle.BODY,
                lines = lines,
            ),
        )
    } else {
        col.add(
            Text(
                id = ElementId("sEnH"),
                rect = Column.rect(HELP_H, x = HELP_X, w = HELP_W),
                style = TextStyle.BODY,
                lines = Lines.split(help, TextStyle.BODY, HELP_W, ctx.measure),
            ),
        )
    }
}

/**
 * [text]'s lines in body text from [top]: while a line ends above the Next pill's top it takes
 * as many words as fit [HELP_W] (not balanced, so the wide lines fill); the rest breaks, balanced,
 * at [BESIDE_NEXT_W], short of the pill and its ring. Text without spaces (Japanese) and a word
 * wider than the line break as the kit's line breaker breaks them.
 */
private fun besideNext(text: String, top: Double, ctx: BuildCtx): List<String> {
    val pitch = TextStyle.BODY.pitchPx
    val lines = mutableListOf<String>()
    var rest = text.trim()
    while (rest.isNotEmpty() && top + (lines.size + 1) * pitch <= Dims.PILL_Y) {
        val line = widestFirst(rest.substringBefore('\n'), ctx)
        if (line.isEmpty() || !rest.startsWith(line)) break
        lines += line
        rest = rest.removePrefix(line).trim()
    }
    if (rest.isNotEmpty()) lines += Lines.split(rest, TextStyle.BODY, BESIDE_NEXT_W, ctx.measure)
    return lines
}

/** The first line of [part] at [HELP_W]: as many of its words as fit, or the breaker's. */
private fun widestFirst(part: String, ctx: BuildCtx): String {
    val fits = { s: String -> ctx.measure.width(s, TextStyle.BODY) <= HELP_W }
    val words = part.split(' ')
    if (words.size < 2 || !fits(words.first())) {
        return Lines.split(part, TextStyle.BODY, HELP_W, ctx.measure).first()
    }
    var line = words.first()
    for (word in words.drop(1)) {
        val next = "$line $word"
        if (!fits(next)) break
        line = next
    }
    return line
}

/**
 * The language options and the switch: 12 px from either edge of the screen, as the Skip pill's
 * right end (owner, 2026-12-08, KE-105).
 */
private const val EDGE = 12.0
private const val EDGE_W = Dims.SCREEN_W - 2 * EDGE

/**
 * A language option: one line, 72 px high, the gap between two, the width of its title and the
 * name beside it (`456 − 20 − 52 − 16 − 56`: the edge and padding, the flag and its gap, the
 * tick's place), and the least room between the two.
 */
private const val OPTION_H = 72
private const val GAP = 8
private const val SUB_W = 312.0
private const val ASIDE_GAP = 16.0

/**
 * The switch, 4 px under the list, as wide as the options, 64 high or as high as its title needs
 * ([Heights.switchBox]), and its help 8 px under it.
 */
private const val SWITCH_ABOVE = 4
private const val SWITCH_X = EDGE
private const val SWITCH_W = EDGE_W
private const val SWITCH_BELOW = 8

/** The switch's title column: `456 − 2 × 18` less the toggle (66, no word) and the gap (16). */
private const val SWITCH_TITLE_W = 338.0

/** The help, in body text, clear of the switch's focus ring. */
private const val HELP_H = 92.0
private const val HELP_X = 30.0
private const val HELP_W = 420.0

/**
 * The help beside the Next pill: from [HELP_X] to 16 px short of the pill's ring
 * (`NEXT_X − RING − 16`).
 */
private const val BESIDE_NEXT_W = Dims.NEXT_X - Dims.RING - 16 - HELP_X
