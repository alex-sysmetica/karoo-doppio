package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.NightIdle
import com.alex.karoo.doppio.app.core.model.NightMode
import com.alex.karoo.doppio.app.core.model.PictureId
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.NightCard
import com.alex.karoo.doppio.app.shell.NightGeometry
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.asksVoice
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.blocks.SETUP_DESC
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.ctx
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedText
import com.alex.karoo.doppio.app.shell.blocks.greyStripAt
import com.alex.karoo.doppio.app.shell.blocks.newInEyebrow
import com.alex.karoo.doppio.app.shell.blocks.setupHeading
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screens `night`, `nightNew` and `nightSet`, Light or dark app? (KE-176): Automatic, Always
 * light and Always dark, each a card with Home's ride in that light, in the rider's colour. A pick
 * is stored at once and the page itself wears it. Automatic goes with the ride pages in a ride;
 * its card, while it is picked, also holds a strip with what the app does without one.
 *
 * - `night` is the setup's page after the colour.
 * - `nightNew` asks a rider who is set up already, once, at the first start after the update that
 *   brought the night. It stands alone, as `voiceNew` does: an eyebrow with the version in place
 *   of the dots, no Skip, and no back pill unless it came after `langNew` (KE-205). Its pill goes
 *   on to How should Doppio talk? where that is still to be asked, else to Home. ◀ closes Doppio,
 *   or goes back to that page. Doppio asks again at the next start.
 * - `nightSet` is its Settings twin under a title bar. The page stays on a pick.
 *
 * On the first two a pick of a light or of a dark app moves the focus to the static pill. A pick
 * of Automatic leaves it, as the strip under it is new, and ● once more goes on. Next and Home
 * mark the question as asked, whichever card is picked, and so does a pick in Settings.
 */
object NightScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        when (ctx.route.screen) {
            ScreenId.NIGHT -> setup(ctx)
            ScreenId.NIGHT_NEW -> afterUpdate(ctx)
            else -> settings(ctx)
        }

    /** The name of [mode], on its card and in Settings. */
    internal fun nameOf(mode: NightMode): StringId = when (mode) {
        NightMode.AUTO -> StringIds.NIGHT_AUTO
        NightMode.LIGHT -> StringIds.NIGHT_LIGHT
        NightMode.DARK -> StringIds.NIGHT_DARK
    }

    private fun setup(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val next = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) { c ->
            c.asked()
            Outcome(go = Route(if (c.voices != null) ScreenId.VOICE else ScreenId.SETUP1))
        }
        return firstRunPage(ctx, SkipKind.SETUP, next, start = startOf(ctx)) { question() }
    }

    private fun afterUpdate(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val next = if (ctx.asksVoice) {
            NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) { c ->
                c.asked()
                Outcome(go = Route(ScreenId.VOICE_NEW))
            }
        } else {
            NextPill(ctx.t[StringIds.HOME], MarkIds.HOME) { c ->
                c.asked()
                Outcome(reset = Route(ScreenId.HOME))
            }
        }
        val start = startOf(ctx)
        return firstRunPage(ctx, skip = null, next, start, back = !ctx.root, version = null) {
            newInEyebrow()
            question()
        }
    }

    private fun settings(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val title = ctx.texts.upper(ctx.t[StringIds.NIGHT_ROW])
        return menuPage(ctx, title, Dims.TEXT_TOP) {
            cards(Dims.TEXT_TOP.toDouble(), wizard = false)
            start = startOf(ctx)
        }
    }

    private fun BuildCtx.asked() = editor.state { it.copy(nightAsked = true) }

    /** The heading and its line, and the cards. */
    private fun Column<BuildCtx>.question() {
        setupHeading(ctx.t[StringIds.NIGHT_HEADING])
        fixedText("desc", SETUP_DESC, TextStyle.SMALL, ctx.t[StringIds.NIGHT_DESC])
        cards(CARDS_Y, wizard = true)
    }

    /**
     * The three cards from [top], one under the other. With [wizard] the page has the static pill
     * a pick goes on to.
     */
    private fun Column<BuildCtx>.cards(top: Double, wizard: Boolean) {
        y = top
        NightMode.entries.forEachIndexed { i, mode -> card(i, mode, wizard) }
        y -= CARDS_GAP
    }

    /** The card of [mode], the [i]th, and its stop; Automatic's strip too while it is picked. */
    private fun Column<BuildCtx>.card(i: Int, mode: NightMode, wizard: Boolean) {
        val id = ElementId(stopOf(mode).id)
        val selected = ctx.ui.app.nightMode == mode
        val name = ctx.t[nameOf(mode)]
        val line = ctx.t[lineOf(mode)]
        val idle = ctx.t[StringIds.NIGHT_IDLE]
        val open = selected && mode == NightMode.AUTO
        val label = if (open) split(idle, NightGeometry.labelWidth(CARD_W)) else emptyList()
        val width = NightGeometry.nameWidth(CARD_W)
        val card = add(
            NightCard(
                id = id,
                rect = Column.listRect(NightGeometry.height(label.size)),
                picture = pictureOf(mode).ref(ctx.ui.style.colour, ctx.ui.app.homeRider),
                name = Lines.split(name, TextStyle.TITLE, width, ctx.measure),
                line = split(line, NightGeometry.lineWidth(CARD_W)),
                label = label,
                selected = selected,
            ),
            CARDS_GAP,
        )
        stop(
            Stop(
                id = StopId(id.id),
                element = id,
                pill = if (selected) null else PillWord.SELECT,
                spoken = Speak.option(
                    ctx,
                    ctx.texts.joinPeriod(name, line),
                    selected,
                    ctx.texts.positionOption(i + 1, NightMode.entries.size),
                ),
                press = { c ->
                    c.editor.app { it.copy(nightMode = mode) }
                    if (!wizard) c.asked()
                    val goesOn = selected || mode != NightMode.AUTO
                    if (wizard && goesOn) Outcome(focus = NEXT) else null
                },
            ),
        )
        if (open) {
            greyStripAt(
                this, ctx, "idle", idle,
                words = NightIdle.entries.map { ctx.t[wordOf(it)] },
                current = NightIdle.entries.indexOf(ctx.ui.app.nightIdle),
                rect = NightGeometry.strip(card.rect, label.size),
            ) { c, k ->
                c.editor.app { it.copy(nightIdle = NightIdle.entries[k]) }
                if (!wizard) c.asked()
            }
        }
    }

    private fun Column<BuildCtx>.split(text: String, width: Double) =
        Lines.split(text, TextStyle.SUB, width, ctx.measure)

    private fun lineOf(mode: NightMode): StringId =
        if (mode == NightMode.AUTO) StringIds.NIGHT_AUTO_SUB else StringIds.NIGHT_ALWAYS_SUB

    /** The word of [idle] on Automatic's strip. */
    private fun wordOf(idle: NightIdle): StringId = when (idle) {
        NightIdle.SUNSET -> StringIds.NIGHT_IDLE_SUNSET
        NightIdle.LIGHT -> StringIds.NIGHT_IDLE_LIGHT
        NightIdle.DARK -> StringIds.NIGHT_IDLE_DARK
    }

    private fun pictureOf(mode: NightMode): PictureId = when (mode) {
        NightMode.AUTO -> PictureIds.LOOK_AUTO
        NightMode.LIGHT -> PictureIds.LOOK_LIGHT
        NightMode.DARK -> PictureIds.LOOK_DARK
    }

    private fun startOf(ctx: BuildCtx) = stopOf(ctx.ui.app.nightMode)

    private fun stopOf(mode: NightMode) = StopId(
        when (mode) {
            NightMode.AUTO -> "auto"
            NightMode.LIGHT -> "light"
            NightMode.DARK -> "dark"
        },
    )

    /** The cards: as wide as a list's on grey, 8 px apart as the presets', and their top. */
    private const val CARD_W = Dims.LIST_W.toDouble()
    private const val CARDS_GAP = 8
    private const val CARDS_Y = Dims.SETUP_CONTENT_Y + 2.0
}
