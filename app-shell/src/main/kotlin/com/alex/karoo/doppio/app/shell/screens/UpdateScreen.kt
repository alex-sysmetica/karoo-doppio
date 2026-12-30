package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.MarkLook
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `updateNew`, Welcome to the update, the first of the [UpdatePages] (KE-214): the
 * mechanic ticking off a list, the version with the release's name in the rider's colour, and what
 * is new in five lines. It has nothing to pick. Its back pill closes Doppio.
 */
object UpdateScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = firstRunPage(
        ctx,
        skip = null,
        next = UpdatePages.next(ctx),
        start = NEXT,
        exit = ctx.root,
        version = null,
    ) {
        put(
            Picture(
                id = ElementId("ill"),
                rect = PICTURE,
                picture = PictureIds.WHATS_NEW_1_1_0.ref(ctx.ui.style.colour),
                radius = Dims.PICTURE_RADIUS,
                animated = false,
            ),
        )
        y = PICTURE.y + PICTURE.h + UNDER_PICTURE
        val heading = ctx.t[StringIds.UPDATE_HEADING]
        line(ctx, "h", heading, TextStyle.H2, spoken = Speak.heading(heading))
        val notes = ctx.t.format(StringIds.UPDATE_NOTES, UpdatePages.VERSION)
        line(ctx, "notes", notes, TextStyle.LEAD, accent = true)
        y += OVER_LIST
        ITEMS.forEachIndexed { i, item ->
            val room = Dims.COL_W - MarkText.TEXT_X
            val lines = Lines.split(ctx.t[item], TextStyle.BODY, room, ctx.measure)
            add(
                MarkText(
                    id = ElementId("li$i"),
                    rect = Column.rect(Heights.bodyText(lines.size)),
                    mark = MarkIds.TICK,
                    look = MarkLook.LIST,
                    lines = lines,
                ),
                gapAfter = ITEM_GAP,
            )
        }
    }

    /** The text [id] on its own line or lines, as high as they are. */
    private fun Column<BuildCtx>.line(
        ctx: BuildCtx,
        id: String,
        text: String,
        style: TextStyle,
        accent: Boolean = false,
        spoken: Spoken? = null,
    ) {
        val lines = Lines.split(text, style, Dims.COL_W.toDouble(), ctx.measure)
        val rect = Column.rect(Heights.text(style, lines.size))
        add(
            Text(
                ElementId(id), rect, style = style, lines = lines, accent = accent, spoken = spoken,
            ),
        )
    }

    private val ITEMS = listOf(
        StringIds.UPDATE_ITEM_SWITCH,
        StringIds.UPDATE_ITEM_SPECIALS,
        StringIds.UPDATE_ITEM_TAP,
        StringIds.UPDATE_ITEM_FIXES,
        StringIds.UPDATE_ITEM_SETTINGS,
    )

    private val PICTURE = introRect(24.0, 180.0)
    private const val UNDER_PICTURE = 12
    private const val OVER_LIST = 10
    private const val ITEM_GAP = 6
}
