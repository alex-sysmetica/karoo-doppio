package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.ControlCenterCards
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.NoticeGeometry
import com.alex.karoo.doppio.app.shell.NoticeLines
import com.alex.karoo.doppio.app.shell.NoticePreview
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `cardColour`, opened by Settings › Control Center › Card colour (owner, 2026-12-10,
 * KE-113): Doppio's three Control Center cards as the Karoo draws them, in the rider's colour,
 * then the choice Blue or Purple. A pick redraws the cards at once.
 */
object CardColourScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val name = ctx.t[StringIds.CARD_COLOUR]
        val colour = ctx.ui.app.cardColour
        return menuPage(ctx, ctx.texts.upper(name), top = Dims.TEXT_TOP, exit = ctx.root) {
            y += PREVIEW_GAP
            val cards = cards(ctx)
            add(
                NoticePreview(
                    id = ElementId("cards"),
                    rect = RectPx(
                        (Dims.SCREEN_W - NoticeGeometry.PANEL_W) / 2,
                        0.0,
                        NoticeGeometry.PANEL_W,
                        NoticeGeometry.height(cards),
                    ),
                    colour = colour,
                    cards = cards,
                    spoken = Speak.image(ctx.texts.joinPeriod(name, ctx.t[colourName(colour)])),
                ),
                AFTER_PREVIEW,
            )
            val colours = CardColour.entries
            segmentedChoice(
                this,
                key = "cardColour",
                name = name,
                words = colours.map { ctx.t[colourName(it)] },
                current = colours.indexOf(colour),
                again = null,
            ) { c, k -> c.editor.app { it.copy(cardColour = colours[k]) } }
        }
    }

    /**
     * The cards as the Karoo shows them, newest first, the first one open, with the texts the
     * extension posts ([ControlCenterCards]) in the cards' language: the field names' table,
     * [BuildCtx.valueNames]. Each text is
     * split as the Karoo splits it, greedily at its room, the header in two lines at most (the
     * view ends a line that still does not fit with "…").
     */
    internal fun cards(ctx: BuildCtx): List<NoticeLines> {
        val t = ctx.valueNames
        val action = ctx.texts.upper(t[StringIds.OPEN])
        val actionW = ctx.measure.width(action, TextStyle.SMALL)
        val headerRoom = NoticeGeometry.CARD_W - NoticeGeometry.ACTION_END - actionW -
            NoticeGeometry.ACTION_GAP - NoticeGeometry.TEXT_X
        val bodyRoom = NoticeGeometry.CARD_W - 2 * NoticeGeometry.BODY_X
        return ControlCenterCards.NEWEST_FIRST.mapIndexed { i, page ->
            val text = ControlCenterCards.text(t, page)
            val upper = ctx.texts.upper(text.header)
            val header = Lines.split(upper, TextStyle.SMALL, headerRoom, ctx.measure)
            val max = NoticeGeometry.MAX_HEADER_LINES
            NoticeLines(
                header = if (header.size <= max) {
                    header
                } else {
                    header.take(max - 1) + header.drop(max - 1).joinToString(" ")
                },
                action = action,
                body = if (i == 0) {
                    Lines.split(text.help, TextStyle.SMALL, bodyRoom, ctx.measure)
                } else {
                    emptyList()
                },
            )
        }
    }

    /** The word of [colour]: Blue, Purple. */
    internal fun colourName(colour: CardColour): StringId = when (colour) {
        CardColour.BLUE -> StringIds.CARD_COLOUR_BLUE
        CardColour.PURPLE -> StringIds.CARD_COLOUR_PURPLE
    }

    /** Under the title bar, and between the cards and the choice's name. */
    private const val PREVIEW_GAP = 16
    private const val AFTER_PREVIEW = 20
}
