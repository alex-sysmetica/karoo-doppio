package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.DemoField
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.BASELINE_PAGES
import com.alex.karoo.doppio.app.shell.blocks.EXAMPLE_PAIR_H
import com.alex.karoo.doppio.app.shell.blocks.SETUP_DESC
import com.alex.karoo.doppio.app.shell.blocks.SETUP_SPEED
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.asksBaselinePages
import com.alex.karoo.doppio.app.shell.blocks.examplePair
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedText
import com.alex.karoo.doppio.app.shell.blocks.setupHeading
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.Speak
import com.alex.karoo.doppio.ui.kit.segWidths

/**
 * The screen `setupFont`, the second value's page (KE-105): the example pair in the rider's own
 * style, SPEED and DISTANCE, and under it Bold second value, Off or +1 to +3: how much heavier
 * every field draws its second value ([Bold]). With the second value in colour (Highlight
 * Secondary) one more strip, Main name and icon, Muted or Default, as Style offers it.
 *
 * A Baseline style comes here from Main size, which holds Bold main value. A Header style has no
 * Main size page ([BASELINE_PAGES]): it comes from the cup, and the page, The values, holds Bold
 * main value above Bold second value.
 *
 * Every strip applies its stored setting at once, as Style's rows do, and the example draws the
 * rider's style, both bold settings in it. Next goes on to `setup2` for a Baseline style, else to
 * `setupZones`. The page's own words are English only until the page is settled.
 */
object FontScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val next = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) { c ->
            val baseline = asksBaselinePages(c.ui.style)
            Outcome(go = Route(if (baseline) ScreenId.SETUP2 else ScreenId.SETUP_ZONES))
        }
        val style = ctx.ui.style
        // Header has no Main size page: its main's bold is here too.
        val withMain = !asksBaselinePages(ctx.ui.style)
        val toned = ctx.ui.style.highlight == Highlight.SECONDARY
        // Three strips stand closer, so that the page still ends above the pills.
        val gap = if (withMain && toned) TIGHT_GAP else STRIP_GAP
        // The page starts on the first strip's pick, as every setup page starts on its own.
        val start = if (withMain) {
            "$MAIN-${style.mainBold.ordinal}"
        } else {
            "$SECOND-${style.secondBold.ordinal}"
        }
        return firstRunPage(ctx, SkipKind.SETUP, next, start = StopId(start)) {
            setupHeading(if (withMain) Trial.BOTH_HEADING else Trial.HEADING)
            fixedText(
                "desc",
                SETUP_DESC,
                TextStyle.SMALL,
                if (withMain) Trial.BOTH_DESC else Trial.DESC,
            )
            examplePair(
                a = Samples.demo(ctx, DemoFieldsGen.of(SETUP_SPEED)),
                b = Samples.demo(ctx, distance(ctx)),
                spoken = Trial.EXAMPLE,
            )
            y = STRIPS_Y
            if (withMain) mainStrip(this, ctx, style.mainBold.ordinal, gap)
            secondStrip(this, ctx, style.secondBold.ordinal, gap)
            if (toned) toneStrip(this, ctx, gap)
        }
    }

    /** Bold main value, for Header: Off or +1 to +3, stored ([StyleSettings.mainBold]). */
    private fun mainStrip(col: Column<BuildCtx>, ctx: BuildCtx, current: Int, gap: Int) =
        strip(col, ctx, MAIN, Trial.MAIN, WEIGHTS, current, gap) { c, k ->
            c.editor.style { it.copy(mainBold = Bold.entries[k]) }
            null
        }

    /** Bold second value: Off or +1 to +3, stored ([StyleSettings.secondBold]). */
    private fun secondStrip(col: Column<BuildCtx>, ctx: BuildCtx, current: Int, gap: Int) =
        strip(col, ctx, SECOND, Trial.SECOND, WEIGHTS, current, gap) { c, k ->
            c.editor.style { it.copy(secondBold = Bold.entries[k]) }
            null
        }

    /** Main name and icon, as Style offers it: Muted (the default) or Default, as stored. */
    private fun toneStrip(col: Column<BuildCtx>, ctx: BuildCtx, gap: Int) {
        val tones = listOf(
            MainTone.MUTED to StringIds.TONE_MUTED,
            MainTone.DEFAULT to StringIds.TONE_DEFAULT,
        )
        val current = tones.indexOfFirst { it.first == ctx.ui.style.mainTone }
        val words = tones.map { ctx.t[it.second] }
        strip(col, ctx, TONE, ctx.t[StringIds.MAIN_TONE], words, current, gap) { c, k ->
            c.editor.style { it.copy(mainTone = tones[k].first) }
            null
        }
    }

    /**
     * One strip: its [name] over a segmented strip of [words], as wide as the screen less 12 px
     * each side, [current] picked, [gap] px above the next; [pick] answers a press of the word at
     * its index.
     */
    private fun strip(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        key: String,
        name: String,
        words: List<String>,
        current: Int,
        gap: Int,
        pick: (BuildCtx, Int) -> Outcome?,
    ) {
        val lines = Lines.split(name, TextStyle.TITLE, STRIP_W - 2 * NAME_IN, ctx.measure)
        col.add(
            Text(
                ElementId("$key-name"),
                RectPx(EDGE + NAME_IN, 0.0, STRIP_W - 2 * NAME_IN, TextStyle.TITLE.pitchPx),
                style = TextStyle.TITLE,
                lines = lines,
            ),
            NAME_GAP,
        )
        val id = ElementId(key)
        val room = STRIP_W - 2.0 * Dims.SEG_INSET - Dims.SEG_GAP * (words.size - 1)
        col.add(
            Segmented(
                id = id,
                rect = Column.rect(Dims.SEG_H.toDouble(), x = EDGE, w = STRIP_W),
                options = words,
                selected = current,
                widths = segWidths(words, room, ctx.measure),
            ),
            gap,
        )
        words.forEachIndexed { k, word ->
            val selected = k == current
            col.stop(
                Stop(
                    id = StopId("$key-$k"),
                    element = id,
                    pill = if (selected) null else PillWord.SELECT,
                    spoken = Speak.option(
                        ctx,
                        word,
                        selected,
                        ctx.texts.positionOptionIn(k + 1, words.size, name),
                    ),
                    press = { c -> pick(c, k) },
                ),
            )
        }
    }

    /** The second example, as Main size's: DISTANCE 128.4 over 45.6 to the destination. */
    private fun distance(ctx: BuildCtx): DemoField {
        val main = requireNotNull(ctx.catalogue.byId(ValueIds.DISTANCE))
        val second = requireNotNull(ctx.catalogue.byId(ValueIds.DISTANCE_TO_DESTINATION))
        return DemoField(
            label = main.fieldName, main = main.id, second = second.id, icons = main.icons,
            secondIcon = second.secondIcon ?: second.icons.firstOrNull(),
            mainText = "128.4", secondText = "45.6", zone = null, extra = null,
        )
    }

    /** The page's words, English only while the page is a trial. */
    private object Trial {
        const val HEADING = "The second value"
        const val DESC = "Give the smaller number some weight."
        const val BOTH_HEADING = "The values"
        const val BOTH_DESC = "Give the numbers some weight."
        const val MAIN = "Bold main value"
        const val EXAMPLE = "Example fields: SPEED 27.8 over 21.5, DISTANCE 128.4 over 45.6"
        const val SECOND = "Bold second value"
    }

    /** The strips' keys, and the bold strips' weights, one per [Bold]. */
    private const val MAIN = "weightMain"
    private const val SECOND = "weightSecond"
    private const val TONE = "mainTone"
    private val WEIGHTS = listOf("Off", "+1", "+2", "+3")

    /** The strips: under the example, 12 px from the screen's edges, their names 12 px in. */
    private const val STRIPS_Y = (Dims.SETUP_CONTENT_Y + EXAMPLE_PAIR_H + 18).toDouble()
    private const val EDGE = 12.0
    private const val STRIP_W = Dims.SCREEN_W - 2 * EDGE
    private const val NAME_IN = 12.0
    private const val NAME_GAP = 6
    private const val STRIP_GAP = 16
    private const val TIGHT_GAP = 6
}
