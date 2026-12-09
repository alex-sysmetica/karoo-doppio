package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.DemoField
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.asksLongNames
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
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
 * The screen `setupFont`, the second value's page, after Main size, which sets the main's bold
 * (owner, 2026-12-09, KE-105): the example pair in the rider's own style, SPEED and DISTANCE, and
 * under it Bold second value, Off or +1 to +3: how much heavier the example paints the second
 * value ([FieldShot.secondWeight]). With the second value in colour (Highlight Secondary) a second
 * strip, Main name and icon, Default or Muted, as Style offers it.
 *
 * Bold second value is kept for the rider until the fields draw it: in the page's view state only,
 * so no field on the ride reads it and nothing is stored. Main name and icon is the stored
 * setting, as in Style. Next goes on to `setup2` for a Baseline style, else to `setupZones`. The
 * page's own words are English only until the page is settled.
 */
object FontScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val next = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) { c ->
            val longNames = asksLongNames(c.ui.style)
            Outcome(go = Route(if (longNames) ScreenId.SETUP2 else ScreenId.SETUP_ZONES))
        }
        val second = weightOf(ctx, SECOND)
        return firstRunPage(ctx, SkipKind.SETUP, next, start = null) {
            heading(Trial.HEADING)
            fixedText("desc", TextStyle.SMALL, Trial.DESC, DESC)
            examplePair(
                a = Samples.demo(ctx, DemoFieldsGen.of(SPEED)).copy(secondWeight = second),
                b = Samples.demo(ctx, distance(ctx)).copy(secondWeight = second),
                spoken = Trial.EXAMPLE,
            )
            y = STRIPS_Y
            weightStrip(this, ctx, second)
            if (ctx.ui.style.highlight == Highlight.SECONDARY) toneStrip(this, ctx)
        }
    }

    /** Bold second value: Off or +1 to +3, kept in the page's view state. */
    private fun weightStrip(col: Column<BuildCtx>, ctx: BuildCtx, current: Int) =
        strip(col, ctx, SECOND, Trial.SECOND, WEIGHTS, current) { c, k ->
            val kept = c.view.folded.filterNot { it.startsWith("$SECOND=") }.toSet()
            Outcome(view = c.view.copy(folded = if (k == 0) kept else kept + "$SECOND=$k"))
        }

    /** Main name and icon, as Style offers it: Default or Muted, the stored setting. */
    private fun toneStrip(col: Column<BuildCtx>, ctx: BuildCtx) {
        val tones = listOf(
            MainTone.DEFAULT to StringIds.TONE_DEFAULT,
            MainTone.MUTED to StringIds.TONE_MUTED,
        )
        val current = tones.indexOfFirst { it.first == ctx.ui.style.mainTone }
        val words = tones.map { ctx.t[it.second] }
        strip(col, ctx, TONE, ctx.t[StringIds.MAIN_TONE], words, current) { c, k ->
            c.editor.style { it.copy(mainTone = tones[k].first) }
            null
        }
    }

    /**
     * One strip: its [name] over a segmented strip of [words], as wide as the screen less 12 px
     * each side, [current] picked; [pick] answers a press of the word at its index.
     */
    private fun strip(
        col: Column<BuildCtx>,
        ctx: BuildCtx,
        key: String,
        name: String,
        words: List<String>,
        current: Int,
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
            STRIP_GAP,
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

    /** The weight picked on the strip [key], 0 for Off. */
    private fun weightOf(ctx: BuildCtx, key: String): Int = ctx.view.folded
        .firstOrNull { it.startsWith("$key=") }
        ?.removePrefix("$key=")?.toIntOrNull() ?: 0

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
        const val DESC = "Heavier, and how it stands beside the main."
        const val EXAMPLE = "Example fields: SPEED 27.8 over 21.5, DISTANCE 128.4 over 45.6"
        const val SECOND = "Bold second value"
    }

    /** The first example: Style's SPEED 27.8 over 21.5. */
    private const val SPEED = "style_ms-1_a"

    /** The strips' keys (Bold second value's also in the page's view state), and its weights. */
    private const val SECOND = "weightSecond"
    private const val TONE = "mainTone"
    private val WEIGHTS = listOf("Off", "+1", "+2", "+3")

    /** The strips: under the example, 12 px from the screen's edges, their names 12 px in. */
    private const val STRIPS_Y = 292.0
    private const val EDGE = 12.0
    private const val STRIP_W = Dims.SCREEN_W - 2 * EDGE
    private const val NAME_IN = 12.0
    private const val NAME_GAP = 6
    private const val STRIP_GAP = 16
}
