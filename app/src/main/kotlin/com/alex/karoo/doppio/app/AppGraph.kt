package com.alex.karoo.doppio.app

import com.alex.karoo.doppio.app.capture.CaptureShelf
import com.alex.karoo.doppio.app.capture.ProjectionGrabber
import com.alex.karoo.doppio.app.capture.ScreenCapture
import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.Voices
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.IconPaths
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.karoo.KarooPort
import com.alex.karoo.doppio.app.phone.PhoneLink
import com.alex.karoo.doppio.app.ride.LocaleSource
import com.alex.karoo.doppio.app.ride.NightSource
import com.alex.karoo.doppio.app.ride.PageSource
import com.alex.karoo.doppio.app.ride.RideLog
import com.alex.karoo.doppio.app.ride.RidePolicies
import com.alex.karoo.doppio.app.ride.ThemeSource
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.RuntimeStore
import com.alex.karoo.doppio.app.values.ValueHub
import com.alex.karoo.doppio.ui.ScreenRegistry
import kotlinx.coroutines.CoroutineDispatcher

/**
 * Everything the process shares: one graph for the extension service and the app, so a setting
 * reaches a live field without IPC.
 *
 * A field engine and its caches are never used by two calls at once, so there are two: [engine]
 * runs on [fieldLane] only, [uiEngine] on the main thread only. [fonts] and [icons] are
 * immutable and shared; a painter never is.
 */
interface AppGraph {
    val config: ConfigStore
    val runtime: RuntimeStore

    /** The port under [link]. Read only to reach the Karoo's system service. */
    val port: KarooPort

    /** The one connection to the Karoo, ref-counted. */
    val link: KarooLink

    /** Asks for the Control Center cards again: a card's Open removes that card. */
    val cardsAgain: CardsAgain

    /** The captures of the Karoo's screen that a tap on a field starts. Main thread only. */
    val capture: ScreenCapture

    /** What [capture] reads the screen with: it holds the rider's consent. Main thread only. */
    val grabber: ProjectionGrabber

    /** The screenshots and videos that are kept (KE-238). */
    val shelf: CaptureShelf

    /** The link of the page On your phone (KE-238). Main thread only. */
    val phone: PhoneLink

    /** Readings by value id. */
    val values: ValueHub
    val catalogue: Catalogue

    /** Used on [fieldLane] only. */
    val engine: FieldEngine

    /** Used on the main thread only. */
    val uiEngine: FieldEngine
    val fonts: FontBook
    val icons: IconPaths
    val theme: ThemeSource

    /** What the look of the app's own pages hangs on, besides the rider's pick (KE-176). */
    val night: NightSource
    val page: PageSource
    val locale: LocaleSource
    val policies: RidePolicies

    /** Any thread. */
    val log: RideLog

    /** The app's screens. Used by the app UI only. */
    val screens: ScreenRegistry<BuildCtx>

    /**
     * One plan at a time: every plan of [engine] (ride and previews) and its metrics' row
     * probes run here. The ride paint and send run on each host's own lane.
     */
    val fieldLane: CoroutineDispatcher

    /** The texts of [lang] in the voice the rider picked, where it has both (KE-189). */
    fun strings(lang: Lang): Strings

    /** Both voices of [lang]; `null` where it has the café's alone. */
    fun voices(lang: Lang): Voices?

    fun fieldNames(lang: Lang): FieldNames
}
