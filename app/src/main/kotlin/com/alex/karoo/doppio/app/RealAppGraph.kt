package com.alex.karoo.doppio.app

import android.app.Application
import android.content.Context
import android.os.Environment
import android.os.Looper
import android.os.StatFs
import android.os.SystemClock
import com.alex.karoo.doppio.app.capture.CaptureShelf
import com.alex.karoo.doppio.app.capture.ProjectionGrabber
import com.alex.karoo.doppio.app.capture.ScreenCapture
import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.catalogue.TableCatalogue
import com.alex.karoo.doppio.app.core.catalogue.gen.GroupTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.HouseBlendTableGen
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.FieldEngine
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.gen.IconInkGen
import com.alex.karoo.doppio.app.core.i18n.FieldNames
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.Voices
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.store.SettingsCodec
import com.alex.karoo.doppio.app.field.AndroidFieldMetrics
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.FontSelfCheck
import com.alex.karoo.doppio.app.field.IconPaths
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.karoo.KarooPort
import com.alex.karoo.doppio.app.karoo.LiveKarooLink
import com.alex.karoo.doppio.app.karoo.SdkKarooPort
import com.alex.karoo.doppio.app.log.DebugLog
import com.alex.karoo.doppio.app.log.DebugWatch
import com.alex.karoo.doppio.app.log.debugLog
import com.alex.karoo.doppio.app.phone.PhoneLink
import com.alex.karoo.doppio.app.phone.ShotsSite
import com.alex.karoo.doppio.app.phone.WebFiles
import com.alex.karoo.doppio.app.ride.AndroidDisplaySource
import com.alex.karoo.doppio.app.ride.AndroidLocaleSource
import com.alex.karoo.doppio.app.ride.AndroidThemeSource
import com.alex.karoo.doppio.app.ride.CaptureBeeps
import com.alex.karoo.doppio.app.ride.DisplaySource
import com.alex.karoo.doppio.app.ride.FileRideLog
import com.alex.karoo.doppio.app.ride.KarooPageSource
import com.alex.karoo.doppio.app.ride.LocaleSource
import com.alex.karoo.doppio.app.ride.NightSource
import com.alex.karoo.doppio.app.ride.PageSource
import com.alex.karoo.doppio.app.ride.PlaceKeeper
import com.alex.karoo.doppio.app.ride.RideLog
import com.alex.karoo.doppio.app.ride.RidePolicies
import com.alex.karoo.doppio.app.ride.SessionTrace
import com.alex.karoo.doppio.app.ride.ThemeSource
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.PhoneLinks
import com.alex.karoo.doppio.app.shell.gen.ReleasesGen
import com.alex.karoo.doppio.app.shell.screens.Screens
import com.alex.karoo.doppio.app.shell.web.ShotsWebPage
import com.alex.karoo.doppio.app.shell.web.WebLook
import com.alex.karoo.doppio.app.shell.web.WebPage
import com.alex.karoo.doppio.app.shell.web.WebStorage
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.PrefsKeyValue
import com.alex.karoo.doppio.app.store.RuntimeStore
import com.alex.karoo.doppio.app.ui.AppPalette
import com.alex.karoo.doppio.app.values.BootClock
import com.alex.karoo.doppio.app.values.ValueHub
import com.alex.karoo.doppio.kit.phone.OwnWifi
import com.alex.karoo.doppio.ui.ScreenRegistry
import java.security.SecureRandom
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * The process's graph. [port] `null` means the port over the Karoo's system service of [app];
 * the debug tools pass another one. `::RealAppGraph` resolves to the one-argument constructor.
 *
 * It builds the settings' store and the two logs first, then the fonts, and writes the fonts'
 * report to the log once.
 * Everything else follows. The settings' store reads its file at its first read, not here. That
 * of the runtime is read here: the captures start with the rider's last answer (KE-216).
 */
class RealAppGraph(app: Application, port: KarooPort?) : AppGraph {
    constructor(app: Application) : this(app, null)

