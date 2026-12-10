package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.store.Editor
import com.alex.karoo.doppio.ui.KitTexts
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.UiCtx
import com.alex.karoo.doppio.ui.ViewState

// The context a screen is built in, and what it reads from the Android side. No Android type:
// what the shell needs from Android arrives as plain values or behind interfaces.

/**
 * Everything a screen and a press may read: the app's context of the UI kit. Filled for one
 * stack entry; in tests the harness fills it from a fixture line.
 *
 * [ui]: the four store records. [route], [view]: the route and the picker view state of the
 * entry being built. [t]: the app's texts in the app language. [valueNames]: the table value
 * names come from; English while Field names in English is on, else the app language. [names]:
 * the field names in the field-names language. [catalogue]: values, groups, house blends. [env]:
 * the values from the Android side. [root]: the entry is the bottom of the stack. [editor]: what
 * a press writes through. [texts]: the kit's words in the app language. [bold]: the setup's bold
 * trial as it is now, and [boldTrials] what a press writes it through.
 */
class BuildCtx(
    val ui: UiState,
    val route: Route,
    val view: ViewState,
    val t: Strings,
    val valueNames: Strings,
    val names: FieldNames,
    override val measure: TextMeasure,
    val fieldProbe: FieldProbe,
    val catalogue: Catalogue,
    val env: Env,
    val root: Boolean,
    val editor: Editor,
    override val texts: KitTexts,
    val debug: DebugHooks? = null,
    val bold: BoldTrial = BoldTrial(),
    val boldTrials: BoldTrials = BoldTrials.NONE,
) : UiCtx {
    override val screen: String get() = route.screen.id

    /** Settings › Accessibility › Top button arrows. */
    override val topButtonArrows: Boolean get() = ui.app.topButtonArrows

    /** Settings › Accessibility › Text on buttons. */
    override val buttonText: Boolean get() = ui.app.buttonText

    /**
     * Field names in English as it is in effect: the rider's switch, else on while the Karoo is
     * in English (`LangRule.fieldNamesEnglish`, KE-112).
     */
    val fieldNamesEnglish: Boolean get() = LangRule.fieldNamesEnglish(ui.app, env.karooEnglish)
}

/**
 * The setup's trial of heavier values (owner, 2026-12-09, KE-105): Bold main value ([main]) and
 * Bold second value ([second]), 0 (Off) to 3, as the setup's previews draw them. Main size sets
 * [main], the second value's page [second] (and [main] too for a Header style); Which cup is
 * yours? and both pages put both in their previews' style ([withBold]), so the plans draw them.
 * The app keeps it in memory for one run of the setup ([BoldTrialKeeper]), so Back, Next and a
 * new cup keep it; nothing is stored, and no field on the ride reads it yet.
 */
data class BoldTrial(val main: Int = 0, val second: Int = 0)

/** This shot with [bold] in its style: its plan draws Bold main value and Bold second value. */
fun FieldShot.withBold(bold: BoldTrial): FieldShot =
    copy(style = style.copy(mainBold = bold.main, secondBold = bold.second))

/** What a press writes the [BoldTrial] through: a pure change, old to new. */
fun interface BoldTrials {
    fun bold(f: (BoldTrial) -> BoldTrial)

    companion object {
        /** Writes nothing: a context with no trial to keep. */
        val NONE = BoldTrials { }
    }
}

/**
 * Where the app keeps the [BoldTrial]: [now], from [start], changed by each [bold]. A run of the
 * setup starts at Off ([startSetup]), and its end, done or skipped, sets it back to Off
 * ([endSetup]).
 */
class BoldTrialKeeper(start: BoldTrial = BoldTrial()) : BoldTrials {
    var now: BoldTrial = start
        private set

    override fun bold(f: (BoldTrial) -> BoldTrial) {
        now = f(now)
    }
}

/**
 * A run of the setup starts, from the introduction to the language: the bold trial is Off, also
 * after a run left with ◀.
 */
fun BuildCtx.startSetup() {
    boldTrials.bold { BoldTrial() }
}

/**
 * The setup ends, done or skipped: the language in effect is kept ([keepLanguage]), the intro is
 * done and the bold trial is Off again.
 */
fun BuildCtx.endSetup() {
    keepLanguage()
    editor.state { it.copy(introDone = true) }
    boldTrials.bold { BoldTrial() }
}

/**
 * While no language is picked, the language in effect becomes the picked one, and so does Field
 * names in English while the rider has not switched it: the first run's Language page is passed,
 * or the setup ends. A language the Karoo's time zone gave then stays on a trip abroad, and the
 * field names with it; a later change of the Karoo's language changes neither (owner,
 * 2026-12-10, KE-112).
 */
fun BuildCtx.keepLanguage() {
    val inEffect = t.lang
    val english = fieldNamesEnglish
    editor.app {
        it.copy(
            language = it.language ?: inEffect,
            fieldNamesEnglish = it.fieldNamesEnglish ?: english,
        )
    }
}

/**
 * The switches of a debug build's Debug section in Settings; `null` in a release build. They
 * live outside the stored settings: no id, no schema, never in a release.
 *
 * [rememberFirstRun]: off, every cold start of the app begins the first run again at Welcome.
 */
interface DebugHooks {
    val rememberFirstRun: Boolean

    fun setRememberFirstRun(on: Boolean)
}

/**
 * Everything a screen needs from the Android side, as plain values. A screen never asks Android
 * for anything else; a new need is a new value here.
 *
 * [versionName]: the app's version name as the screens show it. [systemLang]: the Karoo's
 * language as `LangRule.karoo` gives it (its time zone's while it is in English), else `null`.
 * [karooEnglish]: the Karoo's language is English, which turns Field names in English on while
 * the rider has not switched it (KE-112).
 * [notices]: the notices text. [animate]: Welcome's props may float (Reduce animation off and
 * the system's animator scale not 0). [animateHome]:
 * Home's rider may ride (Static Home image off and the system's animator scale not 0; KE-94).
 * [clock24h]: clock samples in 24 h, else 12 h. The Karoo's Key Button Icons setting is not
 * here: the app reads none.
 */
data class Env(
    val versionName: String,
    val systemLang: Lang?,
    val notices: String,
    val animate: Boolean,
    val clock24h: Boolean,
    val animateHome: Boolean = animate,
    val karooEnglish: Boolean = false,
)

/** The four stored records as one value: the ten Blends (Blend 1 first), style, app, state. */
data class UiState(
    val fields: List<FieldConfig>,
    val style: StyleSettings,
    val app: AppSettings,
    val state: AppState,
)

/**
 * How a pure screen asks the field for a measurement it needs for its own layout. The answers
 * come from the field engine, so a page shows what the field does.
 */
interface FieldProbe {
    /** The width of a zone chip that draws [word]. */
    fun chipWidth(word: String, of: Int, sizePx: Int, meter: Boolean): Double

    /** The lines of [name] as the field shows it beside [icons] icons. */
    fun shownName(
        name: FieldName,
        icons: Int,
        longNames: LongNames,
        cellKey: String = PreviewCell.KEY,
    ): List<String>

    /**
     * The first form of [name], the full name and then its short steps, whose width in the
     * field's label font at [sizePx] is at most [maxW], else its shortest form. For captions
     * under bare icons.
     */
    fun shortOf(name: FieldName, sizePx: Double, maxW: Double): String
}
