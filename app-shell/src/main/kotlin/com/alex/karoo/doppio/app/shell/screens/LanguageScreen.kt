package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.languageList
import com.alex.karoo.doppio.app.shell.keepLanguage
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.ceil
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
                heading(ctx.t[StringIds.LANG_HEADING], ctx.t[StringIds.LANG_HEADING_LABEL])
                fixedText("desc", TextStyle.SMALL, ctx.t[StringIds.LANG_DESC], DESC)
                y = LIST_Y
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

    /** The list under the heading and its line. */
    private const val LIST_Y = 154.0
}

// The texts the setup pages share: the heading and the line under it, each placed in the
// design's box. The heading keeps its box; the line grows with its lines (`Column.growBody`).

/** A setup page's line under the heading: 26 high at y 114. */
internal val DESC = RectPx(Dims.COL_X.toDouble(), 114.0, Dims.COL_W.toDouble(), 26.0)

/** The heading of a setup page, `h`, at the top of the body, and [spoken] as its label. */
internal fun Column<BuildCtx>.heading(text: String, spoken: String = text) =
    fixedText("h", TextStyle.H2, text, HEADING, Speak.heading(spoken))

/**
 * A text in the box the design draws for it, split at the box's width by the line breaker. Body
 * and small text then take the room their lines need and move what is under them
 * ([Column.growBody]); a text of any other style keeps the box as it is, whatever the lines.
 */
internal fun Column<BuildCtx>.fixedText(
    id: String,
    style: TextStyle,
    text: String,
    rect: RectPx,
    spoken: Spoken? = null,
) {
    val lines = Lines.split(text, style, rect.w, ui.measure)
    put(Text(ElementId(id), rect, style = style, lines = lines, spoken = spoken))
}

/**
 * A small text in [rect], as high as its lines are at once, so that what is under it knows its
 * room and `Column.growBody` moves nothing. Returns its bottom.
 */
internal fun Column<BuildCtx>.grownText(id: String, text: String, rect: RectPx): Double {
    val lines = Lines.split(text, TextStyle.SMALL, rect.w, ui.measure)
    val h = max(rect.h, ceil(TextStyle.SMALL.pitchPx * lines.size))
    put(Text(ElementId(id), rect.copy(h = h), style = TextStyle.SMALL, lines = lines))
    return rect.y + h
}

private val HEADING =
    RectPx(Dims.COL_X.toDouble(), Dims.INTRO_TOP.toDouble(), Dims.COL_W.toDouble(), 40.0)
