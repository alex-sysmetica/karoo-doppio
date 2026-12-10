package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Env
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ShellTexts
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.ui.ViewState

/**
 * The context of one stack entry, as the app's controller makes it, in the surroundings of this
 * line: its language, its measurements, its probe answers, its version name. By default the line's
 * own entry at the bottom of the stack, which is what every line shows.
 *
 * The records are [editor]'s at the moment of the call, so a context made after a press holds what
 * the press wrote. `ui.style.colour` is the colour the page wears ([shownColour]); the editor
 * keeps the stored one.
 */
fun ScreenLine.ctx(
    editor: FakeEditor = FakeEditor(ui),
    route: Route = this.route,
    view: ViewState = this.view,
    root: Boolean = true,
): BuildCtx {
    val stored = editor.ui
    val strings = StringTables.strings(LangRule.app(stored.app, lang.value, NO_COUNTRY_ZONE))
    val fieldLang = LangRule.field(stored.app, lang.value, NO_COUNTRY_ZONE)
    val names = StringTables.fieldNames(fieldLang)
    return BuildCtx(
        ui = stored.copy(
            style = stored.style.copy(colour = shownColour(route.screen, stored)),
        ),
        route = route,
        view = view,
        t = strings,
        valueNames = StringTables.strings(fieldLang),
        names = names,
        measure = FixtureTextMeasure(lang),
        fieldProbe = FixtureFieldProbe(this, names),
        catalogue = catalogue,
        env = Env(
            versionName = versionName,
            systemLang = lang,
            karooEnglish = LangRule.karooEnglish(lang.value),
            notices = ScreenFixtures.notices(lang),
            animate = animate && !stored.app.reduceAnimation,
            clock24h = true,
            animateHome = animate && stored.app.animateExamples,
        ),
        root = root,
        editor = editor,
        texts = ShellTexts(strings),
    )
}

/**
 * The colour a page wears: Doppio's own on the introduction until the rider has come to Match your
 * kit, else the stored one.
 */
internal fun shownColour(screen: ScreenId, ui: UiState): ColourId =
    if (screen in INTRODUCTION && !ui.state.kitSeen && !ui.state.introDone) {
        ColourIds.DOPPIO
    } else {
        ui.style.colour
    }

/** The pages before the first choice. Leaving them drops them from the stack. */
private val INTRODUCTION = setOf(
    ScreenId.WELCOME,
    ScreenId.INTRO1,
    ScreenId.INTRO2,
    ScreenId.INTRO3,
    ScreenId.INTRO4,
)

private val catalogue: Catalogue = TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)

/** The fixtures' Karoo is in their line's language: its zone guesses none (KE-112). */
private const val NO_COUNTRY_ZONE = "UTC"
