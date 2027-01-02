package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Cup
import com.alex.karoo.doppio.app.shell.TrimGeometry
import com.alex.karoo.doppio.app.shell.blocks.smallText
import com.alex.karoo.doppio.app.shell.ownColour
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.optionList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `trim`: Trim the peaks (KE-240), opened by its row on the page of a Blend, or of a
 * card of a Trio, that has the lowest, the highest or the average air temperature of the ride. On top
 * a winter ride as a picture, its two warm peaks dashed ([TrimGeometry]); then two texts, when it
 * helps and where it guesses wrong; under them Off and On, each with what counts then, the stored
 * one with the tick. ● stores a choice and goes back, as on the page On tap.
 *
 * The page is higher than the screen in most languages. It scrolls under a blur at both ends, as a
 * first-run page does ([ScreenFrame.blursEdges]), and it opens with the stored choice whole and as
 * much of the picture as that leaves ([ScreenFrame.wholeStart]).
 */
object TrimScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val cup = Cup.of(ctx.route)
        val current = cup.of(ctx.ui).trimPeaks
        val title = ctx.t[StringIds.TRIM_PEAKS]
        val page = menuPage(ctx, ctx.texts.upper(title), top = Dims.BAR_H, exit = ctx.root) {
            chart(this, ctx)
            smallText(this, ctx, "when", StringIds.TRIM_WHEN, TEXT_GAP)
            smallText(this, ctx, "guess", StringIds.TRIM_GUESS, OPTIONS_GAP)
            val items = Choice.entries.map { item(ctx, cup, it, it.on == current, title) }
            optionList(this, items, gap = Dims.LIST_GAP)
            start = StopId(Choice.entries.first { it.on == current }.id)
        }
        val scrolls = page.contentHeight > Dims.SCREEN_H
        return page.copy(onGrey = true, wholeStart = true, blursEdges = scrolls)
    }

    /** The ride, from edge to edge under the title bar, and the names of its two peaks on it. */
    private fun chart(col: Column<BuildCtx>, ctx: BuildCtx) {
        val colour = ctx.ui.ownColour(ctx.route) ?: ctx.ui.style.colour
        val top = col.y
        col.add(
            Picture(
                id = ElementId("chart"),
                rect = Column.rect(TrimGeometry.H.toDouble(), x = 0.0, w = TrimGeometry.W.toDouble()),
                picture = PictureIds.TRIM_PEAKS.ref(colour),
                radius = 0,
                animated = false,
            ),
            CHART_GAP,
        )
        fun name(id: String, text: StringId, x: Int, y: Int, align: TextAlign) = col.put(
            Text(
                id = ElementId(id),
                rect = Column.rect(Heights.text(TextStyle.SMALL, 1), x.toDouble(), NAME_W)
                    .copy(y = top + y),
                style = TextStyle.SMALL,
                lines = listOf(ctx.t[text]),
                align = align,
            ),
        )
        val (home, cafe) = TrimGeometry.HOME_X to TrimGeometry.CAFE_X - TrimGeometry.NAME_W / 2
        name("home", StringIds.TRIM_HOME, home, TrimGeometry.HOME_Y, TextAlign.START)
        name("cafe", StringIds.TRIM_CAFE, cafe, TrimGeometry.CAFE_Y, TextAlign.CENTER)
    }

    private enum class Choice(
        val id: String,
        val on: Boolean,
        val word: StringId,
        val sub: StringId,
    ) {
        OFF("trim-off", false, StringIds.OFF, StringIds.TRIM_OFF_SUB),
        ON("trim-on", true, StringIds.ON, StringIds.TRIM_ON_SUB),
    }

    private fun item(
        ctx: BuildCtx,
        cup: Cup,
        choice: Choice,
        selected: Boolean,
        group: String,
    ): PickerItem<BuildCtx> {
        val name = ctx.t[choice.word]
        val sub = ctx.t[choice.sub]
        val lines = Lines.split(name, TextStyle.TITLE, OPTION_W, ctx.measure)
        val subLines = Lines.split(sub, TextStyle.SUB, OPTION_W, ctx.measure)
        val id = ElementId(choice.id)
        return PickerItem(
            Option(
                id = id,
                rect = Column.listRect(Heights.listOption(lines.size, subLines.size)),
                variant = OptionVariant.VALUE,
                title = lines,
                sub = subLines,
                lead = null,
                flag = null,
                sample = emptyList(),
                selected = selected,
                enabled = true,
                onGrey = true,
            ),
            Stop(
                id = StopId(id.id),
                element = id,
                pill = PillWord.SELECT,
                spoken = Speak.option(
                    ctx,
                    ctx.texts.joinPeriod(name, sub),
                    selected,
                    ctx.texts.positionOptionGroup(
                        choice.ordinal + 1, Choice.entries.size, group,
                    ),
                ),
                press = { c ->
                    if (!selected) cup.edit(c.editor) { it.copy(trimPeaks = choice.on) }
                    Outcome(pop = 1)
                },
            ),
        )
    }

    private const val NAME_W = TrimGeometry.NAME_W.toDouble()

    /** Under the chart, between the two texts, and over the options. */
    private const val CHART_GAP = 16
    private const val TEXT_GAP = 12
    private const val OPTIONS_GAP = 20

    /** The width of an option's texts: the card less its paddings and the tick. */
    private const val OPTION_W = 382.0
}
