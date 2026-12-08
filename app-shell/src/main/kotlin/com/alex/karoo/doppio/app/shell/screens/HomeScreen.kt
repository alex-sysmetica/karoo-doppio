package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.IconSlot
import com.alex.karoo.doppio.app.core.model.Presets
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.core.model.gen.PresetTableGen
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.RowSlots
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.gen.ReleasesGen
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.Card
import com.alex.karoo.doppio.ui.CardKind
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import com.alex.karoo.doppio.ui.kit.back

/**
 * The screen `home`, where the app opens after the first run. No title bar and no Close pill; the
 * back pill and ◀ leave Doppio (owner, 2026-12-07, KE-95: the page felt odd without the pill).
 *
 * Under the picture of the rider in the rider's colour, the app's name and its version; the rows
 * Fields, Style and Settings; the hint card while Doppio has not been on a ride page yet; then
 * the news card of the newest release, with its NEW badge while that release is unread.
 */
object HomeScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val col = Column<BuildCtx>(ctx, ROWS_Y)
        col.put(
            Picture(
                id = ElementId("ill"),
                rect = RectPx(0.0, 0.0, Dims.SCREEN_W.toDouble(), PICTURE_H),
                picture = PictureIds.HOME.ref(ctx.ui.style.colour),
                radius = 0,
                animated = ctx.env.animateHome,
            ),
        )
        val name = ctx.t[StringIds.DOPPIO]
        col.put(
            Text(
                id = ElementId("h"),
                rect = RectPx(Dims.COL_X.toDouble(), NAME_Y, NAME_W, NAME_H),
                style = TextStyle.H1,
                lines = Lines.split(name, TextStyle.H1, NAME_W, ctx.measure),
                spoken = Speak.heading(name),
            ),
        )
        val version = ctx.t.format(StringIds.VERSION_LINE, ctx.env.versionName)
        col.put(
            Text(
                id = ElementId("ver"),
                rect = RectPx(VER_X, VER_Y, VER_W, VER_H),
                style = TextStyle.SMALL,
                lines = listOf(version),
                align = TextAlign.END,
                sizePx = VER_SIZE,
            ),
        )
        rowList(
            col,
            listOf(
                row(
                    ctx, "rFields", RowSlots.FIELDS, StringIds.FIELDS,
                    fieldsSub(ctx), ScreenId.FIELDS,
                ),
                row(
                    ctx, "rStyle", RowSlots.STYLE, StringIds.STYLE,
                    styleSub(ctx), ScreenId.STYLE,
                ),
                row(
                    ctx, "rSettings", RowSlots.SETTINGS, StringIds.SETTINGS,
                    ctx.t[StringIds.HOME_SETTINGS_SUB], ScreenId.SETTINGS,
                ),
            ),
            gap = 0,
        )
        col.y += CARDS_GAP
        if (!ctx.ui.state.seenOnRide) hint(col, ctx)
        col.add(
            Text(
                id = ElementId("hwn"),
                rect = Column.rect(HEADING_H),
                style = TextStyle.H2,
                lines = Lines.split(
                    ctx.t[StringIds.HOME_NEWS_HEADING],
                    TextStyle.H2,
                    Dims.COL_W.toDouble(),
                    ctx.measure,
                ),
                spoken = Speak.heading(ctx.t[StringIds.HOME_NEWS_HEADING_LABEL]),
            ),
            AFTER_HEADING,
        )
        news(col, ctx)
        // The pill closes Doppio, so it draws the exit mark (owner, 2026-12-08).
        col.put(back(ctx).copy(icon = MarkIds.EXIT))
        return col.frame(onBack = { Outcome(leave = true) })
    }

    /** The hint card: it opens How to add to a ride. */
    private fun hint(col: Column<BuildCtx>, ctx: BuildCtx) {
        val id = ElementId("hint")
        val title = ctx.t[StringIds.ADD_DOPPIO_TO_RIDE]
        val titleLines = Lines.split(title, TextStyle.TITLE, HINT_SUB_W, ctx.measure)
        val subText = ctx.t[StringIds.HOME_HINT_SUB]
        val sub = Lines.split(subText, TextStyle.SUB, HINT_SUB_W, ctx.measure)
        col.add(
            Card(
                id = id,
                rect = Column.rect(Heights.hint(titleLines.size, sub.size)),
                kind = CardKind.HINT,
                title = titleLines,
                lines = listOf(sub),
                version = null,
                badge = null,
                more = null,
            ),
            AFTER_HINT,
        )
        col.stop(
            Stop(
                id = StopId(id.id),
                element = id,
                pill = PillWord.OPEN,
                spoken = Speak.button(ctx.t[StringIds.HOME_HINT_LABEL]),
                press = { Outcome(go = Route(ScreenId.HOWTO)) },
            ),
        )
    }

    /**
     * The news card of the newest release: its tag line, its items, its version, the badge while
     * the rider has not read it. ● marks it read and opens What's new.
     */
    private fun news(col: Column<BuildCtx>, ctx: BuildCtx) {
        val release = ReleasesGen.all.first()
        val unread = ctx.ui.state.whatsNewSeen != release.version
        val id = ElementId("news")
        col.add(
            Card(
                id = id,
                rect = Column.rect(NEWS_H),
                kind = CardKind.NEWS,
                title = listOf(ctx.t[release.tag]),
                // Drawn by the card at its own sizes, and each fits one line: never split.
                lines = release.cardItems.map { listOf(ctx.t[it]) },
                version = release.version,
                badge = if (unread) ctx.t[StringIds.BADGE_NEW] else null,
                more = ctx.t[StringIds.NEWS_ALL_UPDATES],
            ),
        )
        val spoken = if (unread) release.cardSpokenNew else release.cardSpoken
        col.stop(
            Stop(
                id = StopId(id.id),
                element = id,
                pill = PillWord.OPEN,
                spoken = Speak.button(ctx.t.format(spoken, release.version)),
                press = { c ->
                    c.editor.state { it.copy(whatsNewSeen = release.version) }
                    Outcome(go = Route(ScreenId.WHATS_NEW))
                },
            ),
        )
    }

    /**
     * A row that opens [to]: its title, its second line [sub] split, and both spoken. A row
     * without a second line ([sub] `null`) speaks its title alone. It grows when its title or
     * its line wraps.
     */
    private fun row(
        ctx: BuildCtx,
        id: String,
        icon: IconSlot,
        title: StringId,
        sub: String?,
        to: ScreenId,
    ): PickerItem<BuildCtx> {
        val name = ctx.t[title]
        val titleLines = Lines.split(name, TextStyle.TITLE, ROW_SUB_W, ctx.measure)
        val subLines = sub?.let { Lines.split(it, TextStyle.SUB, ROW_SUB_W, ctx.measure) }.orEmpty()
        return PickerItem(
            Row(
                id = ElementId(id),
                rect = RectPx(
                    0.0,
                    0.0,
                    Dims.SCREEN_W.toDouble(),
                    Heights.row(titleLines.size, subLines.size),
                ),
                kind = RowKind.NAV,
                icon = icon.ref(),
                swatch = null,
                title = titleLines,
                sub = subLines,
                on = null,
                toggleWord = null,
                count = null,
                open = null,
            ),
            Stop(
                id = StopId(id),
                element = ElementId(id),
                pill = PillWord.OPEN,
                spoken = Speak.button(sub?.let { ctx.texts.joinPeriod(name, it) } ?: name),
                press = { Outcome(go = Route(to)) },
            ),
        )
    }

    /**
     * How many Blends are ready to pour: those with a main value this build knows. A second value
     * without a main, and a value this build does not know, leave a Blend an empty cup.
     */
    private fun fieldsSub(ctx: BuildCtx): String {
        val ready = ctx.ui.fields.count { it.pours(ctx.catalogue) }
        return if (ready == 0) {
            ctx.t[StringIds.HOME_FIELDS_SUB_EMPTY]
        } else {
            ctx.t.format(StringIds.HOME_FIELDS_SUB, ready)
        }
    }

    /**
     * The preset the style still matches and the colour's name; without a match the colour's name
     * alone. A colour without a name (one only a later build offers) leaves its name out, so with
     * neither the row has no second line.
     */
    private fun styleSub(ctx: BuildCtx): String? {
        val style = ctx.ui.style
        val preset = Presets.match(style)?.let(PresetTableGen::byId)?.let { ctx.t[it.name] }
        val colour = ColourTableGen.byId(style.colour)?.name?.let { ctx.t[it] }
        return if (preset != null && colour != null) {
            ctx.t.format(StringIds.JOIN_DOT, preset, colour)
        } else {
            preset ?: colour
        }
    }
}

