package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.ui.Destination
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenRegistry

/**
 * The app's screens for the UI kit: every [ScreenId] mapped to its screen. A file that serves
 * two ids switches on `ctx.route.screen`. The app pushes only [Route]s, so the route is cast
 * back here.
 */
object Screens : ScreenRegistry<BuildCtx> {
    override fun screen(route: Destination): Screen<BuildCtx> = when ((route as Route).screen) {
        ScreenId.WELCOME -> WelcomeScreen
        ScreenId.INTRO1 -> Intro1Screen
        ScreenId.INTRO2 -> Intro2Screen
        ScreenId.INTRO3 -> Intro3Screen
        ScreenId.INTRO4 -> Intro4Screen
        ScreenId.LANG -> LanguageScreen
        ScreenId.UPDATE_NEW -> UpdateScreen
        ScreenId.LANG_NEW -> NewLanguagesScreen
        ScreenId.NIGHT -> NightScreen
        ScreenId.NIGHT_NEW -> NightScreen
        ScreenId.NIGHT_SET -> NightScreen
        ScreenId.VOICE -> VoiceScreen
        ScreenId.VOICE_NEW -> VoiceScreen
        ScreenId.VOICE_SET -> VoiceScreen
        ScreenId.HOME_RIDER -> HomeRiderScreen
        ScreenId.TINT -> ColourScreen
        ScreenId.SETUP2 -> LongNamesScreen
        ScreenId.SETUP1 -> PresetsScreen
        ScreenId.SETUP_SIZE -> MainSizeScreen
        ScreenId.SETUP_FONT -> FontScreen
        ScreenId.SETUP_ZONES -> ZonesScreen
        ScreenId.ZONES_NEW -> NewZonesScreen
        ScreenId.SWITCH_NEW -> NewSwitchScreen
        ScreenId.CUSTOM_NEW -> NewCustomStyleScreen
        ScreenId.SPECIALS_NEW -> NewSpecialsScreen
        ScreenId.DRAWER_NEW -> NewDrawerScreen
        ScreenId.BELL_NEW -> NewBellScreen
        ScreenId.TAP_NEW -> NewTapScreen
        ScreenId.DONE -> HowToScreen
        ScreenId.HOME -> HomeScreen
        ScreenId.FIELDS -> FieldsScreen
        ScreenId.FIELD -> FieldScreen
        ScreenId.BLENDS -> BlendsScreen
        ScreenId.PICK_VALUE -> ValuePickerScreen
        ScreenId.SPECIALS -> SpecialsScreen
        ScreenId.SPECIAL -> SpecialScreen
        ScreenId.SPECIAL_CARD -> SpecialCardScreen
        ScreenId.SPECIAL_PLACE -> SpecialPlaceScreen
        ScreenId.HOUSE_TRIOS -> HouseTriosScreen
        ScreenId.STYLE -> StyleScreen
        ScreenId.PRESETS -> PresetsScreen
        ScreenId.COLOUR -> ColourScreen
        ScreenId.SETTINGS -> SettingsScreen
        ScreenId.LANG_SET -> LanguageScreen
        ScreenId.ACCESSIBILITY -> AccessibilityScreen
        ScreenId.CARD_COLOUR -> CardColourScreen
        ScreenId.ON_TAP -> OnTapScreen
        ScreenId.TRIM -> TrimScreen
        ScreenId.TAP_ALL -> TapAllScreen
        ScreenId.DEVELOPER -> DeveloperScreen
        ScreenId.DEBUG -> DebugScreen
        ScreenId.WHATS_NEW -> WhatsNewScreen
        ScreenId.CONTRIB -> ContribScreen
        ScreenId.LICENCES -> LicencesScreen
        ScreenId.HOWTO -> HowToScreen
        ScreenId.SHOTS -> ShotsScreen
        ScreenId.SHOT -> ShotScreen
        ScreenId.SHOT_DELETE -> ShotDeleteScreen
        ScreenId.PHONE -> PhoneScreen
    }
}
