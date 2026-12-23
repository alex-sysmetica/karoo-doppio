package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.core.model.StringId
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
import com.alex.karoo.doppio.app.shell.blocks.StripIds
import com.alex.karoo.doppio.app.shell.blocks.asksBaselinePages
import com.alex.karoo.doppio.app.shell.blocks.boldWords
import com.alex.karoo.doppio.app.shell.blocks.examplePair
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedText
import com.alex.karoo.doppio.app.shell.blocks.optionStrip
import com.alex.karoo.doppio.app.shell.blocks.setupDistance
import com.alex.karoo.doppio.app.shell.blocks.setupHeading
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims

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
 * `setupZones`.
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
            val heading =
                if (withMain) StringIds.SETUP_FONT_BOTH_HEADING else StringIds.SETUP_FONT_HEADING
            setupHeading(ctx.t[heading])
            fixedText(
                "desc",
                SETUP_DESC,
                TextStyle.SMALL,
                ctx.t[
                    if (withMain) StringIds.SETUP_FONT_BOTH_DESC else StringIds.BOLD_SECOND_HELP,
                ],
            )
            examplePair(
                a = Samples.demo(ctx, DemoFieldsGen.of(SETUP_SPEED)),
                b = Samples.demo(ctx, setupDistance(ctx)),
                spoken = ctx.t[StringIds.SETUP_FONT_EXAMPLE_LABEL],
            )
            y = STRIPS_Y
            if (withMain) mainStrip(this, ctx, style.mainBold.ordinal, gap)
            secondStrip(this, ctx, style.secondBold.ordinal, gap)
            if (toned) toneStrip(this, ctx, gap)
        }
    }

    /** Bold main value, for Header: Off or +1 to +3, stored ([StyleSettings.mainBold]). */
    private fun mainStrip(col: Column<BuildCtx>, ctx: BuildCtx, current: Int, gap: Int) =
        strip(col, ctx, MAIN, StringIds.BOLD_MAIN, boldWords(ctx), current, gap) { style, k ->
            style.copy(mainBold = Bold.entries[k])
        }

    /** Bold second value: Off or +1 to +3, stored ([StyleSettings.secondBold]). */
    private fun secondStrip(col: Column<BuildCtx>, ctx: BuildCtx, current: Int, gap: Int) =
        strip(col, ctx, SECOND, StringIds.BOLD_SECOND, boldWords(ctx), current, gap) { style, k ->
            style.copy(secondBold = Bold.entries[k])
        }

    /** Main name and icon, as Style offers it: Muted (the default) or Default, as stored. */
    private fun toneStrip(col: Column<BuildCtx>, ctx: BuildCtx, gap: Int) {
        val tones = listOf(
            MainTone.MUTED to StringIds.TONE_MUTED,
            MainTone.DEFAULT to StringIds.TONE_DEFAULT,
        )
        val current = tones.indexOfFirst { it.first == ctx.ui.style.mainTone }
        val words = tones.map { ctx.t[it.second] }
        strip(col, ctx, TONE, StringIds.MAIN_TONE, words, current, gap) { style, k ->
            style.copy(mainTone = tones[k].first)
        }
    }

    /** One strip ([optionStrip]), its box named [key], [gap] px above the next. */
    private fun strip(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        key: String,
        name: StringId,
        words: List<String>,
        current: Int,
        gap: Int,
        pick: (StyleSettings, Int) -> StyleSettings,
    ) {
        val ids = StripIds(name = "$key-name", box = key, stops = key)
        optionStrip(col, ids, ctx.t[name], words, current, gap) { c, k ->
            c.editor.style { pick(it, k) }
            null
        }
    }

    /** The strips' keys. */
    private const val MAIN = "weightMain"
    private const val SECOND = "weightSecond"
    private const val TONE = "mainTone"

    /** The first strip under the example, and the gaps between two. */
    private const val STRIPS_Y = (Dims.SETUP_CONTENT_Y + EXAMPLE_PAIR_H + 18).toDouble()
    private const val STRIP_GAP = 16
    private const val TIGHT_GAP = 6
}
