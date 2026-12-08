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
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.SwitchBox
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.optionList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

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
            // The name in the app language stands on the title's line, at the right before the
            // tick (owner, 2026-12-08, KE-105): the title breaks in the room it leaves.
            val sub = if (selected) emptyList() else listOf(name)
            val aside = if (selected) 0.0 else ctx.measure.width(name, TextStyle.SUB) + ASIDE_GAP
            val title = Lines.split(def.nativeName, TextStyle.TITLE, SUB_W - aside, ctx.measure)
            PickerItem(
                Option(
                    id = id,
                    rect = Column.rect(Heights.option(title.size, 0, OPTION_H)),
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
            toggleWord = if (on) ctx.texts.on else ctx.texts.off,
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
    col.add(
        Text(
            id = ElementId("sEnH"),
            rect = Column.rect(HELP_H, x = HELP_X, w = HELP_W),
            style = TextStyle.BODY,
            lines = Lines.split(
                ctx.t[StringIds.FIELD_NAMES_IN_ENGLISH_HELP],
                TextStyle.BODY,
                HELP_W,
                ctx.measure,
            ),
        ),
    )
}

/**
 * A language option: its least height, one line (it grows with its title's lines,
 * [Heights.option]), the gap between two, the width of its title and the name beside it, and the
 * least room between the two.
 */
private const val OPTION_H = 72
private const val GAP = 8
private const val SUB_W = 288.0
private const val ASIDE_GAP = 16.0

/**
 * The switch, 4 px under the list, 448 wide from x 16, 64 high or as high as its title needs
 * ([Heights.switchBox]), and its help 8 px under it.
 */
private const val SWITCH_ABOVE = 4
private const val SWITCH_X = 16.0
private const val SWITCH_W = 448.0
private const val SWITCH_BELOW = 8

/** The switch's title column: `448 − 2 × 18` less the toggle (66), its word (36) and two gaps. */
private const val SWITCH_TITLE_W = 278.0

/** The help, in body text, clear of the switch's focus ring. */
private const val HELP_H = 92.0
private const val HELP_X = 34.0
private const val HELP_W = 412.0
