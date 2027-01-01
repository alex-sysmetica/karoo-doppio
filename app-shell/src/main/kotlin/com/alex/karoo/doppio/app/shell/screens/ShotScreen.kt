package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.CaptureItem
import com.alex.karoo.doppio.app.shell.CaptureStage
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
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Swipe
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `shot` (KE-238), opened by a card on Screenshots: that screenshot or video, large,
 * which of them it is as the title, when it was made, Share and Delete. A finger that goes
 * sideways, or the signs beside the picture, go on to the next; a press on a video plays it. Share
 * opens its QR code ([PhoneScreen]), Delete asks first ([ShotDeleteScreen]).
 *
 * The one that `Route.link` names is where it begins. From then on `ViewState.example` is the id of
 * the one that is shown, `before` the id of the one to show once that is deleted, and `picked` holds
 * the video that plays.
 */
object ShotScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val shots = ctx.env.captures
        val opened = PhoneLinks.idsOf(ctx.route.link).firstOrNull()
        val at = listOf(ctx.view.example ?: opened, ctx.view.before)
            .firstNotNullOfOrNull { id -> shots.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
            ?: 0
        val shot = shots.getOrNull(at)
        val title = if (shots.size > 1) "${at + 1} / ${shots.size}" else ctx.t[StringIds.SHOTS]
        val before = shots.getOrNull(at - 1)
        val after = shots.getOrNull(at + 1)
        val frame = menuPage(ctx, ctx.texts.upper(title), Dims.BAR_H) {
            if (shot == null) return@menuPage
            stage(ctx, shot, before, after)
            val label = shot.label(ctx.t.lang, ctx.env.clock24h)
            put(
                Text(
                    id = ElementId("when"),
                    rect = RectPx(Dims.COL_X.toDouble(), WHEN_Y, Dims.COL_W.toDouble(), WHEN_H),
                    style = TextStyle.CAPTION,
                    lines = listOf(label),
                    align = TextAlign.CENTER,
                ),
            )
            y = BUTTONS_Y
            buttons(ctx, shot, after ?: before)
        }
        val swipe = Swipe<BuildCtx>(
            STAGE,
            next = after?.let { to -> { showing(to) } },
            previous = before?.let { to -> { showing(to) } },
        )
        return frame.copy(swipe = swipe.takeIf { shot != null })
    }

    /** The page with [shot] on it. The focus stays on the sign that was pressed. */
    private fun showing(shot: CaptureItem) = Outcome(view = ViewState(example = shot.id))

    private fun Column<BuildCtx>.stage(
        ctx: BuildCtx,
        shot: CaptureItem,
        before: CaptureItem?,
        after: CaptureItem?,
    ) {
        val plays = shot.id in ctx.view.picked.orEmpty()
        put(
            CaptureStage(
                id = STAGE,
                rect = RectPx(0.0, STAGE_Y, Dims.SCREEN_W.toDouble(), STAGE_H),
                capture = shot.id,
                length = shot.length.takeIf { shot.video },
                before = before?.id,
                after = after?.id,
                playing = plays,
                animated = ctx.env.animate,
            ),
        )
        if (before != null) side("before", before, ctx.t[StringIds.WEB_NEWER])
        if (shot.video) {
            val label = "${ctx.t[StringIds.WEB_VIDEO]} ${shot.length}"
            stop(
                Stop(
                    id = StopId("play"),
                    element = STAGE,
                    pill = PillWord.OPEN,
                    spoken = Speak.switch(ctx, label, on = plays),
                    press = {
                        val playing = if (plays) null else setOf(shot.id)
                        Outcome(view = ViewState(example = shot.id, picked = playing))
                    },
                ),
            )
        }
        if (after != null) side("after", after, ctx.t[StringIds.WEB_OLDER])
        start = StopId(if (after != null) "after" else "share")
    }

    /** The sign beside the picture that goes on [to] another one. */
    private fun Column<BuildCtx>.side(id: String, to: CaptureItem, label: String) = stop(
        Stop(
            id = StopId(id),
            element = STAGE,
            pill = PillWord.OPEN,
            spoken = Speak.button(label),
            press = { showing(to) },
        ),
    )

    /** [then]: the one that takes the place of [shot] when it is deleted. */
    private fun Column<BuildCtx>.buttons(ctx: BuildCtx, shot: CaptureItem, then: CaptureItem?) {
        val link = PhoneLinks.shot(shot.id)
        val share = ctx.t[StringIds.SHOTS_SHARE]
        val delete = ctx.t[StringIds.SHOTS_DELETE]
        buttonLinks(
            this,
            listOf(
                PageButton("share", share, PillWord.OPEN, MarkIds.SHARE) {
                    Outcome(go = Route(ScreenId.PHONE, link = link))
                },
                PageButton("delete", delete, PillWord.DELETE, MarkIds.BIN) {
                    Outcome(
                        view = ViewState(example = shot.id, before = then?.id),
                        go = Route(ScreenId.SHOT_DELETE, link = link),
                    )
                },
            ),
        )
    }

    private val STAGE = ElementId("stage")
    private const val STAGE_Y = 64.0
    private const val STAGE_H = 498.0
    private const val WHEN_Y = 566.0
    private const val WHEN_H = 34.0
    private const val BUTTONS_Y = 604.0
}
