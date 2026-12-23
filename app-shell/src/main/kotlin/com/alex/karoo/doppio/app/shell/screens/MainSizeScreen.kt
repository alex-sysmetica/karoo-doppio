package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.NEXT
import com.alex.karoo.doppio.app.shell.blocks.SETUP_DESC
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.StripIds
import com.alex.karoo.doppio.app.shell.blocks.boldWords
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.grownText
import com.alex.karoo.doppio.app.shell.blocks.optionStrip
import com.alex.karoo.doppio.app.shell.blocks.setupDistance
import com.alex.karoo.doppio.app.shell.blocks.setupHeading
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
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
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import kotlin.math.floor

/**
 * The screen `setupSize`, Main size, after Which cup is yours? (KE-105): two cards, Per field
 * (the default) and Same for all, each with the same two example fields as its pick draws them,
 * a narrow main beside a wide one ([setupDistance]), and under them a strip, Bold main value:
 * Off to +3.
 *
 * A pick applies Main size at once and moves the focus to Next, which goes on to the second
 * value's page (`setupFont`). The strip applies Bold main value at once, as the ride fields draw
 * it; the cards' previews read both bold settings from the rider's style.
 */
object MainSizeScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val next = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) {
            Outcome(go = Route(ScreenId.SETUP_FONT))
        }
        return firstRunPage(ctx, SkipKind.SETUP, next, start = null) {
            setupHeading(ctx.t[StringIds.SETUP_SIZE_HEADING])
            y = grownText("desc", ctx.t[StringIds.SETUP_SIZE_DESC], SETUP_DESC) + GRID_GAP
            cards(this, ctx)
            boldWeight(this, ctx)
        }
    }

    /** The two cards, one under the other, 12 px from the screen's edges. */
    private fun cards(col: Column<BuildCtx>, ctx: BuildCtx) {
        val current = ctx.ui.style.mainSize
        // Per field first, the default (KE-105).
        val options = listOf(
            MainSize.PER_FIELD to StringIds.PER_FIELD,
            MainSize.SAME to StringIds.SAME_FOR_ALL,
        )
        val scale = floor((CARD_W - 2 * INSIDE - FIELD_GAP) / 2 / PREVIEW_W * 100).div(100)
            .coerceAtMost(MAX_SCALE)
        val h = FieldOptionCard.byNameHeight(scale, 1, FIELDS_TOP)
        options.forEachIndexed { k, (value, caption) ->
            val words = Lines.split(ctx.t[caption], TextStyle.CAPTION, CAPTION_W, ctx.measure)
            val id = ElementId("ms-$k")
            val selected = value == current
            val patch = StylePatch(mainSize = value)
            col.add(
                FieldOptionCard(
                    id = id,
                    rect = RectPx(EDGE, 0.0, CARD_W, h),
                    fields = listOf(
                        Samples.demo(ctx, DemoFieldsGen.of(DEMOS.getValue(value)), patch),
                        Samples.demo(ctx, setupDistance(ctx), patch),
                    ),
                    caption = words,
                    tickAt = TickAt.BY_NAME,
                    selected = selected,
                    scale = scale,
                    fieldsTop = FIELDS_TOP,
                ),
                CARD_GAP,
            )
            col.stop(
                Stop(
                    id = StopId(id.id),
                    element = id,
                    pill = if (selected) null else PillWord.SELECT,
                    spoken = Speak.option(
                        ctx,
                        ctx.t[caption],
                        selected,
                        ctx.texts.positionOption(k + 1, options.size),
                    ),
                    press = { c ->
                        c.editor.style { it.copy(mainSize = value) }
                        Outcome(focus = NEXT)
                    },
                ),
            )
        }
        col.start = StopId("ms-${maxOf(0, options.indexOfFirst { it.first == current })}")
    }

    /**
     * Bold main value: how much heavier every field draws its main value, Off or +1 to +3
     * ([Bold]), stored in the rider's style. Its name over a segmented strip as wide as the
     * cards.
     */
    private fun boldWeight(col: Column<BuildCtx>, ctx: BuildCtx) {
        val current = ctx.ui.style.mainBold.ordinal
        col.y += WEIGHT_ABOVE - CARD_GAP
        optionStrip(
            col,
            StripIds(name = "boldName", box = "bold", stops = "bold"),
            name = ctx.t[StringIds.BOLD_MAIN],
            words = boldWords(ctx),
            current = current,
        ) { c, k ->
            c.editor.style { it.copy(mainBold = Bold.entries[k]) }
            null
        }
    }

    /** The first example of each pick: Style's own Main size cards'. */
    private val DEMOS = mapOf(MainSize.SAME to "style_ms-0_a", MainSize.PER_FIELD to "style_ms-1_a")

    /** Cards 12 px from the edges, 8 px apart, their fields 8 px under the top, 80 % at most. */
    private const val EDGE = 12.0
    private const val CARD_W = Dims.SCREEN_W - 2 * EDGE
    private const val CARD_GAP = 8
    private const val INSIDE = 12.0
    private const val FIELD_GAP = 6.0
    private const val FIELDS_TOP = 8.0
    private const val MAX_SCALE = 0.8
    private const val PREVIEW_W = PreviewCell.W.toDouble()
    private const val CAPTION_W = CARD_W - 54

    /** The cards 6 px under the line under the heading; the switch 12 px under the cards. */
    private const val GRID_GAP = 6.0
    private const val WEIGHT_ABOVE = 14
}
