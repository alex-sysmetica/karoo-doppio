package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.Voices
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.NightNow
import com.alex.karoo.doppio.app.core.model.NightRule
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.Specials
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
 * [ui]: the store's records. [route], [view]: the route and the picker view state of the
 * entry being built. [t]: the app's texts in the app language. [valueNames]: the table value
 * names come from; English while Field names in English is on, else the app language. [names]:
 * the field names in the field-names language. [catalogue]: values, groups, house blends. [env]:
 * the values from the Android side. [root]: the entry is the bottom of the stack. [editor]: what
 * a press writes through. [texts]: the kit's words in the app language. [voices]: both voices of
 * the app language, `null` where it has the café's alone: the app then never asks how to talk
 * (KE-189). [askCapture]: opens Android's question whether Doppio may capture the screen (KE-216).
 * [phoneAsks]: what the page On your phone asks of Android, and [deleteShot]: deletes the capture
 * of that id for good (KE-238).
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
    val voices: Voices? = null,
    val askCapture: () -> Unit = {},
    val phoneAsks: PhoneAsks? = null,
    val deleteShot: (String) -> Unit = {},
) : UiCtx {
    override val screen: String get() = route.screen.id

    /** Settings › Accessibility › Top button arrows. */
    override val topButtonArrows: Boolean get() = ui.app.topButtonArrows

    /** Settings › Accessibility › Text on buttons. */
    override val buttonText: Boolean get() = ui.app.buttonText

    /**
     * The pages are in night colours ([NightRule]). A screen names no colour: it reads this for
     * the theme of the fields it shows.
     */
    val night: Boolean get() = NightRule.night(ui.app, env.night)

    /**
     * Field names in English as it is in effect: the rider's switch, else on while the Karoo is
     * in English (`LangRule.fieldNamesEnglish`, KE-112).
     */
    val fieldNamesEnglish: Boolean get() = LangRule.fieldNamesEnglish(ui.app, env.karooEnglish)
}

/**
 * The setup ends, done or skipped: the language in effect is kept ([keepLanguage]) and the intro
 * is done. What the setup set stays, Bold main value and Bold second value too: they are stored
 * in the style. The setup asks for what the pages after an update ask for, so a new rider never
 * gets those ([UpdatePages], KE-214), skipped or not. In a language with both [BuildCtx.voices] the
 * setup has a page that asks for one, so a rider who skipped it is not asked again; in another they
 * are, once it has them.
 */
fun BuildCtx.endSetup() {
    keepLanguage()
    val asked = voices != null
    editor.state {
        it.copy(
            introDone = true,
            voiceAsked = it.voiceAsked || asked,
            updateSeen = UpdatePages.VERSION,
        )
    }
}

/**
 * While no language is picked, the language in effect becomes the picked one, and so does Field
 * names in English while the rider has not switched it: the first run's Language page is passed,
 * or the setup ends. A language the Karoo's time zone gave then stays on a trip abroad, and the
 * field names with it; a later change of the Karoo's language changes neither (KE-112).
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
 * The switches and tools of a debug build's Debug page (Settings › Developer › Debug); `null` in
 * a release build. They live outside the stored settings: no id, no schema, never in a release.
 *
 * [rememberFirstRun]: off, every cold start of the app begins the first run again at Welcome.
 * [startTimingLab]: opens the timing lab on its own screen, which times what Bold main value and
 * Bold second value cost the ride host on this device and judges it against the pass limit
 * (KE-116).
 */
interface DebugHooks {
    val rememberFirstRun: Boolean

    fun setRememberFirstRun(on: Boolean)

    fun startTimingLab()
}

/**
 * Everything a screen needs from the Android side, as plain values. A screen never asks Android
 * for anything else; a new need is a new value here.
 *
 * [versionName]: the app's version name as the screens show it. [systemLang]: the Karoo's
 * language as `LangRule.karoo` gives it (its time zone's while it is in English), else `null`.
 * [karooEnglish]: the Karoo's language is English, which turns Field names in English on while
 * the rider has not switched it (KE-112).
 * [notices]: the notices text. [animate]: Welcome's props may float, and the example of Heart rate
 * and of Power may ride through its zones (Reduce animation off and the system's animator scale not
 * 0). [animateHome]: Home's rider may ride (Static Home image off and the system's animator scale
 * not 0; KE-94).
 * [night]: what the look of the pages can hang on, besides the rider's pick (KE-176).
 * [clock24h]: clock samples in 24 h, else 12 h. The Karoo's Key Button Icons setting is not
 * here: the app reads none. [captureDeclined]: the rider's last answer to a capture of the screen
 * is no (KE-216). [dev]: what Doppio DEV shows in place of its version, `null` in the
 * Doppio of a rider (KE-213). [captures]: the screenshots and videos, the newest first, and
 * [phone]: how far the link to a phone is (KE-238).
 */
data class Env(
    val versionName: String,
    val systemLang: Lang?,
    val notices: String,
    val animate: Boolean,
    val clock24h: Boolean,
    val night: NightNow,
    val animateHome: Boolean = animate,
    val karooEnglish: Boolean = false,
    val dev: DevBuild? = null,
    val captureDeclined: Boolean = false,
    val captures: List<CaptureItem> = emptyList(),
    val phone: PhoneState = PhoneState.Looking,
)

/**
 * Which build of Doppio DEV this is, as [home] and the footer of the [settings] say it. In no
 * language: nobody but whoever works on Doppio reads it.
 */
data class DevBuild(val home: String, val settings: String)

/**
 * The stored records as one value: the Blends (Blend 1 first), style, app, state, and the places
 * for specialty fields (the first one first).
 */
data class UiState(
    val fields: List<FieldConfig>,
    val style: StyleSettings,
    val app: AppSettings,
    val state: AppState,
    val specials: List<SpecialConfig> = List(Specials.COUNT) { SpecialConfig() },
)

/**
 * How a pure screen asks the field for a measurement it needs for its own layout. The answers
 * come from the field engine, so a page shows what the field does.
 */
interface FieldProbe {
    /** The width of a zone chip that draws [word]. */
    fun chipWidth(word: String, of: Int, sizePx: Int): Double

    /** The lines of [name] as the field shows it beside [icons] icons. */
    fun shownName(
        name: FieldName,
        icons: Int,
        longNames: LongNames,
        cellKey: String = PreviewCell.KEY,
    ): List<String>

    /**
     * Whether Long names changes how the field draws [name] beside [icons] icons, in the cell
     * with the least room for a name: where the name fits, both ways draw the same.
     */
    fun longNamesShow(name: FieldName, icons: Int): Boolean
}
