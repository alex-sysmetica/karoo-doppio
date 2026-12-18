package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.SETUP_DESC
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedText
import com.alex.karoo.doppio.app.shell.blocks.languageList
import com.alex.karoo.doppio.app.shell.blocks.setupHeading
import com.alex.karoo.doppio.app.shell.keepLanguage
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Dims
import kotlin.math.max

/**
 * The screens `lang` and `langSet`: the five languages and Field names in English, through
 * [languageList]. `lang` is the first page of the setup, without a back pill: ◀ alone acts. Its
 * Next keeps the language in effect as the picked one, marks the rider's kit as seen, which ends
 * the introduction's own colour, and goes on to `tint`. `langSet` is its Settings twin under a
 * title bar.
 *
 * Both start on the row of the app language in effect, the row the list selects: the picked
 * one when this build has it, else the Karoo's (its time zone's while it is in English, KE-112),
 * else English.
 */
object LanguageScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val start = startOf(ctx)
        return when (ctx.route.screen) {
            ScreenId.LANG -> firstRunPage(ctx, SkipKind.SETUP, next(ctx), start, back = false) {
                setupHeading(ctx.t[StringIds.LANG_HEADING], ctx.t[StringIds.LANG_HEADING_LABEL])
                fixedText("desc", SETUP_DESC, TextStyle.SMALL, ctx.t[StringIds.LANG_DESC])
                y = Dims.SETUP_CONTENT_Y.toDouble()
                languageList(this, wizard = true)
            }
            else -> menuPage<BuildCtx>(ctx, ctx.t[StringIds.BAR_LANGUAGE], Dims.TEXT_TOP) {
                languageList(this, wizard = false)
                this.start = start
            }
        }
    }

    private fun next(ctx: BuildCtx) =
        NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) { c ->
            c.keepLanguage()
            c.editor.state { it.copy(kitSeen = true) }
            // A debug build that starts on a later setup page comes back to it (KE-105).
            Outcome(go = Route(ScreenId.TINT))
        }

    /**
     * The row of the app language in effect, which [languageList] selects: the language of
     * [BuildCtx.t]. A stored language this build does not have is not in effect, so the start
     * never leaves the selected row.
     */
    private fun startOf(ctx: BuildCtx): StopId =
        StopId("L${max(0, LanguageTableGen.rows.indexOfFirst { it.id == ctx.t.lang })}")
}