/** The picture across the top. */
private const val PICTURE_H = 250.0

/** The app's name: x 24, y 268, 300 × 56. */
private const val NAME_Y = 268.0
private const val NAME_W = 300.0
private const val NAME_H = 56.0

/**
 * The version beside the name, right-aligned: x 330, y 284, 126 × 30. A version mark, drawn at
 * 18 px where the small lines are larger; one line in every language, never split.
 */
private const val VER_X = 330.0
private const val VER_Y = 284.0
private const val VER_W = 126.0
private const val VER_H = 30.0
private const val VER_SIZE = 18.0

/** The three rows from y 340, one under the other. */
private const val ROWS_Y = 340

/** A row's title and second line wrap at 339.828125 px: the design's chevron is 12.17 px wide. */
private const val ROW_SUB_W = 339.828125

/** The cards 11 px under the rows: from y 660 while the three rows are 103 high. */
private const val CARDS_GAP = 11

/**
 * The hint card: 104 high, or as high as its lines need, 20 px over the heading; its lines wrap
 * at 367.828125 px.
 */
private const val AFTER_HINT = 20
private const val HINT_SUB_W = 367.828125

/** The heading of the news: 40 high, 14 px over the news card. */
private const val HEADING_H = 40.0
private const val AFTER_HEADING = 14

/** The news card. */
private const val NEWS_H = 190.0
