package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.SETUP_DESC
import com.alex.karoo.doppio.app.shell.blocks.SkipKind
import com.alex.karoo.doppio.app.shell.blocks.firstRunPage
import com.alex.karoo.doppio.app.shell.blocks.fixedText
import com.alex.karoo.doppio.app.shell.blocks.setupHeading
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `setupZones`, Zones, the last step before All set: under the setup's dots, Skip,
 * heading and line it is the page about zones that a rider gets after an update ([zonePage]), so
 * whoever starts with Doppio can set as much as one who comes from an older version (KE-237). It
 * scrolls, under the blur of the first-run pages.
 */
object ZonesScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val next = NextPill<BuildCtx>(ctx.t[StringIds.NEXT], MarkIds.NEXT) {
            Outcome(go = Route(ScreenId.DONE))
        }
        return firstRunPage(ctx, SkipKind.SETUP, next, FIRST_ZONE_SETTING) {
            setupHeading(ctx.t[StringIds.SETUP_ZONES_HEADING])
            fixedText("desc", SETUP_DESC, TextStyle.SMALL, ctx.t[StringIds.SETUP_ZONES_DESC])
            y = Dims.SETUP_CONTENT_Y.toDouble()
            zonePage(ctx)
        }
    }
}
