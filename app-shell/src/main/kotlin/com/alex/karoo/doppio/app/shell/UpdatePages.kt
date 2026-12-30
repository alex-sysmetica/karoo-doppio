package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.gen.ReleasesGen
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.blocks.NextPill

/**
 * The pages a rider who is set up already gets once, at the first start after an update to
 * [VERSION] or a later one (KE-214): what is new, the settings that came with it, and the new
 * fields.
 *
 * - Next alone keeps every setting as it is. The last page's pill goes Home.
 * - ◀ goes back a page, and closes Doppio on the first. A rider who closes Doppio on the way gets
 *   them again at the next start, from the first page.
 * - The last page's pill and Skip end them ([endUpdate]), and so does the setup of a new install
 *   ([endSetup]), which asks for the same settings.
 */
object UpdatePages {
    /**
     * The version these pages came with, kept once a rider has gone through them. A later one
     * without pages of its own leaves it: whoever has seen them never gets them again.
     */
    const val VERSION = "1.1.0"

    /**
     * The version the pages say: the one the rider has just installed. Whoever comes to 1.1.1
     * straight from 1.0.0 reads 1.1.1 on them (KE-237).
     */
    val shown: String get() = ReleasesGen.all.first().version

    /** The pages, in their order. */
    val ALL: List<ScreenId> = listOf(
        ScreenId.UPDATE_NEW,
        ScreenId.NIGHT_NEW,
        ScreenId.VOICE_NEW,
        ScreenId.LANG_NEW,
        ScreenId.ZONES_NEW,
        ScreenId.SWITCH_NEW,
        ScreenId.CUSTOM_NEW,
        ScreenId.SPECIALS_NEW,
        ScreenId.DRAWER_NEW,
        ScreenId.BELL_NEW,
        ScreenId.TAP_NEW,
    )

    /**
     * The page after the one [ctx] is on; `null` on the last, and on a page that stands alone since
     * the rider has gone through them. A language with one voice has no page that asks for it.
     */
    fun after(ctx: BuildCtx): ScreenId? {
        val at = ALL.indexOf(ctx.route.screen)
        if (at < 0 || !ctx.updating) return null
        return ALL.drop(at + 1).firstOrNull { it != ScreenId.VOICE_NEW || ctx.voices != null }
    }

    /** The static pill of a page: Next, or Home where none follows. [press]: what it does first. */
    fun next(ctx: BuildCtx, press: (BuildCtx) -> Unit = {}): NextPill<BuildCtx> {
        val page = after(ctx)
            ?: return NextPill(ctx.t[StringIds.HOME], MarkIds.HOME) { c ->
                press(c)
                c.endUpdate()
                Outcome(reset = Route(ScreenId.HOME))
            }
        return NextPill(ctx.t[StringIds.NEXT], MarkIds.NEXT) { c ->
            press(c)
            Outcome(go = Route(page))
        }
    }
}

/** The rider has not gone through the [UpdatePages] yet. */
val BuildCtx.updating: Boolean get() = ui.state.updateSeen != UpdatePages.VERSION

/** The [UpdatePages] end, at their last page or by Skip: they never come again. */
fun BuildCtx.endUpdate() {
    val asked = voices != null
    editor.state {
        it.copy(updateSeen = UpdatePages.VERSION, voiceAsked = it.voiceAsked || asked)
    }
}
