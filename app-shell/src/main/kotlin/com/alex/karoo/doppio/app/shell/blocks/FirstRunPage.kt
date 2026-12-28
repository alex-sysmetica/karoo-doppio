package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.catalogue.DemoField
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.endSetup
import com.alex.karoo.doppio.app.shell.endUpdate
import com.alex.karoo.doppio.ui.Destination
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.blocks.IntroSkip
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.PageDots
import com.alex.karoo.doppio.ui.blocks.introPage
import com.alex.karoo.doppio.ui.kit.Column

/**
 * The scaffold of the first-run pages, over the kit's [introPage]: the page dots from the screen
 * (the introduction's four pages, the setup's seven to ten ([setupDots]), none on `welcome` and on
 * the pages after an update), the Skip pill of [skip], the [version] name unless `null`, the back
 * pill unless [back] is `false` (with the exit mark when [exit]: it closes the app), and [next] in
 * the tone of its page: `PICTURE` on `welcome`, `ACCENT` on `done` and on a page after an update
 * that goes to Home ([UpdatePages]), else `ACTION`. `welcome` never shows the focus ring. The
 * page's title and everything else are its own [body].
 */
fun firstRunPage(
    ctx: BuildCtx,
    skip: SkipKind?,
    next: NextPill<BuildCtx>,
    start: StopId?,
    back: Boolean = true,
    exit: Boolean = false,
    version: String? = ctx.env.versionName,
    body: Column<BuildCtx>.() -> Unit,
): ScreenFrame<BuildCtx> {
    val screen = ctx.route.screen
    val dots = when (screen) {
        in INTRO_PAGES ->
            PageDots(INTRO_PAGES.size, INTRO_PAGES.indexOf(screen), ctx.t[StringIds.INTRODUCTION])
        in SETUP_PAGES -> setupDots(ctx, screen)
        else -> null
    }
    val tone = when (screen) {
        ScreenId.WELCOME -> PillTone.PICTURE
        ScreenId.DONE -> PillTone.ACCENT
        in UpdatePages.ALL ->
            if (UpdatePages.after(ctx) != null) PillTone.ACTION else PillTone.ACCENT
        else -> PillTone.ACTION
    }
    return introPage(
        ui = ctx,
        dots = dots,
        skip = skip?.let { introSkip(ctx, it) },
        next = next.copy(tone = tone),
        version = version,
        start = start,
        back = back,
        exit = exit,
        // As the Karoo's own pages whose only stops are pills: no ring (KE-107). ● still rolls,
        // ◀ still closes.
        showsRing = screen != ScreenId.WELCOME,
        body = body,
    )
}

/**
 * Which Skip pill a first-run page shows. [INTRO]: Skip, which leaves the introduction
 * ([leaveIntroduction]); its pill says where to, Setup or Home. [SETUP]: Skip setup, which marks
 * the first run done and resets to `home`; its pill says Home. [UPDATE]: Skip, which ends the pages
 * after an update and resets to `home`, its pill says Home too.
 */
enum class SkipKind { INTRO, SETUP, UPDATE }

private fun introSkip(ctx: BuildCtx, kind: SkipKind): IntroSkip<BuildCtx> = when (kind) {
    SkipKind.INTRO -> IntroSkip(
        word = ctx.t[StringIds.SKIP],
        pill = if (ctx.tourAlone) PillWord.HOME else PillWord.SETUP,
        spoken = ctx.t[StringIds.SKIP_INTRO_LABEL],
        press = { c -> leaveIntroduction(c) },
    )
    SkipKind.SETUP -> IntroSkip(
        word = ctx.t[StringIds.SKIP_SETUP],
        pill = PillWord.HOME,
        spoken = ctx.t[StringIds.SKIP_SETUP_LABEL],
        press = { c ->
            c.endSetup()
            Outcome(reset = Route(ScreenId.HOME))
        },
    )
    SkipKind.UPDATE -> IntroSkip(
        word = ctx.t[StringIds.SKIP],
        pill = PillWord.HOME,
        press = { c ->
            c.endUpdate()
            Outcome(reset = Route(ScreenId.HOME))
        },
    )
}

/**
 * Leaves the introduction. Skip on its pages takes it, and so does Next on `intro4`.
 *
 * - In the first run: drops its entries from the stack, so ◀ never returns into it, and goes to
 *   `lang`.
 * - Shown alone ([tourAlone]): ends on `home`, as the setup does.
 */
fun leaveIntroduction(ctx: BuildCtx): Outcome = if (ctx.tourAlone) {
    Outcome(reset = Route(ScreenId.HOME))
} else {
    Outcome(drop = ::inIntroduction, go = Route(ScreenId.LANG))
}

