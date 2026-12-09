package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.MarkPlace
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.place
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.values.FieldAssembler
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.IconGrid
import com.alex.karoo.doppio.app.shell.IconLead
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `setupIcons`, Icons, the last step before All set: ten bare value icons with their
 * short names on the drafting paper, then Icon marks as a segmented control and the switch Lap
 * average bar. The page fits one screen in every language: the line that said lap values keep
 * their marks at the top is gone, as the icons show it (owner, 2026-12-09, KE-105).
 *
 * The icons take the rider's colour and follow every change at once: Icon marks moves the marks,
 * Lap average bar puts the bar on the lap average. A new choice applies and keeps the focus, the
 * choice already picked moves it to Next, the switch always keeps it.
 */
object IconsScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val style = ctx.ui.style
        val next = NextPill<BuildCtx>(ctx.t[StringIds.DONE], MarkIds.TICK) {
            Outcome(go = Route(ScreenId.DONE))
        }
        val marks = MARK_PLACES.indexOf(style.markPlace)
        return firstRunPage(ctx, SkipKind.SETUP, next, StopId("$KEY-$marks")) {
            heading(ctx.t[StringIds.SETUP_ICONS_HEADING])
            val desc = ctx.t[StringIds.SETUP_ICONS_DESC]
            val lines = Lines.split(desc, TextStyle.SMALL, COL_W, ctx.measure)
            val h = Heights.text(TextStyle.SMALL, lines.size)
            val rect = RectPx(COL_X, DESC_Y, COL_W, h)
            put(Text(ElementId("desc"), rect, style = TextStyle.SMALL, lines = lines))
            val panel = RectPx(COL_X, DESC_Y + h + DESC_TAIL + PANEL_GAP, COL_W, PANEL_H)
            put(
                Panel(
                    id = ElementId("pv"),
                    rect = panel,
                    inner = grid(ctx, panel),
                    spoken = Speak.image(
                        ctx.t.format(
                            StringIds.SETUP_ICONS_EXAMPLE_LABEL,
                            ctx.t[wordOf(style.markPlace)],
                            if (style.lapAvgBar) ctx.texts.stateOn else ctx.texts.stateOff,
                        ),
                    ),
                ),
            )
            y = panel.y + panel.h + CONTROLS_GAP
            segmentedChoice(
                this,
                key = KEY,
                name = ctx.t[StringIds.ICON_MARKS],
                words = MARK_PLACES.map { ctx.t[wordOf(it)] },
                current = marks,
            ) { c, k -> c.editor.style { it.copy(markPlace = MARK_PLACES[k]) } }
            switchRow(
                this,
                id = "sLb",
                title = ctx.t[StringIds.LAP_AVERAGE_BAR],
                help = ctx.t[StringIds.LAP_AVERAGE_BAR_HELP],
                on = style.lapAvgBar,
            ) { c -> c.editor.style { it.copy(lapAvgBar = !it.lapAvgBar) } }
        }
    }

    /**
     * The ten icons of the example, each placed as the style says, with its short name, in the
     * rider's palette. The grid fills the panel.
     */
    private fun grid(ctx: BuildCtx, panel: RectPx): IconGrid {
        val style = ctx.ui.style
        val rows = generateSequence(0) { it + 1 }
            .map { "${EXAMPLE}_$it" }
            .takeWhile { it in DemoFieldsGen.all }
            .map(DemoFieldsGen::of)
            .toList()
        return IconGrid(
            id = ElementId("pv.inner"),
            rect = panel,
            icons = rows.map {
                val id = IconChoicesGen.place(it.icons.first(), style.markPlace, style.lapAvgBar)
                IconLead(id, ColourRole.SingleIcon)
            },
            captions = rows.map {
                ctx.fieldProbe.shortOf(ctx.names.name(it.label), CAPTION_PX, CAPTION_W)
            },
            palette = FieldAssembler.palette(style, Theme.LIGHT),
            boxPx = ICON_BOX,
        )
    }

    /** The word of an Icon marks option. */
    private fun wordOf(place: MarkPlace) = when (place) {
        MarkPlace.PER_CATEGORY -> StringIds.PER_CATEGORY
        MarkPlace.TOP -> StringIds.TOP
        MarkPlace.BOTTOM -> StringIds.BOTTOM
    }

    /** The options of Icon marks, in their order on the control. */
    private val MARK_PLACES = listOf(MarkPlace.PER_CATEGORY, MarkPlace.TOP, MarkPlace.BOTTOM)

    /** The control's key: its label `l-mp`, its box `seg-mp`, its options `mp-0` … */
    private const val KEY = "mp"

    /** The example's rows in the demo fields: `_0` … `_9` after it. */
    private const val EXAMPLE = "setupIcons_pv"

    private val COL_X = Dims.COL_X.toDouble()
    private val COL_W = Dims.COL_W.toDouble()

    /** The line under the heading, from y 114, as high as its lines of small text, and 1 px. */
    private const val DESC_Y = 114.0
    private const val DESC_TAIL = 1.0

    /**
     * The panel, 12 px under the line, and the controls 12 px under it. The panel is 196 high,
     * 22 px less than the design's, with 5 px over and under each row of icons: so the page fits
     * one screen in every language, the line under the heading on two lines and Lap average bar's
     * line on two lines at 24 px (owner, 2026-12-09, KE-105).
     */
    private const val PANEL_GAP = 12.0
    private const val PANEL_H = 196.0
    private const val CONTROLS_GAP = 12.0

    /** The icons' boxes, and their captions: the short name that fits 74 px at 15 px. */
    private const val ICON_BOX = 58
    private const val CAPTION_PX = 15.0
    private const val CAPTION_W = 74.0
}
