package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.CardColour
import com.alex.karoo.doppio.app.core.model.CardPage
import com.alex.karoo.doppio.app.core.model.ControlCenterCards
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.NoticeGeometry
import com.alex.karoo.doppio.app.shell.NoticeLines
import com.alex.karoo.doppio.app.shell.NoticePreview
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `cardColour`, opened by Settings › Control Center › Card colour (owner, 2026-12-10,
 * KE-113): the choice is the cards themselves. Each colour shows Doppio's Fields card as the
 * Karoo draws it, open, under the colour's name; ● picks one, which takes the tick, and the
 * focus stays. ● on the colour already picked does nothing. A line at the bottom says where the
 * cards are.
 */
object CardColourScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val title = ctx.t[StringIds.CARD_COLOUR]
        val current = ctx.ui.app.cardColour
        val colours = CardColour.entries
        val card = card(ctx)
        val height = NoticeGeometry.height(listOf(card))
        return menuPage(ctx, ctx.texts.upper(title), top = Dims.TEXT_TOP, exit = ctx.root) {
            y += TOP_GAP
            colours.forEachIndexed { k, colour ->
                val name = ctx.t[colourName(colour)]
                val lines = Lines.split(name, TextStyle.TITLE, NAME_W, ctx.measure)
                add(
                    Text(
                        id = ElementId("l-$k"),
                        rect = Column.rect(
                            Heights.text(TextStyle.TITLE, lines.size),
                            x = PANEL_X + NAME_IN,
                            w = NAME_W,
                        ),
                        style = TextStyle.TITLE,
                        lines = lines,
                    ),
                    NAME_GAP,
                )
                val selected = colour == current
                val id = ElementId("colour-$k")
                add(
                    NoticePreview(
                        id = id,
                        rect = RectPx(PANEL_X, 0.0, NoticeGeometry.PANEL_W, height),
                        colour = colour,
                        cards = listOf(card),
                        selected = selected,
                    ),
                    OPTION_GAP,
                )
                stop(
                    Stop(
                        id = StopId(id.id),
                        element = id,
                        pill = if (selected) null else PillWord.SELECT,
                        spoken = Speak.option(
                            ctx,
                            name,
                            selected,
                            ctx.texts.positionOptionIn(k + 1, colours.size, title),
                        ),
                        press = { c ->
                            if (!selected) c.editor.app { it.copy(cardColour = colour) }
                            null
                        },
                    ),
                )
            }
            val help = ctx.t[StringIds.CARD_COLOUR_HELP]
            val helpLines = Lines.split(help, TextStyle.BODY, Dims.COL_W.toDouble(), ctx.measure)
            add(
                Text(
                    id = ElementId("help"),
                    rect = Column.rect(Heights.text(TextStyle.BODY, helpLines.size)),
                    style = TextStyle.BODY,
                    lines = helpLines,
                ),
            )
            start = StopId("colour-${colours.indexOf(current)}")
        }
    }

    /**
     * The Fields card, open, as the Karoo shows it (with no line under the header once a card
     * has opened the app): the texts the extension posts
     * ([ControlCenterCards]) in the cards' language, the field names' table
     * [BuildCtx.valueNames]. Each text is split as the Karoo splits it, greedily at its room,
     * the header in two lines at most (the view ends a line that still does not fit with "…").
     */
    internal fun card(ctx: BuildCtx, page: CardPage = CardPage.FIELDS): NoticeLines {
        val t = ctx.valueNames
        val action = ctx.texts.upper(t[StringIds.OPEN])
        val actionW = ctx.measure.width(action, TextStyle.SMALL)
        val headerRoom = NoticeGeometry.CARD_W - NoticeGeometry.ACTION_END - actionW -
            NoticeGeometry.ACTION_GAP - NoticeGeometry.TEXT_X
        val bodyRoom = NoticeGeometry.CARD_W - 2 * NoticeGeometry.BODY_X
        val seen = ctx.ui.state.cardHelpSeen
        val text = ControlCenterCards.text(t, page, seen)
        val upper = ctx.texts.upper(text.header)
        val split = Lines.split(upper, TextStyle.SMALL, headerRoom, ctx.measure)
        // Two lines at most: the second holds the rest of the text as it is, cut by the view.
        val header = if (split.size <= NoticeGeometry.MAX_HEADER_LINES) {
            split
        } else {
            val rest = upper.removePrefix(split[0])
            listOf(
                split[0],
                if (rest != upper) rest.trimStart() else split.drop(1).joinToString(" "),
            )
        }
        return NoticeLines(
            header = header,
            action = action,
            body = if (seen) {
                emptyList()
            } else {
                Lines.split(text.help, TextStyle.SMALL, bodyRoom, ctx.measure)
            },
        )
    }

    /** The word of [colour]: Blue, Purple. */
    internal fun colourName(colour: CardColour): StringId = when (colour) {
        CardColour.BLUE -> StringIds.CARD_COLOUR_BLUE
        CardColour.PURPLE -> StringIds.CARD_COLOUR_PURPLE
    }

    /** The cards stand where the Karoo's panel stands, centred. */
    private const val PANEL_X = (Dims.SCREEN_W - NoticeGeometry.PANEL_W) / 2

    /** A name 12 px in from its card's panel, as the strips' names. */
    private const val NAME_IN = 12.0
    private const val NAME_W = NoticeGeometry.PANEL_W - 2 * NAME_IN

    /** Under the title bar; between a name and its card; after each card. */
    private const val TOP_GAP = 8
    private const val NAME_GAP = 6
    private const val OPTION_GAP = 16
}