/** The introduction is shown again to a rider who is set up (Settings › Developer): no setup. */
val BuildCtx.tourAlone: Boolean get() = ui.state.introDone

/** An entry of the introduction: leaving it drops these, so ◀ never returns into it. */
private fun inIntroduction(route: Destination): Boolean =
    (route as? Route)?.screen in INTRODUCTION

/** The introduction: `welcome` and its four pages. */
private val INTRODUCTION = setOf(
    ScreenId.WELCOME,
    ScreenId.INTRO1,
    ScreenId.INTRO2,
    ScreenId.INTRO3,
    ScreenId.INTRO4,
)

/** The pages the introduction's dots count. */
private val INTRO_PAGES = listOf(ScreenId.INTRO1, ScreenId.INTRO2, ScreenId.INTRO3, ScreenId.INTRO4)

/**
 * The setup's pages, from the language to All set. Light or dark app? comes after the colour,
 * which its pictures wear (KE-176), then, in a language with both voices only, How should Doppio
 * talk? (KE-189). After Which cup is yours? a Baseline style asks Main size, the second value's
 * page and When a name runs long; a Header style only the second value's page, which then also
 * holds the main's bold ([BASELINE_PAGES]).
 */
private val SETUP_PAGES = listOf(
    ScreenId.LANG,
    ScreenId.TINT,
    ScreenId.NIGHT,
    ScreenId.VOICE,
    ScreenId.SETUP1,
    ScreenId.SETUP_SIZE,
    ScreenId.SETUP_FONT,
    ScreenId.SETUP2,
    ScreenId.SETUP_ZONES,
    ScreenId.DONE,
)

/**
 * The pages only a Baseline style asks (KE-105): Main size, which Header does not read
 * (`FieldAssembler.style`), and When a name runs long, which only Baseline wraps or shortens.
 */
val BASELINE_PAGES = setOf(ScreenId.SETUP_SIZE, ScreenId.SETUP2)

/** The pages before Which cup is yours?: their dots never count [BASELINE_PAGES]. */
private val BEFORE_THE_CUP =
    setOf(ScreenId.LANG, ScreenId.TINT, ScreenId.NIGHT, ScreenId.VOICE)

/**
 * The setup's dots on [screen]: seven, one more in a language with both voices (KE-189), whose dot
 * drops in and out with the language picked, and two more for [BASELINE_PAGES] from Which cup is
 * yours? on while the style is Baseline (KE-105). Until the cup the setup leaves those two out;
 * there, with Baseline ticked, they drop in, and a Header pick takes them out. A page that not
 * every rider gets always counts itself.
 */
private fun setupDots(ctx: BuildCtx, screen: ScreenId): PageDots {
    val baseline = screen in BASELINE_PAGES ||
        screen !in BEFORE_THE_CUP && asksBaselinePages(ctx.ui.style)
    val voice = screen == ScreenId.VOICE || ctx.voices != null
    val pages = SETUP_PAGES.filter {
        (baseline || it !in BASELINE_PAGES) && (voice || it != ScreenId.VOICE)
    }
    return PageDots(
        count = pages.size,
        current = pages.indexOf(screen),
        group = ctx.t[StringIds.SETUP],
        gone = SETUP_PAGES.indices.filter { SETUP_PAGES[it] !in pages },
    )
}

/**
 * The example field of the cup, Main size and the second value's page: Style's SPEED 27.8 over
 * its average 21.5, the same on all three (KE-105).
 */
internal const val SETUP_SPEED = "style_ms-1_a"

/**
 * The second example field of Main size and of the second value's page: DISTANCE 128.4 over 45.6
 * to the destination, in the catalogue's own names and icons. Its main is wider than
 * [SETUP_SPEED]'s and still leaves room for its second value, so that Main size's Per field draws
 * the two mains at two sizes and Same for all at one (KE-105).
 */
internal fun setupDistance(ctx: BuildCtx): DemoField {
    val main = requireNotNull(ctx.catalogue.byId(ValueIds.DISTANCE))
    val second = requireNotNull(ctx.catalogue.byId(ValueIds.DISTANCE_TO_DESTINATION))
    return DemoField(
        label = main.fieldName, main = main.id, second = second.id, icons = main.icons,
        secondIcon = second.secondIcon ?: second.icons.firstOrNull(),
        mainText = "128.4", secondText = "45.6", zone = null, extra = null,
    )
}

/** Whether the setup asks [BASELINE_PAGES]: only for a Baseline style. */
fun asksBaselinePages(style: StyleSettings): Boolean = style.layout == Layout.BASELINE
