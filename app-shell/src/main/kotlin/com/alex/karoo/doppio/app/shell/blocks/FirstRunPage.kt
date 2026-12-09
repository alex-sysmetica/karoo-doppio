package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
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
 * The scaffold of the twelve first-run pages, over the kit's [introPage]: the page dots from the
 * screen (the introduction's four pages, the setup's seven, none on `welcome`), the Skip pill of
 * [skip], the version name, the back pill unless [back] is `false` (with the exit mark when
 * [exit]: it closes the app), and [next] in the tone of its page: `PICTURE` on `welcome`,
 * `ACCENT` on `done`, else `ACTION`. `welcome` never shows the focus ring. The page's title and
 * everything else are its own [body].
 */
fun firstRunPage(
    ctx: BuildCtx,
    skip: SkipKind?,
    next: NextPill<BuildCtx>,
    start: StopId?,
    back: Boolean = true,
    exit: Boolean = false,
    body: Column<BuildCtx>.() -> Unit,
): ScreenFrame<BuildCtx> {
    val screen = ctx.route.screen
    val dots = when (screen) {
        in INTRO_PAGES ->
            PageDots(INTRO_PAGES.size, INTRO_PAGES.indexOf(screen), ctx.t[StringIds.INTRODUCTION])
        in SETUP_PAGES ->
            PageDots(SETUP_PAGES.size, SETUP_PAGES.indexOf(screen), ctx.t[StringIds.SETUP])
        else -> null
    }
    val tone = when (screen) {
        ScreenId.WELCOME -> PillTone.PICTURE
        ScreenId.DONE -> PillTone.ACCENT
        else -> PillTone.ACTION
    }
    return introPage(
        ui = ctx,
        dots = dots,
        skip = skip?.let { introSkip(ctx, it) },
        next = next.copy(tone = tone),
        version = ctx.env.versionName,
        start = start,
        back = back,
        exit = exit,
        // As the Karoo's own pages whose only stops are pills: no ring (owner, 2026-12-08,
        // KE-107). ● still rolls, ◀ still closes.
        showsRing = screen != ScreenId.WELCOME,
        body = body,
    )
}

/**
 * Which Skip pill a first-run page shows. [INTRO]: Skip, which drops the introduction from the
 * stack and goes to `lang`; its pill says Setup. [SETUP]: Skip setup, which marks the first run
 * done and resets to `home`; its pill says Home.
 */
enum class SkipKind { INTRO, SETUP }

private fun introSkip(ctx: BuildCtx, kind: SkipKind): IntroSkip<BuildCtx> = when (kind) {
    SkipKind.INTRO -> IntroSkip(
        word = ctx.t[StringIds.SKIP],
        pill = PillWord.SETUP,
        spoken = ctx.t[StringIds.SKIP_INTRO_LABEL],
        press = { Outcome(drop = ::inIntroduction, go = Route(ScreenId.LANG)) },
    )
    SkipKind.SETUP -> IntroSkip(
        word = ctx.t[StringIds.SKIP_SETUP],
        pill = PillWord.HOME,
        spoken = ctx.t[StringIds.SKIP_SETUP_LABEL],
        press = { c ->
            c.editor.state { it.copy(introDone = true) }
            Outcome(reset = Route(ScreenId.HOME))
        },
    )
}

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

/** The pages the setup's dots count, from the language to All set. */
private val SETUP_PAGES = listOf(
    ScreenId.LANG,
    ScreenId.TINT,
    ScreenId.SETUP2,
    ScreenId.SETUP1,
    ScreenId.SETUP_ZONES,
    ScreenId.SETUP_ICONS,
    ScreenId.DONE,
)
