package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The Welcome page: the picture with its floating props, the app's name, two texts and Let's
 * roll on the picture's ground. No Skip and no dots. It always has the back pill (owner,
 * 2026-12-07, KE-95): at the bottom of the stack the pill and ◀ close Doppio; opened from
 * Settings › Show introduction they go back to Settings. It sets no `onBack`: the engine pops,
 * or leaves on a one-entry stack.
 */
object WelcomeScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> = firstRunPage(
        ctx,
        skip = null,
        next = NextPill(ctx.t[StringIds.LETS_ROLL], MarkIds.NEXT) {
            Outcome(go = Route(ScreenId.INTRO1))
        },
        start = INTRO_NEXT,
        back = true,
        // At the bottom of the stack the pill closes Doppio: the exit mark (owner, 2026-12-08).
        exit = ctx.root,
    ) {
        put(
            Picture(
                id = ElementId("ill"),
                rect = PICTURE,
                picture = PictureIds.WELCOME.ref(),
                radius = 0,
                animated = ctx.env.animate,
            ),
        )
        introHeading("h", NAME, TextStyle.H1, ctx.t[StringIds.DOPPIO])
        introText("p1", LEAD, TextStyle.LEAD, ctx.t[StringIds.WELCOME_LEAD])
        introText("p2", BODY, TextStyle.BODY, ctx.t[StringIds.WELCOME_BODY])
    }

    /** The picture across the top of the page. It is not tinted. */
    private val PICTURE = RectPx(0.0, 0.0, Dims.SCREEN_W.toDouble(), 460.0)

    /**
     * The name, the lead and the body under the picture. Each of the three gaps (under the
     * picture, under the name, under the lead) is about a fifth smaller than the design's, 11 px
     * in all: so the page fits one screen with the body on three lines at 24 px.
     */
    private val NAME = introRect(470.0, 52.0)
    private val LEAD = introRect(522.0, 40.0)
    private val BODY = introRect(563.0, 66.0)
}

// What the seven screens of this package share: the stop they open on, their sizes, their texts.

/** The static Next pill's stop: `welcome`, `intro1` … `intro4`, `done` and `howto` open on it. */
internal val INTRO_NEXT = StopId("next")

/** A rect in the content column, at [y] and [h] high; [w] wide from the column's left edge. */
internal fun introRect(y: Double, h: Double, w: Double = Dims.COL_W.toDouble()): RectPx =
    RectPx(Dims.COL_X.toDouble(), y, w, h)

/** The heading of an introduction page, at the top of its body. `done` and `howto` move it. */
internal val INTRO_HEADING = introRect(Dims.INTRO_TOP.toDouble(), 44.0)

/** The example fields of `intro1` and `intro3` are laid out at the preview cell, drawn at 95 %. */
internal const val INTRO_EXAMPLE_SCALE = 0.95

/** The corner radius of the pictures on `intro4` and `done`. */
internal const val INTRO_PICTURE_RADIUS = 16

/**
 * Adds a text in [style] at [rect], where the design draws it, split by the line breaker at the
 * rect's width. [spoken]: a text that is read on its own, such as a heading.
 */
internal fun Column<BuildCtx>.introText(
    id: String,
    rect: RectPx,
    style: TextStyle,
    text: String,
    spoken: Spoken? = null,
) {
    put(
        Text(
            id = ElementId(id),
            rect = rect,
            style = style,
            lines = Lines.split(text, style, rect.w, ui.measure),
            spoken = spoken,
        ),
    )
}

/** Adds a heading: a text in [style] at [rect], spoken as a heading. */
internal fun Column<BuildCtx>.introHeading(
    id: String,
    rect: RectPx,
    style: TextStyle,
    text: String,
) = introText(id, rect, style, text, Speak.heading(text))
