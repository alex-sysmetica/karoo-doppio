package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.HomeRider
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.PictureCard
import com.alex.karoo.doppio.app.shell.PictureCardGeometry
import com.alex.karoo.doppio.app.shell.blocks.grownText
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `homeRider`, Who rides on Home (KE-204), opened by its row in Settings: the two
 * riders under each other, each on the road and on the gravel bike, as four cards with a picture
 * in the rider's colour. A pick is stored at once, and the page stays.
 *
 * A card's name is the bike alone, as the picture shows the rider. Read out loud, and in the row
 * in Settings, it is him or her on that bike: a rider is never named by their looks.
 */
object HomeRiderScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val title = ctx.texts.upper(ctx.t[StringIds.HOME_RIDER])
        return menuPage(ctx, title, DESC.y.toInt()) {
            y = grownText("desc", ctx.t[StringIds.HOME_RIDER_DESC], DESC) + CARDS_GAP_TOP
            HomeRider.entries.chunked(COLUMNS).forEachIndexed { row, riders ->
                if (row > 0) y += GAP
                val cards = riders.mapIndexed { i, rider ->
                    card(ctx, rider, i, row * COLUMNS + i + 1)
                }
                val h = cards.maxOf(PictureCardGeometry::height)
                cards.forEach { put(it.copy(rect = it.rect.copy(h = h))) }
                y += h
            }
            start = StopId(ctx.ui.app.homeRider.id)
        }
    }

    /** What the row in Settings names, and what a card says when it is read out loud. */
    internal fun nameOf(rider: HomeRider): StringId = when (rider) {
        HomeRider.ROAD -> StringIds.HOME_RIDER_ROAD
        HomeRider.GRAVEL -> StringIds.HOME_RIDER_GRAVEL
        HomeRider.PONYTAIL_ROAD -> StringIds.HOME_RIDER_PONYTAIL_ROAD
        HomeRider.PONYTAIL_GRAVEL -> StringIds.HOME_RIDER_PONYTAIL_GRAVEL
    }

    private fun bikeOf(rider: HomeRider): StringId = when (rider) {
        HomeRider.ROAD, HomeRider.PONYTAIL_ROAD -> StringIds.HOME_RIDER_CARD_ROAD
        HomeRider.GRAVEL, HomeRider.PONYTAIL_GRAVEL -> StringIds.HOME_RIDER_CARD_GRAVEL
    }

    /** The card of [rider] in column [i], the [n]th, from here down, without its height. */
    private fun Column<BuildCtx>.card(
        ctx: BuildCtx,
        rider: HomeRider,
        i: Int,
        n: Int,
    ): PictureCard {
        val selected = ctx.ui.app.homeRider == rider
        val room = PictureCardGeometry.nameWidth(CARD_W)
        stop(
            Stop(
                id = StopId(rider.id),
                element = ElementId(rider.id),
                pill = if (selected) null else PillWord.SELECT,
                spoken = Speak.option(
                    ctx,
                    ctx.t[nameOf(rider)],
                    selected,
                    ctx.texts.positionOption(n, HomeRider.entries.size),
                ),
                press = { c ->
                    c.editor.app { it.copy(homeRider = rider) }
                    null
                },
            ),
        )
        return PictureCard(
            id = ElementId(rider.id),
            rect = RectPx(CARDS_X + i * (CARD_W + GAP), y, CARD_W, 0.0),
            picture = PictureIds.HOME_CARD.ref(ctx.ui.style.colour, rider),
            pictureH = PICTURE_H,
            name = Lines.split(ctx.t[bikeOf(rider)], TextStyle.CAPTION, room, ctx.measure),
            selected = selected,
        )
    }

    private const val COLUMNS = 2

    /** The cards: 12 px from the screen's edges and 8 px apart, as the voices'. */
    private const val CARDS_X = 12.0
    private const val GAP = 8.0
    private const val CARD_W = 224.0

    /** The height of the cards' pictures, as drawn in `pic_home_card`. */
    private const val PICTURE_H = 190.0

    /** The line under the title bar and the cards under it, as the voices' page has them. */
    private val DESC =
        RectPx(Dims.COL_X.toDouble(), 72.0, Dims.COL_W.toDouble(), Heights.text(TextStyle.SMALL, 1))
    private const val CARDS_GAP_TOP = 10.0
}
