package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `debug`, opened from a debug build's Settings › Developer › Debug, which puts the
 * debug switch one level deeper: the switch Always start at Welcome, then the row Timing lab
 * (KE-116). Its rows are a debug build's alone; in a release build no row leads here, and the
 * page would be empty. English only, as the Debug row.
 */
object DebugScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> =
        menuPage(ctx, ctx.texts.upper("Debug"), top = Dims.TEXT_TOP) {
            rowList(
                this,
                SettingsScreen.debugSwitch(ctx) + SettingsScreen.debugTimingLab(ctx),
                gap = 0,
                toggleWords = false,
            )
        }
}
