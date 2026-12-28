package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.LangIds
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.UpdatePages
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
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.optionList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `langNew`, Two new languages (KE-205), one of the [UpdatePages]: tells a rider who is
 * set up already that Doppio speaks French and Italian, and offers both. An eyebrow with the
 * version is in place of the dots, and there is no Skip.
 *
 * - The picture is two riders in black, one with the French and one with the Italian flag on the
 *   sleeve. It is the same in every theme colour.
 * - Its rows are the language the rider had and under it the new ones; the one in effect is ticked
 *   and has the focus. So Next alone keeps everything as it is.
 * - A pick applies at once, as on Language: the page then speaks the new language, and the focus
 *   moves to the static pill. The row of the language the rider had stays first, so that a pick
 *   made by mistake can be taken back. The page remembers that language in its view
 *   ([com.alex.karoo.doppio.ui.ViewState.before]) from the first pick on. A rider who left the page
 *   and came back to it in a new language, or whose Karoo speaks one, has the Karoo's language
 *   there, or English ([own]).
 */
object NewLanguagesScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val now = ctx.t.lang
        val before = LanguageTableGen.rows.firstOrNull { it.id.value == ctx.view.before }
        val had = before?.id ?: own(ctx)
        return firstRunPage(
            ctx,
            skip = null,
            next = UpdatePages.next(ctx),
            start = stopOf(now),
            back = !ctx.root,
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

    /** The language in effect, or one the rider may have had before it, while it is a new one. */
    private fun own(ctx: BuildCtx): Lang =
        listOfNotNull(ctx.t.lang, ctx.env.systemLang).firstOrNull { it !in NEW } ?: LangIds.EN

    /** The language the rider [had], and the new ones. */
    private fun Column<BuildCtx>.rows(ctx: BuildCtx, now: Lang, had: Lang) {
        val offered = listOf(had) + NEW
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
