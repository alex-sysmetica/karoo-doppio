package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.CaptureCard
import com.alex.karoo.doppio.app.shell.CaptureCardGeometry
import com.alex.karoo.doppio.app.shell.CaptureItem
import com.alex.karoo.doppio.app.shell.PhoneLinks
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.PageButton
import com.alex.karoo.doppio.app.shell.blocks.buttonLinks
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines

/**
 * The screen `shotDelete` (KE-238), opened by Delete on the page of a screenshot or video, or by
 * the bin beside ● while several are marked on Screenshots: the pictures of the captures that
 * `Route.link` names, the first three of them, and whether to delete them all. Keep has the focus;
 * both go back, and past the page of a single one when none is left for it.
 */
object ShotDeleteScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val ids = PhoneLinks.idsOf(ctx.route.link)
        val shots = ctx.env.captures.filter { it.id in ids }
        val many = shots.size > 1
        val title = if (many) {
            ctx.t.format(StringIds.SHOTS_DELETE_MANY, shots.size.toString())
        } else {
            ctx.t[StringIds.SHOTS_DELETE_ASK]
        }
        return menuPage(ctx, ctx.texts.upper(title), Dims.TEXT_TOP) {
            pictures(ctx, shots)
            val text = if (many) StringIds.SHOTS_DELETE_MANY_NOTE else StringIds.SHOTS_DELETE_NOTE
            val note = Lines.split(
                ctx.t[text],
                TextStyle.BODY,
                Dims.COL_W.toDouble(),
                ctx.measure,
            )
            add(
                Text(
                    id = ElementId("note"),
                    rect = Column.rect(Heights.text(TextStyle.BODY, note.size)),
                    style = TextStyle.BODY,
                    lines = note,
                    align = TextAlign.CENTER,
                ),
                GAP,
            )
            val keep = ctx.t[if (many) StringIds.WEB_KEEP_MANY else StringIds.PHONE_KEEP]
            val delete = ctx.t[StringIds.SHOTS_DELETE]
            buttonLinks(
                this,
                listOf(
                    PageButton("keep", keep, PillWord.SELECT, null) { Outcome(pop = 1) },
                    PageButton("delete", delete, PillWord.DELETE, MarkIds.BIN) { c ->
                        ids.forEach(c.deleteShot)
                        val left = c.env.captures.size > shots.size
                        Outcome(pop = 1, drop = { !left && (it as Route).screen == ScreenId.SHOT })
                    },
                ),
            )
        }
    }

    /** One of them large with its time, or up to three side by side. */
    private fun Column<BuildCtx>.pictures(ctx: BuildCtx, shots: List<CaptureItem>) {
        val shown = shots.take(SHOWN)
        if (shown.isEmpty()) return
        val alone = shown.singleOrNull()
        val w = if (alone != null) CARD_W else SMALL_W
        val h = CaptureCardGeometry.height(w, label = alone != null)
        val x = (Dims.SCREEN_W - shown.size * (w + GAP) + GAP) / 2
        shown.forEachIndexed { i, shot ->
            put(
                CaptureCard(
                    id = ElementId("shot$i"),
                    rect = RectPx(x + i * (w + GAP), y, w, h),
                    capture = shot.id,
                    length = shot.length.takeIf { shot.video },
                    label = alone?.label(ctx.t.lang, ctx.env.clock24h),
                ),
            )
        }
        y += h + GAP
    }

    private const val SHOWN = 3

    /** So the buttons end above where the page of the one capture has its own Delete. */
    private const val CARD_W = 228.0
    private const val SMALL_W = 134.0
    private const val GAP = 14
}
