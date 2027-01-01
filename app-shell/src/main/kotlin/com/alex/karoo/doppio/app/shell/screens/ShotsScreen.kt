package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.CaptureCard
import com.alex.karoo.doppio.app.shell.CaptureCardGeometry
import com.alex.karoo.doppio.app.shell.CaptureItem
import com.alex.karoo.doppio.app.shell.PhoneLinks
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.navItem
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TouchTarget
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `shots`, Screenshots (KE-238), opened by its row on Home: the row Show QR code, then
 * every screenshot and video that a tap on a field made, the newest first, two in a row. The row
 * opens a page with a QR code for all of them ([PhoneScreen]), a card its own page ([ShotScreen]).
 * Without any the page says how to make one.
 *
 * Several are deleted together: a finger held on a card begins to mark them (`ViewState.picked`).
 * The title then counts, a card marks or unmarks itself, the row marks all or none, and the pill
 * beside ● is a bin that asks about the marked ones ([ShotDeleteScreen]). ◀ ends it. No row or
 * card changes its height, so the page stays where the finger is.
 *
 * `ViewState.example` is the card that takes the focus when the one that had it is deleted.
 */
object ShotsScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val shots = ctx.env.captures
        val picked = picked(ctx, shots) ?: return menuPage(ctx, title(ctx), Dims.BAR_H) {
            if (shots.isEmpty()) {
                y = Dims.TEXT_TOP.toDouble()
                empty(ctx)
                return@menuPage
            }
            row(ctx, shots, code(ctx))
            cards(shots) { shot, at -> card(ctx, shot, shots.after(listOf(shot.id)), at) }
            ctx.view.example?.takeIf { it in shots.ids() }?.let { start = StopId(it) }
        }.copy(onGrey = true)

        val count = ctx.t.format(StringIds.WEB_PICKED, picked.size.toString())
        val frame = menuPage(
            ctx,
            ctx.texts.upper(count),
            Dims.BAR_H,
            onBack = { marks(null) },
            next = delete(ctx, picked, shots.after(picked)).takeIf { picked.isNotEmpty() },
        ) {
            row(ctx, shots, all(ctx, shots, picked))
            cards(shots) { shot, at -> markCard(ctx, shot, at, picked) }
        }
        return frame.copy(elements = frame.elements.map { closes(ctx, it) }, onGrey = true)
    }

    private fun title(ctx: BuildCtx) = ctx.texts.upper(ctx.t[StringIds.SHOTS])

    /**
     * The marked ones of [shots], in their order; `null` while none are being marked, and once all
     * that were marked are deleted.
     */
    private fun picked(ctx: BuildCtx, shots: List<CaptureItem>): List<String>? {
        val ids = ctx.view.picked ?: return null
        val here = shots.ids().filter { it in ids }
        return here.takeIf { shots.isNotEmpty() && (it.isNotEmpty() || ids.isEmpty()) }
    }

    /** The page with these marked; `null`: as it opens. */
    private fun marks(ids: Set<String>?) = Outcome(view = ViewState(picked = ids))

    /** The [item] over the cards, as high as the highest that can stand there. */
    private fun Column<BuildCtx>.row(
        ctx: BuildCtx,
        shots: List<CaptureItem>,
        item: PickerItem<BuildCtx>,
    ) {
        val all = listOf(code(ctx), all(ctx, shots, emptyList()), all(ctx, shots, shots.ids()))
        val row = item.element as Row
        val high = row.copy(rect = row.rect.copy(h = all.maxOf { it.element.rect.h }))
        rowList(this, listOf(item.copy(element = high)), gap = Dims.LIST_GAP)
    }

    private fun List<CaptureItem>.ids() = map { it.id }

    /** The next one that is there when [gone] are not, else the one before them. */
    private fun List<CaptureItem>.after(gone: List<String>): String? {
        val last = indexOfLast { it.id in gone }
        return drop(last + 1).firstOrNull()?.id ?: take(last).lastOrNull { it.id !in gone }?.id
    }

    private fun code(ctx: BuildCtx): PickerItem<BuildCtx> {
        val title = ctx.t[StringIds.SHOTS_QR]
        val sub = ctx.t[StringIds.SHOTS_QR_SUB]
        val label = ctx.texts.joinPeriod(title, sub)
        return navItem(ctx, "rQr", title, sub, label, RowSlots.QR.ref()) {
            Outcome(go = Route(ScreenId.PHONE, link = PhoneLinks.SHOTS))
        }
    }

    /** In place of [code], and as high: marks all of [shots], or none once all are. */
    private fun all(
        ctx: BuildCtx,
        shots: List<CaptureItem>,
        picked: List<String>,
    ): PickerItem<BuildCtx> {
        val every = picked.size == shots.size
        val title = ctx.t[if (every) StringIds.SHOTS_NONE else StringIds.SHOTS_ALL]
        val sub = ctx.t.format(StringIds.SHOTS_ALL_SUB, shots.size.toString())
        val icon = if (every) RowSlots.PICK_NONE else RowSlots.PICK
        val label = ctx.texts.joinPeriod(title, sub)
        return navItem(ctx, "rQr", title, sub, label, icon.ref(), action = true) {
            marks(if (every) emptySet() else shots.ids().toSet())
        }
    }

    /** [then]: the card for the focus when the [picked] ones are deleted. */
    private fun delete(ctx: BuildCtx, picked: List<String>, then: String?): NextPill<BuildCtx> =
        NextPill(ctx.t[StringIds.SHOTS_DELETE], MarkIds.BIN) {
            Outcome(
                view = ViewState(picked = picked.toSet(), example = then),
                go = Route(ScreenId.SHOT_DELETE, link = PhoneLinks.several(picked)),
            )
        }

    /** [e], but the back pill is a cross: it leaves the marks, not the page. */
    private fun closes(ctx: BuildCtx, e: Element): Element {
        if (e !is Pill || e.side != PillSide.BACK) return e
        val word = ctx.t[StringIds.WEB_CLOSE]
        return e.copy(word = word, icon = MarkIds.CLOSE, spoken = Speak.button(word))
    }

    /** The cards of [shots] in rows of two: [add] puts one where it is told. */
    private fun Column<BuildCtx>.cards(
        shots: List<CaptureItem>,
        add: Column<BuildCtx>.(CaptureItem, RectPx) -> Unit,
    ) = shots.chunked(COLUMNS).forEach { row ->
        val h = CaptureCardGeometry.height(CARD_W)
        row.forEachIndexed { i, shot ->
            add(shot, RectPx(Dims.LIST_GAP + i * (CARD_W + Dims.LIST_GAP), y, CARD_W, h))
        }
        y += h + Dims.LIST_GAP
    }

    private fun Column<BuildCtx>.empty(ctx: BuildCtx) {
        val lines = Lines.split(
            ctx.t[StringIds.SHOTS_EMPTY],
            TextStyle.BODY,
            Dims.COL_W.toDouble(),
            ctx.measure,
        )
        add(
            Text(
                id = ElementId("empty"),
                rect = Column.rect(Heights.text(TextStyle.BODY, lines.size)),
                style = TextStyle.BODY,
                lines = lines,
            ),
        )
    }

    private fun spoken(ctx: BuildCtx, shot: CaptureItem): String {
        val video = if (shot.video) ", ${ctx.t[StringIds.WEB_VIDEO]} ${shot.length}" else ""
        return shot.label(ctx.t.lang, ctx.env.clock24h) + video
    }

    private fun cardOf(ctx: BuildCtx, shot: CaptureItem, at: RectPx) = CaptureCard(
        id = ElementId(shot.id),
        rect = at,
        capture = shot.id,
        length = shot.length.takeIf { shot.video },
        label = shot.label(ctx.t.lang, ctx.env.clock24h),
    )

    /** A card that marks or unmarks itself, wherever it is pressed. */
    private fun Column<BuildCtx>.markCard(
        ctx: BuildCtx,
        shot: CaptureItem,
        at: RectPx,
        picked: List<String>,
    ) {
        val on = shot.id in picked
        val card = cardOf(ctx, shot, at).copy(picked = on)
        put(card)
        stop(
            Stop(
                id = StopId(shot.id),
                element = card.id,
                pill = PillWord.SELECT,
                spoken = Speak.option(ctx, spoken(ctx, shot), on, position = null),
                press = { marks(if (on) picked.toSet() - shot.id else picked.toSet() + shot.id) },
            ),
        )
    }

    /** A card that opens its capture. [then]: as in [delete]. */
    private fun Column<BuildCtx>.card(
        ctx: BuildCtx,
        shot: CaptureItem,
        then: String?,
        at: RectPx,
    ) {
        val card = cardOf(ctx, shot, at)
        put(card)
        hold(TouchTarget(card.id) { marks(setOf(shot.id)) })
        stop(
            Stop(
                id = StopId(shot.id),
                element = card.id,
                pill = PillWord.OPEN,
                spoken = Speak.button(spoken(ctx, shot)),
                press = {
                    Outcome(
                        view = ViewState(example = then),
                        go = Route(ScreenId.SHOT, link = PhoneLinks.shot(shot.id)),
                    )
                },
            ),
        )
    }

    private const val COLUMNS = 2
    private const val CARD_W = (Dims.SCREEN_W - (COLUMNS + 1.0) * Dims.LIST_GAP) / COLUMNS
}
