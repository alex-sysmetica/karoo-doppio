package com.alex.karoo.doppio.app.shell

/**
 * Every screen of the app, one constant each. Each constant carries [id], the screen's id, which
 * `ScreenFrame.id` and `UiCtx.screen` carry and the screen fixtures compare. A constant is that
 * id in UPPER_SNAKE.
 */
enum class ScreenId(val id: String) {
    WELCOME("welcome"),
    INTRO1("intro1"),
    INTRO2("intro2"),
    INTRO3("intro3"),
    INTRO4("intro4"),
    LANG("lang"),
    NIGHT("night"),
    NIGHT_NEW("nightNew"),
    VOICE("voice"),
    VOICE_NEW("voiceNew"),
    TINT("tint"),
    SETUP2("setup2"),
    SETUP1("setup1"),
    SETUP_SIZE("setupSize"),
    SETUP_FONT("setupFont"),
    SETUP_ZONES("setupZones"),
    DONE("done"),
    HOME("home"),
    FIELDS("fields"),
    FIELD("field"),
    BLENDS("blends"),
    PICK_VALUE("pickValue"),
    STYLE("style"),
    PRESETS("presets"),
    COLOUR("colour"),
    SETTINGS("settings"),
    NIGHT_SET("nightSet"),
    LANG_SET("langSet"),
    ACCESSIBILITY("accessibility"),
    VOICE_SET("voiceSet"),
    HOME_RIDER("homeRider"),
    DEVELOPER("developer"),
    DEBUG("debug"),
    WHATS_NEW("whatsnew"),
    CARD_COLOUR("cardColour"),
    CONTRIB("contrib"),
    ON_TAP("onTap"),
    LICENCES("licences"),
    HOWTO("howto"),
}
