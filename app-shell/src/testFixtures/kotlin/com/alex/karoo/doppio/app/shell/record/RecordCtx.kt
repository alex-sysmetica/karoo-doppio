package com.alex.karoo.doppio.app.shell.record

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.NightNow
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.DebugHooks
import com.alex.karoo.doppio.app.shell.Env
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ShellTexts
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.ViewState

/**
 * The context a recording builds a screen in, and the one a test replays it in: the same values
 * either way, only the measurements differ. The Karoo is new, in the run's language, its time
 * zone `UTC` (so it guesses no country, KE-112), its clock 24 h, the app `1.0.0` ([VERSION_NAME]).
 */
object RecordCtx {
    /** The version name every recorded screen shows: a build's own changes with every PR. */
    const val VERSION_NAME = "1.0.0"

    /** The Karoo's time zone in a recording. */
    const val ZONE = "UTC"

    val catalogue: Catalogue = TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)

    /**
     * The context of [route] in [lang], with the records [editor] holds now. [probe] answers for
     * the field-names table of the context. [notices]: the notices text. [shown]: a state's own. The page `debug` alone
     * gets the debug build's hooks ([Debug]): every other page is recorded as a release shows it.
     */
    fun build(
        lang: Lang,
        editor: FakeEditor,
        route: Route,
        view: ViewState,
        root: Boolean,
        measure: TextMeasure,
        probe: (FieldNames) -> FieldProbe,
        notices: String,
        shown: RecordPlan.Shown = RecordPlan.Shown(),
    ): BuildCtx {
        val stored = editor.ui
        val appLang = LangRule.app(stored.app, lang.value, ZONE)
        val strings = StringTables.strings(appLang, stored.app.mechanicTexts)
        val fieldLang = LangRule.field(stored.app, lang.value, ZONE)
        val names = StringTables.fieldNames(fieldLang)
        return BuildCtx(
            ui = stored.copy(style = stored.style.copy(colour = shownColour(route.screen, stored))),
            route = route,
            view = view,
            t = strings,
            valueNames = StringTables.strings(fieldLang, stored.app.mechanicTexts),
            names = names,
            measure = measure,
            fieldProbe = probe(names),
            catalogue = catalogue,
            env = env(lang, stored, notices, shown),
            root = root,
            editor = editor,
            texts = ShellTexts(strings),
            debug = Debug.takeIf { route.screen == ScreenId.DEBUG },
            voices = StringTables.voices(appLang),
        )
    }

    /** The values from the Android side that a recording pins. */
    fun env(
        lang: Lang,
        ui: UiState,
        notices: String,
        shown: RecordPlan.Shown = RecordPlan.Shown(),
    ): Env = Env(
        versionName = VERSION_NAME,
        systemLang = lang,
        karooEnglish = LangRule.karooEnglish(lang.value),
        notices = notices,
        animate = !ui.app.reduceAnimation,
        clock24h = true,
        night = NightNow(),
        animateHome = ui.app.animateExamples,
        captures = shown.captures,
        phone = shown.phone,
    )

    /**
     * The colour a page wears: Doppio's own on the introduction until the rider has come to
     * Match your kit, else the stored one. As the app's `ShellController` does.
     */
    fun shownColour(screen: ScreenId, ui: UiState): ColourId =
        if (screen in INTRODUCTION && !ui.state.kitSeen && !ui.state.introDone) {
            ColourIds.DOPPIO
        } else {
            ui.style.colour
        }

    /** The pages before the first choice. */
    private val INTRODUCTION = setOf(
        ScreenId.WELCOME,
        ScreenId.INTRO1,
        ScreenId.INTRO2,
        ScreenId.INTRO3,
        ScreenId.INTRO4,
    )

    /** The stand-in for a debug build's hooks: the first run is remembered, the lab not run. */
    object Debug : DebugHooks {
        override val rememberFirstRun: Boolean = true

        override fun setRememberFirstRun(on: Boolean) = Unit

        override fun startTimingLab() = Unit
    }
}
