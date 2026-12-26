package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.blocks.navItem
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * The screen `accessibility`, opened from Settings › Accessibility, which puts the switches one
 * level deeper. Four switches, each flipping its setting while the page stays: Reduce animation,
 * Static Home image (the stored `animateExamples` shown inverted), Top button arrows and Text on
 * buttons; over them, in a language with both voices, the row How Doppio talks, which names
 * the voice in use and opens the page with both (KE-189). The title is the row's own name in
 * capitals, so it reads in every language the row does.
 */
object AccessibilityScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val app = ctx.ui.app
        val title = ctx.texts.upper(ctx.t[StringIds.ACCESSIBILITY])
        return menuPage(ctx, title, top = Dims.TEXT_TOP) {
            rowList(
                this,
                listOfNotNull(
                    voice(ctx).takeIf { ctx.voices != null },
                    SettingsScreen.switch(
                        ctx, "sRed", StringIds.REDUCE_ANIMATION,
                        StringIds.SETTINGS_REDUCE_ANIMATION_HELP, app.reduceAnimation,
                    ) { it.copy(reduceAnimation = !it.reduceAnimation) },
                    SettingsScreen.switch(
                        ctx, "sHome", StringIds.STATIC_HOME_IMAGE,
                        StringIds.SETTINGS_STATIC_HOME_IMAGE_HELP, !app.animateExamples,
                    ) { it.copy(animateExamples = !it.animateExamples) },
                    SettingsScreen.switch(
                        ctx, "sTabs", StringIds.TOP_BUTTON_ARROWS,
                        StringIds.SETTINGS_TOP_BUTTON_ARROWS_HELP, app.topButtonArrows,
                    ) { it.copy(topButtonArrows = !it.topButtonArrows) },
                    SettingsScreen.switch(
                        ctx, "sText", StringIds.TEXT_ON_BUTTONS,
                        StringIds.SETTINGS_TEXT_ON_BUTTONS_HELP, app.buttonText,
                    ) { it.copy(buttonText = !it.buttonText) },
                ),
                gap = 0,
                toggleWords = false,
            )
        }
    }

    private fun voice(ctx: BuildCtx): PickerItem<BuildCtx> {
        val title = ctx.t[StringIds.VOICE_ROW]
        val inUse = ctx.t[VoiceScreen.nameOf(ctx.ui.app.mechanicTexts)]
        return navItem(ctx, "rVoice", title, inUse, ctx.texts.joinPeriod(title, inUse)) {
            Outcome(go = Route(ScreenId.VOICE_SET))
        }
    }
}
