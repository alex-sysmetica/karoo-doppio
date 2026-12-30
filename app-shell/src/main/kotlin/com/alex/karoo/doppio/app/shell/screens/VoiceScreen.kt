package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.Voices
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.PictureId
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.PictureCard
import com.alex.karoo.doppio.app.shell.PictureCardGeometry
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.blocks.SETUP_DESC
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.ctx
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedText
import com.alex.karoo.doppio.app.shell.blocks.grownText
import com.alex.karoo.doppio.app.shell.blocks.newInEyebrow
import com.alex.karoo.doppio.app.shell.blocks.setupHeading
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.app.shell.updating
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
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screens `voice`, `voiceNew` and `voiceSet`, How should Doppio talk? (KE-189): the Italian
 * café and the mechanic, each a card with a picture and two texts of the app in that voice, read
 * from its own table, so an example always says what the app then says. A pick is stored at once
 * and moves the focus to the static pill, where the page has one.
 *
 * - `voice` is the setup's page after Light or dark app?, in a language with both voices. Its
 *   pictures wear the rider's colour.
 * - `voiceNew` is one of the [UpdatePages], for a rider who is set up already: an eyebrow with the
 *   version in place of the dots, a line for a rider who knows the first version, and no Skip. It
 *   also stands alone, at the first start after the rider's language got both voices: then its
 *   pill goes Home, and ◀ closes Doppio, which asks again at the next start.
 * - `voiceSet` is its Settings twin under a title bar, from the row How Doppio talks in
 *   Settings › Accessibility. The page stays on a pick, as Language does.
 *
 * Next and Home mark the question as asked, whichever card is picked, and so does a pick in
 * Settings.
 */
object VoiceScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        when (ctx.route.screen) {
            ScreenId.VOICE -> setup(ctx)
            ScreenId.VOICE_NEW -> afterUpdate(ctx)
            else -> settings(ctx)
        }

    /** The name of the voice in use: the mechanic's with [mechanic], else the café's. */
    internal fun nameOf(mechanic: Boolean): StringId =
        if (mechanic) StringIds.VOICE_MECHANIC else StringIds.VOICE_CAFE

    private fun setup(ctx: BuildCtx) =
        firstRunPage(ctx, SkipKind.SETUP, next(ctx), start = startOf(ctx)) { voices() }

    private fun afterUpdate(ctx: BuildCtx): ScreenFrame<BuildCtx> = firstRunPage(
        ctx,
        skip = null,
        next = UpdatePages.next(ctx) { c -> c.asked() },
        start = startOf(ctx),
        back = !ctx.root,
        version = null,
    ) {
        newInEyebrow()
        voices(if (ctx.updating) StringIds.VOICE_NEW_DESC else StringIds.VOICE_DESC)
    }

    private fun settings(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val title = ctx.texts.upper(ctx.t[StringIds.VOICE_ROW])
        return menuPage(ctx, title, SET_DESC.y.toInt()) {
            y = grownText("desc", ctx.t[StringIds.VOICE_DESC], SET_DESC) + SET_CARDS_GAP
            cards(y, wizard = false)
            start = startOf(ctx)
        }
    }

    private fun next(ctx: BuildCtx) = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) { c ->
        c.asked()
        Outcome(go = Route(ScreenId.SETUP1))
    }

    private fun BuildCtx.asked() = editor.state { it.copy(voiceAsked = true) }

    /** The heading and its line [desc], the two cards and the note. */
    private fun Column<BuildCtx>.voices(desc: StringId = StringIds.VOICE_DESC) {
        setupHeading(ctx.t[StringIds.VOICE_HEADING])
        fixedText("desc", SETUP_DESC, TextStyle.SMALL, ctx.t[desc])
        val bottom = cards(CARDS_Y, wizard = true)
        val note = RectPx(Dims.COL_X.toDouble(), bottom + NOTE_GAP, NOTE_W, 0.0)
        y = grownText("note", ctx.t[StringIds.VOICE_LATER], note)
    }

    /**
     * The two cards from [top], side by side and as high as each other; returns where they end.
     * With [wizard] a pick moves the focus to the static pill, else it stays.
     */
    private fun Column<BuildCtx>.cards(top: Double, wizard: Boolean): Double {
        // The page shows only where both are there; without them it still builds, in one voice.
        val both = ctx.voices ?: Voices(ctx.t, ctx.t)
        val cards = listOf(
            Choice(PictureIds.VOICE_CAFE, both.cafe, mechanic = false),
            Choice(PictureIds.VOICE_MECHANIC, both.mechanic, mechanic = true),
        ).mapIndexed { i, choice -> card(i, choice, top, wizard) }
        val h = cards.maxOf(PictureCardGeometry::height)
        cards.forEach { put(it.copy(rect = it.rect.copy(h = h))) }
        y = top + h
        return y
    }

    /** The card of [choice], the [i]th, from [top] and without its height, and its stop. */
    private fun Column<BuildCtx>.card(
        i: Int,
        choice: Choice,
        top: Double,
        wizard: Boolean,
    ): PictureCard {
        val id = ElementId(stopOf(choice.mechanic).id)
        val selected = ctx.ui.app.mechanicTexts == choice.mechanic
        val name = ctx.t[nameOf(choice.mechanic)]
        val says = EXAMPLES.map { ctx.t.format(StringIds.VOICE_EXAMPLE, choice.texts[it]) }
        val width = PictureCardGeometry.exampleWidth(CARD_W)
        stop(
            Stop(
                id = StopId(id.id),
                element = id,
                pill = if (selected) null else PillWord.SELECT,
                spoken = Speak.option(
                    ctx,
                    (listOf(name) + says).reduce(ctx.texts::joinPeriod),
                    selected,
                    ctx.texts.positionOption(i + 1, VOICES),
                ),
                press = { c ->
                    c.editor.app { it.copy(mechanicTexts = choice.mechanic) }
                    if (!wizard) c.asked()
                    if (wizard) Outcome(focus = NEXT) else null
                },
            ),
        )
        return PictureCard(
            id = id,
            rect = RectPx(CARDS_X + i * (CARD_W + CARDS_GAP), top, CARD_W, 0.0),
            picture = choice.picture.ref(ctx.ui.style.colour),
            pictureH = PICTURE_H,
            name = Lines.split(
                name, TextStyle.CAPTION, PictureCardGeometry.nameWidth(CARD_W), ctx.measure,
            ),
            examples = says.map { Lines.split(it, TextStyle.SMALL, width, ctx.measure) },
            selected = selected,
        )
    }

    /** One voice: its [picture], its table and what a pick stores. */
    private class Choice(
        val picture: PictureId,
        val texts: Strings,
        val mechanic: Boolean,
    )

    private fun startOf(ctx: BuildCtx) = stopOf(ctx.ui.app.mechanicTexts)

    private fun stopOf(mechanic: Boolean) = StopId(if (mechanic) "mechanic" else "cafe")

    /**
     * What each voice says as its example: the first page of the introduction, and Home while no
     * field is set up. Both voices take as many lines for each in every language, so that the cards
     * are in balance (KE-214).
     */
    internal val EXAMPLES = listOf(StringIds.INTRO1_HEADING, StringIds.HOME_FIELDS_SUB_EMPTY)

    private const val VOICES = 2

    /** The cards: 12 px from the screen's edges and 8 px apart, as the presets'. */
    private const val CARDS_X = 12.0
    private const val CARDS_GAP = 8.0
    private const val CARDS_Y = Dims.SETUP_CONTENT_Y + 6.0
    private const val CARD_W = 224.0

    /** The height of the cards' pictures, as drawn in their files. */
    private const val PICTURE_H = 228.0

    /** The note under the cards, on lines that end before the static pill's column. */
    private const val NOTE_GAP = 10.0
    private const val NOTE_W = 340.0

    /** `voiceSet`: the line under the title bar and the cards under it, as the presets' page. */
    private val SET_DESC =
        RectPx(Dims.COL_X.toDouble(), 72.0, Dims.COL_W.toDouble(), Heights.text(TextStyle.SMALL, 1))
    private const val SET_CARDS_GAP = 10.0
}