    // Before the logs: the debug log asks it for its switch when the graph cannot be built.
    override val config: ConfigStore = ConfigStore(
        PrefsKeyValue(app.getSharedPreferences(SettingsCodec.FILE, Context.MODE_PRIVATE)),
        newestRelease = ReleasesGen.all.first().version,
    )

    /** Written while `AppSettings.debugLogs` is on; see the end of the class. */
    private val debug: DebugLog = debugLog(app, ::recordsLogs, ::watched).also {
        Timber.plant(it.tree)
        it.catchCrashes()
    }

    override val log: RideLog = FileRideLog(app, debug)

    override val fonts: FontBook = FontBook(app).also { fonts ->
        log.i("fonts ${FontSelfCheck.run(fonts).line()}")
    }

    /**
     * The process's scope: the link and the readings run in it. It never ends. A failure nothing
     * caught is logged, never thrown at the process.
     */
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            CoroutineExceptionHandler { _, t -> log.e("graph.uncaught", t) },
    )

    override val icons: IconPaths = FieldIconPaths

    override val cardsAgain = CardsAgain()

    override val runtime: RuntimeStore = RuntimeStore(
        PrefsKeyValue(app.getSharedPreferences(SettingsCodec.RUNTIME_FILE, Context.MODE_PRIVATE)),
    )

    override val catalogue: Catalogue =
        TableCatalogue(ValueTableGen, GroupTableGen, HouseBlendTableGen)

    override val port: KarooPort = port ?: SdkKarooPort(app, log)

    override val link: KarooLink =
        LiveKarooLink(
            this.port, scope, log, untold = SessionTrace.SUN_STREAMS,
            now = SystemClock::elapsedRealtime,
        )

    override val grabber = ProjectionGrabber(app, log)

    override val capture = ScreenCapture(
        grabber,
        CoroutineScope(
            SupervisorJob() + Dispatchers.Main.immediate +
                CoroutineExceptionHandler { _, t -> log.e("capture.uncaught", t) },
        ),
        runtime.captureDeclined,
        kept = { shelf.refresh() },
        sound = { sound ->
            (this.port as? SdkKarooPort)?.let { CaptureBeeps.play(sound, it.service::dispatch, log) }
        },
        log,
    )

    override val values: ValueHub = ValueHub(
        link,
        catalogue,
        memory = runtime,
        now = System::currentTimeMillis,
        sinceBoot = BootClock(app),
        scope = scope,
        log = log,
    )

    override val policies: RidePolicies = RidePolicies()

    override val theme: ThemeSource = AndroidThemeSource(app)

    private val display: DisplaySource = AndroidDisplaySource(app, scope)

    override val page: PageSource =
        KarooPageSource(link, policies, display, now = SystemClock::elapsedRealtime)

    override val locale: LocaleSource = AndroidLocaleSource(app)

    override val shelf = CaptureShelf(app, scope, log)

    override val phone = PhoneLink(
        // A new thing to share with a phone is one line more here, and a name in PhoneLinks.
        mapOf(PhoneLinks.SHOTS to ShotsSite(shelf, WebFiles(app), ::shotsPage)),
        ownWifi(app),
        goodbye = { WebPage(appStrings(), webLook()).goodbye(files = PhoneLinks.SHOTS) },
        lost = { WebPage(appStrings(), webLook()).lost() },
        scope,
        log,
    )

    override val night: NightSource =
        NightSource(theme, link.ride, locale, place = { runtime.place }, System::currentTimeMillis)

    override val fieldLane: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)

    override val engine: FieldEngine = fieldEngine(
        if (BuildConfig.DEBUG) ({ check(Looper.myLooper() != Looper.getMainLooper()) }) else null,
    )

    override val uiEngine: FieldEngine = fieldEngine(
        if (BuildConfig.DEBUG) ({ check(Looper.myLooper() == Looper.getMainLooper()) }) else null,
    )

    override val screens: ScreenRegistry<BuildCtx> = Screens

    private val watch = DebugWatch(
        config,
        link,
        theme,
        locale,
        display,
        ownTypes = "TYPE_EXT::${BuildConfig.EXTENSION_ID}::",
        log = log,
    )

    // The last step: it reads the members above from another thread. The debug log keeps its
    // lines until the switch is read here, so none of the start is lost.
    init {
        scope.launch {
            config.app.map { it.debugLogs }.distinctUntilChanged().collectLatest { on ->
                // Read before the log writes its first head, so no change falls between the two.
                val before = if (on) watch.snapshot() else null
                debug.set(on)
                if (before != null) watch.run(before)
            }
        }
    }

    init {
        scope.launch { PlaceKeeper(link, config.app, locale, runtime).run() }
        // So that the list is there when the app opens on the page of the captures.
        shelf.refresh()
    }

    /**
     * The Karoo's own Wi-Fi, with a name and a password of this Karoo's that are made once, when
     * they are first needed. A phone knows a Wi-Fi by its name, so two Karoos with one name and
     * two passwords would keep it out of both.
     */
    private fun ownWifi(app: Application) = OwnWifi(
        app,
        name = { WIFI_NAME + letters(app, WIFI_TAIL, WIFI_TAIL_LENGTH) },
        secret = { letters(app, WIFI_PASSWORD, WIFI_LENGTH) },
        log::i,
    )

    /** [length] letters that stay the same on this Karoo, kept as [key]. */
    private fun letters(app: Application, key: String, length: Int): String {
        val kept = app.getSharedPreferences(PHONE_FILE, Context.MODE_PRIVATE)
        return kept.getString(key, null) ?: List(length) {
            WIFI_LETTERS[SecureRandom().nextInt(WIFI_LETTERS.length)]
        }.joinToString("").also { kept.edit().putString(key, it).apply() }
    }

    /** The phone's pages of the captures in the app's language, voice, clock and colour of now. */
    private fun shotsPage(): ShotsWebPage {
        val disk = StatFs(Environment.getDataDirectory().path)
        val storage = WebStorage(
            used = disk.totalBytes - disk.availableBytes,
            total = disk.totalBytes,
            own = shelf.items.value.sumOf { it.bytes },
        )
        return ShotsWebPage(appStrings(), policies.clock24h.on(locale), webLook(), storage)
    }

    private fun webLook(): WebLook = AppPalette.webLook(config.style.value.colour)

    private fun appStrings(): Strings =
        strings(LangRule.app(config.app.value, locale.system.value, locale.zone().id))

    private fun recordsLogs(): Boolean = config.app.value.debugLogs

    private fun watched(): List<String> = watch.lines()

    override fun strings(lang: Lang): Strings =
        StringTables.strings(lang, config.app.value.mechanicTexts)

    override fun voices(lang: Lang): Voices? = StringTables.voices(lang)

    override fun fieldNames(lang: Lang): FieldNames = StringTables.fieldNames(lang)

    /**
     * A field engine with metrics of its own. [callCheck] runs before each call: the thread
     * check of a debug build, `null` in a release build.
     */
    private fun fieldEngine(callCheck: (() -> Unit)?) = FieldEngine(
        tokens = FieldTokensGen,
        cells = CellTableGen,
        iconInk = IconInkGen,
        iconChoices = IconChoicesGen,
        headerIcons = HeaderIconsGen,
        baselineIcons = BaselineIconsGen,
        metrics = AndroidFieldMetrics(fonts, icons),
        callCheck = callCheck,
    )

    private companion object {
        /** The settings of the link to a phone: a file of its own, as they are this Karoo's. */
        const val PHONE_FILE = "phone"
        const val WIFI_PASSWORD = "wifi_password"

        const val WIFI_TAIL = "wifi_name"
        const val WIFI_LENGTH = 12
        const val WIFI_TAIL_LENGTH = 3

        /** What a phone's list of Wi-Fis shows, before the tail. Android wants the beginning. */
        const val WIFI_NAME = "DIRECT-K3-Doppio-"

        /** Letters and digits that nobody takes for each other, to be typed by hand if need be. */
        const val WIFI_LETTERS = "abcdefghjkmnpqrstuvwxyz23456789"
    }
}
