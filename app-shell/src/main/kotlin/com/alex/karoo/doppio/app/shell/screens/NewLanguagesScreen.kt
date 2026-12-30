package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.asksNight
import com.alex.karoo.doppio.app.shell.asksVoice
import com.alex.karoo.doppio.app.shell.blocks.LANGUAGE_GAP
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.blocks.SETUP_DESC
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedHeading
import com.alex.karoo.doppio.app.shell.blocks.grownText
import com.alex.karoo.doppio.app.shell.blocks.languageItem
import com.alex.karoo.doppio.app.shell.blocks.newInEyebrow
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.optionList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `langNew`, Two new languages (KE-205): tells a rider who is set up already, after
 * the update that brought them, that Doppio speaks French and Italian, and offers both. It stands
 * alone, as `voiceNew` does: an eyebrow with the version in place of the dots, no Skip and no back
 * pill.
 *
 * - The picture is two riders in black, one with the French and one with the Italian flag on the
 *   sleeve. It is the same in every theme colour.
 * - Its rows are the language the rider has, which is ticked and has the focus, and under it the
 *   new ones. So Next alone keeps everything as it is.
 * - A pick applies at once, as on Language: the page then speaks the new language, and the focus
 *   moves to the static pill. The row of the language the rider had stays first, so that a pick
 *   made by mistake can be taken back. The page remembers that language in its view
 *   ([com.alex.karoo.doppio.ui.ViewState.before]) from the first pick on.
 * - The static pill goes on to Light or dark app? or to How should Doppio talk?, the first of them
 *   that is still to be asked, else to Home.
 *
 * **Nothing opens this page yet**: no start asks for it, and nothing stores that it was shown.
 */
object NewLanguagesScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val now = ctx.t.lang
        val had = LanguageTableGen.rows.firstOrNull { it.id.value == ctx.view.before }?.id ?: now
        return firstRunPage(
            ctx,
            skip = null,
            next = next(ctx),
            start = stopOf(now),
            back = false,
            version = null,
        ) {
            newInEyebrow()
            put(
                Picture(
                    id = ElementId("ill"),
                    rect = PICTURE,
                    picture = PictureIds.NEW_LANGUAGES.ref(),
                    radius = Dims.PICTURE_RADIUS,
                    animated = false,
                ),
            )
            fixedHeading("h", HEADING, TextStyle.H2, ctx.t[StringIds.LANG_NEW_HEADING])
            val desc = grownText("desc", ctx.t[StringIds.LANG_NEW_DESC], DESC)
            y = desc + LIST_ABOVE
            rows(ctx, now, had)
            val note = introRect(y + NOTE_ABOVE, 0.0)
            y = grownText("note", ctx.t[StringIds.LANG_NEW_LATER], note)
        }
    }

    /** The language the rider [had], unless it is a new one itself, and the new languages. */
    private fun Column<BuildCtx>.rows(ctx: BuildCtx, now: Lang, had: Lang) {
        val offered = listOf(had).filter { it !in NEW } + NEW
        optionList(
            this,
            offered.mapIndexed { i, lang ->
                val def = LanguageTableGen.rows.first { it.id == lang }
                val at = ctx.texts.positionLanguage(i + 1, offered.size)
                languageItem(ctx, stopOf(lang).id, def, selected = lang == now, at) { c ->
                    if (lang != now) c.editor.app { it.copy(language = lang) }
                    Outcome(focus = NEXT, view = c.view.copy(before = had.value))
                }
            },
            LANGUAGE_GAP,
        )
    }

    private fun next(ctx: BuildCtx): NextPill<BuildCtx> {
        val page = when {
            ctx.asksNight -> ScreenId.NIGHT_NEW
            ctx.asksVoice -> ScreenId.VOICE_NEW
            else -> null
        }
        return if (page != null) {
            NextPill(ctx.t[StringIds.NEXT], MarkIds.NEXT) { Outcome(go = Route(page)) }
        } else {
            NextPill(ctx.t[StringIds.HOME], MarkIds.HOME) { Outcome(reset = Route(ScreenId.HOME)) }
        }
    }

    private fun stopOf(lang: Lang) = StopId(if (lang in NEW) "new-${lang.value}" else "had")

    /** The languages the update brought, in the order of the language list. */
    internal val NEW = listOf(LangIds.FR, LangIds.IT)

    /** The picture under the eyebrow, then the heading and its line, as far apart as on `lang`. */
    private val PICTURE = introRect(60.0, 200.0)
    private val HEADING = introRect(PICTURE.y + PICTURE.h + 8, 40.0)
    private val DESC = SETUP_DESC.copy(y = HEADING.y + HEADING.h)
    private const val LIST_ABOVE = 14.0
    private const val NOTE_ABOVE = 6.0
}
