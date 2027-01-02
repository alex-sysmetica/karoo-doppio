package com.alex.karoo.doppio.app.ui

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.provider.Settings
import com.alex.karoo.doppio.app.AppGraph
import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.DevMark
import com.alex.karoo.doppio.app.PageLink
import com.alex.karoo.doppio.app.capture.CaptureActivity
import com.alex.karoo.doppio.app.core.catalogue.Catalogue
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.i18n.Strings
import com.alex.karoo.doppio.app.core.i18n.Voices
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.AppState
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.NightNow
import com.alex.karoo.doppio.app.core.model.NightRule
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.core.model.gen.PictureIds
import com.alex.karoo.doppio.app.core.store.Editor
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.DebugHooks
import com.alex.karoo.doppio.app.shell.DevBuild
import com.alex.karoo.doppio.app.shell.Env
import com.alex.karoo.doppio.app.shell.PhoneAsks
import com.alex.karoo.doppio.app.shell.PhoneRefusal
import com.alex.karoo.doppio.app.shell.PhoneStep
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.ShellTexts
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.shell.UpdatePages
import com.alex.karoo.doppio.app.shell.ownColour
import com.alex.karoo.doppio.app.store.ConfigStore
import com.alex.karoo.doppio.app.store.PrefsKeyValue
import com.alex.karoo.doppio.app.ui.elements.FieldDeps
import com.alex.karoo.doppio.app.ui.elements.FieldViews
import com.alex.karoo.doppio.ui.Effect
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.android.AndroidTextMeasure
import com.alex.karoo.doppio.ui.android.IconSlots
import com.alex.karoo.doppio.ui.android.PictureSlots
import com.alex.karoo.doppio.ui.android.ShellHost
import com.alex.karoo.doppio.ui.android.elements.ElementViewFactory
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.engine.ShellEngine
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Doppio's navigator on Android: it holds the [ShellState], feeds every [ShellEvent] to
 * [ShellEngine.reduce], shows the frame on [host] and runs the effects. It is the [Editor] a
 * press writes through, over `ConfigStore.edit`. Main thread only.
 *
 * [start] is the stack to open with; `null` opens on what [launch] says. Nothing shows until the
 * first [send], `ShellEvent.Refresh`.
 *
 * Each context ([ctx]) reads the stores at the moment the engine asks, so the frame after a press
 * holds what the press wrote. A change of the stores that no `reduce` made, or of the Karoo's
 * language, its time zone (the zone can give the app language, KE-112) or of what the night hangs
 * on ([NightSource], KE-176), sends `Refresh` while [watch] runs, and so does another clock or
 * animator setting when the rider comes back to the app (KE-163): all that the last frame was built
 * from is kept ([Built]), and a collector or the zone's receiver that sees anything else builds the
 * frame again. The collectors are dispatched, never run in place, so they run only after the
 * `reduce` that wrote returned. The one look in place is at the activity's start, outside any
 * `reduce`.
 *
 * The page wears the colour of its top entry: Doppio's own on `welcome` and `intro1` … `intro4`
 * until the rider has reached Match your kit or finished the first run, that of a field on the
 * pages about it when its style has one of its own (KE-221), else the rider's. When
 * that colour changes, the host gets a new [UiDeps] with the frame and binds its views again; the
 * page that leaves keeps its own colour on its way out (KE-163). So it is with night mode, which
 * is the other half of what a page wears ([Look], KE-176): when it comes or goes, by the rider's
 * pick, with the Karoo or with the sun, the whole page fades over at once.
 */
class ShellController(
    private val activity: Activity,
    private val graph: AppGraph,
    start: ShellState?,
) : Editor {
    private val engine = ShellEngine(graph.screens)
    private val fonts = AppFonts(graph.fonts)
    private val measure = AndroidTextMeasure(fonts)
    private val probe = AndroidFieldProbe(graph.uiEngine)
    private val icons = IconSlots(activity)
    private val pictures = pictures(activity.applicationContext, graph.config)
    private val previews = FieldPreviews(graph.engine, graph.fieldLane, graph.log)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val thumbs = CaptureThumbs(graph.shelf, scope)
    private val notices: String by lazy { readNotices() }
    private val debug: DebugHooks? =
        if (BuildConfig.DEBUG) DebugTools(activity) else null
    private var watching: Job? = null

    /**
     * The Karoo's time zone changed. Android sends no configuration change for it, and the zone
     * can change the app language while the Karoo is in English (KE-112). Main thread.
     */
    private val zoneChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            graph.log.d { "ui.zone changed" }
            refreshIfStale()
        }
    }

    private var zoneWatched = false

    private val phoneAsks = object : PhoneAsks {
        override fun ownWifi() = graph.phone.useOwn()

        override fun show(step: PhoneStep) = graph.phone.show(step)

        override fun again() = graph.phone.again()

        // Both, as Android 12 asks: with the coarse one alone it makes no Wi-Fi. The link looks
        // again by itself, so a yes needs nothing more.
        override fun allow() = if (refused) {
            val app = "package:${activity.packageName}"
            settings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)
        } else {
            askedAgain = askedAgain || refusedOnce()
            activity.requestPermissions(
                arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION),
                LOCATION_REQUEST,
            )
        }

        override fun openLocation() = settings(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    }

    /** The rider said no for good: Android asks no more, and only its settings can allow it. */
    private var refused = false

    /**
     * The question was open before, or the rider has said no to it. Android tells a no for good and
     * a first question left without an answer in the same way, so only then is it the former.
     */
    private var askedAgain = false

    private fun refusedOnce(): Boolean =
        activity.shouldShowRequestPermissionRationale(ACCESS_FINE_LOCATION)

    /** Android's answer to [PhoneAsks.allow], or to another question of the activity's. */
    fun answered(request: Int) {
        if (request != LOCATION_REQUEST) return
        val no = activity.checkSelfPermission(ACCESS_FINE_LOCATION) != PERMISSION_GRANTED
        refused = no && askedAgain && !refusedOnce()
        askedAgain = true
        graph.log.d { "phone.location no=$no refused=$refused" }
        if (no) graph.phone.refused(if (refused) PhoneRefusal.FOR_GOOD else PhoneRefusal.ONCE)
    }

    /** Opens a page of Android's settings. */
    private fun settings(action: String, about: String? = null) = try {
        activity.startActivity(Intent(action, about?.let(Uri::parse)))
    } catch (e: ActivityNotFoundException) {
        graph.log.w("ui.settings $action: $e")
    }

    /** The server for a phone runs ([serve]). */
    private var serving = false
    private val sleeps = Runnable(::sleepOrWait)
    private var linked = false

    /**
     * What the frame on screen was built from and what the last context read: the stores, the
     * language and the device's settings (KE-115).
     */
    private val guard = ShownGuard<Built>()

    /** The stores and the language the frame on screen was built from. */
    private val builtFrom: Read? get() = guard.built?.read

    /** The navigator state: the stack and the ring. */
    var state: ShellState = start ?: read().let { launch(it.ui.state, graph.voices(it.appLang)) }
        private set

    /** The frame on screen; `null` before the first [send]. */
    var frame: ShellFrame<BuildCtx>? = null
        private set

    /** What the last event announced, `null` when it said nothing. A `Refresh` keeps it. */
    var said: Said? = null
        private set

    /** What the page on screen wears. */
    private var look: Look = look(top, read())

    /** What the host's views draw with, in [look]. */
    private var deps: UiDeps = deps(look)

    /** The theme the next start's window was last told ([NightWindow.starting]). */
    private var startsIn: Int =
        NightWindow.startingTheme(graph.config.app.value, graph.night.now())

    /** The app language and the voice of the frame shown last; `null` before the first. */
    private var shownTexts: Pair<Lang, Boolean>? = null

    /** Whether a new language, voice or night fades in; not for what changed out of sight. */
    private var fades = true

    /** Shows the frames. Taps and drags come back through [send]. */
    val host: ShellHost = ShellHost(activity, factory(), deps, ::send)

    init {
        if (look.night) NightWindow.under(activity, deps.palette.page)
        NightWindow.starting(activity, startsIn)
    }

    /** The route of the top entry. */
    val top: Route get() = state.stack.last().route as Route

    /**
     * Runs [event]: the engine reduces it, the frame that follows is shown and the effects run,
     * all before this returns, as the host needs for a drag. Nothing runs once the activity is
     * finishing.
     *
     * A page drag comes once per animation frame. While nothing the screen on display was built
     * from has changed, the engine scrolls that screen as it is instead of building it again
     * (KE-115): a long page then follows the finger as smoothly as it glides after ▲ ▼. A strip
     * drag and ▲ ▼ read it the same way, and build once only when they move the chip strip.
     */
    fun send(event: ShellEvent) = send(event, stale = false)

    /** [stale]: no event of the rider, but a frame that no longer holds ([refreshIfStale]). */
    private fun send(event: ShellEvent, stale: Boolean) {
        if (activity.isFinishing) return
        val before = state
        // The route, the view and the root are the state's, which only an event changes.
        val shown = guard.shownFor(event, frame?.screen) { read().let { Built(it, env(it)) } }
        val reduced = engine.reduce(state, event, ::ctx, shown)
        state = reduced.state
        frame = reduced.frame
        guard.showing(reduced.frame.screen, shown)
        if (isLogged(event, stale)) {
            graph.log.d { "ui.event $event ${where(before)} -> ${where(reduced.state)}" }
        }
        if (event != ShellEvent.Refresh) {
            said = reduced.effects.filterIsInstance<Effect.Say>().lastOrNull()?.said as Said?
        }
        val built = builtFrom ?: read()
        host.reduceMotion = built.ui.app.reduceAnimation
        // A new app language changes every word at once, another voice many of them, night mode
        // every colour: the page fades over (KE-105, KE-176, KE-189).
        val texts = built.appLang to built.ui.app.mechanicTexts
        val night = look.night
        val dressed = dressed(built)
        val turned = look.night != night
        if (shownTexts != null && (texts != shownTexts || turned) && fades) host.fadeNextFrame()
        shownTexts = texts
        // The examples are drawn again in the other look, some only after others are shown: until
        // the rider's next event their lines would tell when it turned.
        if (turned) previews.logs = false else if (!stale) previews.logs = true
        host.show(reduced.frame, dressed, still = !fades)
        if (watching != null) serve(top.screen == ScreenId.PHONE)
        reduced.effects.forEach(::run)
    }

    /** What a start from the launcher's icon opens over the stack on screen; `null`: nothing. */
    fun fromIcon(): ShellState? =
        read().let { fromIcon(state, it.ui.state, graph.voices(it.appLang)) }

    /** Replaces the stack by [start], as the debug extras ask, and shows it. */
    fun open(start: ShellState) {
        state = start
        said = null
        send(ShellEvent.Refresh)
    }

    /**
     * Builds the frame again on every change of the stores, the Karoo's language, its time zone or
     * what the night hangs on (KE-176) that the frame on screen does not hold, and readies the
     * previews now and after every style change. From the activity's start to its stop. Meanwhile
     * it holds the connection to the Karoo, which says whether a ride is active.
     *
     * Each start looks once in place, before anything shows: what changed while the app was away,
     * the clock setting too, is there at once. No fade then: it would start from a look nobody saw
     * go, a white flash for a rider who comes back after dusk.
     */
    fun watch() {
        watching?.cancel()
        if (!linked) {
            graph.link.acquire()
            linked = true
        }
        fades = false
        refreshIfStale()
        fades = true
        graph.shelf.refresh()
        serve(top.screen == ScreenId.PHONE)
        if (!zoneWatched) {
            // A protected system broadcast: no permission, and no app can send it.
            activity.registerReceiver(zoneChanged, IntentFilter(Intent.ACTION_TIMEZONE_CHANGED))
            zoneWatched = true
        }
        watching = scope.launch {
            launch { graph.config.style.collect { previews.warm() } }
            val config = graph.config
            merge(
                config.fields, config.specials, config.style, config.app, config.state,
                graph.locale.system, graph.night.turns, graph.runtime.captureDeclined,
                graph.shelf.items, graph.phone.state,
            ).collect { refreshIfStale() }
        }
    }

    /**
     * Runs the server for a phone while the page with its QR code is on screen (KE-238), and
     * keeps the screen on meanwhile: when no phone has asked for anything for [AWAKE_MS], a Karoo
     * that is forgotten there goes to sleep, and the server ends with the page.
     */
    private fun serve(on: Boolean) {
        val onPage = top.screen == ScreenId.PHONE
        if (!onPage) graph.phone.close()
        if (on == serving) return
        serving = on
        host.removeCallbacks(sleeps)
        host.keepScreenOn = on
        if (on) {
            // Files may have gone since, over USB for one.
            graph.shelf.refresh()
            graph.phone.open()
            host.postDelayed(sleeps, AWAKE_MS)
        } else if (onPage) {
            graph.phone.pause()
        }
    }

    private fun sleepOrWait() {
        val left = AWAKE_MS - graph.phone.quietMs
        host.keepScreenOn = left > 0
        // A phone that asks again before the Karoo sleeps keeps it awake once more.
        host.postDelayed(sleeps, if (left > 0) left else WOKEN_MS)
    }

    /** Builds the frame on screen again when it was built from anything else than is so now. */
    private fun refreshIfStale() {
        if (guard.stale { read().let { Built(it, env(it)) } }) {
            send(ShellEvent.Refresh, stale = true)
        }
    }

    fun unwatch() {
        watching?.cancel()
        watching = null
        serve(false)
        if (linked) {
            graph.link.release()
            linked = false
        }
        if (zoneWatched) {
            activity.unregisterReceiver(zoneChanged)
            zoneWatched = false
        }
    }

    /** The activity is gone: nothing runs any more. */
    fun close() {
        if (activity.isFinishing) graph.phone.close()
        scope.cancel()
        previews.close()
    }

    override fun field(slot: Slot, f: (FieldConfig) -> FieldConfig) =
        graph.config.edit { field(slot, f) }

    override fun special(slot: SpecialSlot, f: (SpecialConfig) -> SpecialConfig) =
        graph.config.edit { special(slot, f) }

    override fun style(f: (StyleSettings) -> StyleSettings) = graph.config.edit { style(f) }

    override fun app(f: (AppSettings) -> AppSettings) = graph.config.edit { app(f) }

    override fun state(f: (AppState) -> AppState) = graph.config.edit { state(f) }

    /**
     * The context of [entry]: the stores as they are now, its route and picker view, the two
     * languages, the colour its page wears, and [root], whether the engine builds it at the
     * bottom of the stack. The records are read one after the other on the main thread; an
     * edit from another thread in between is caught by the next `Refresh`.
     */
    private fun ctx(entry: Entry, root: Boolean): BuildCtx {
        val now = read()
        val env = env(now)
        guard.lastRead = Built(now, env)
        val route = entry.route as Route
        val style = now.ui.style.copy(colour = shownColour(route.screen, now.ui))
        val t = graph.strings(now.appLang)
        val fieldLang = now.fieldLang
        return BuildCtx(
            ui = now.ui.copy(style = style),
            route = route,
            view = entry.view,
            t = t,
            valueNames = graph.strings(fieldLang),
            names = graph.fieldNames(fieldLang),
            measure = measure,
            fieldProbe = probe,
            catalogue = graph.catalogue,
            env = env,
            root = root,
            editor = this,
            texts = ShellTexts(t),
            debug = debug,
            voices = graph.voices(now.appLang),
            askCapture = {
                activity.startActivity(Intent(activity, CaptureActivity::class.java))
            },
            phoneAsks = phoneAsks,
            deleteShot = graph.shelf::deleteSoon,
        )
    }

    /** What a context reads of the device besides [read]: the 12/24 h clock, the animator. */
    private fun env(now: Read): Env {
        val app = now.ui.app
        return Env(
            versionName = BuildConfig.VERSION_NAME,
            dev = DevMark.ofThisBuild?.let { DevBuild(home = it.short, settings = it.long) },
            systemLang = LangRule.karoo(now.tag, now.zone),
            karooEnglish = LangRule.karooEnglish(now.tag),
            night = now.night,
            notices = notices,
            animate = !app.reduceAnimation && ValueAnimator.areAnimatorsEnabled(),
            clock24h = graph.policies.clock24h.on(graph.locale),
            animateHome = app.animateExamples && ValueAnimator.areAnimatorsEnabled(),
            captureDeclined = graph.runtime.captureDeclined.value,
            captures = graph.shelf.items.value,
            phone = graph.phone.state.value,
        )
    }

    private fun read(): Read {
        val config = graph.config
        val ui = UiState(
            fields = config.fields.value,
            style = config.style.value,
            app = config.app.value,
            state = config.state.value,
            specials = config.specials.value,
        )
        return Read(
            ui,
            tag = graph.locale.system.value,
            zone = graph.locale.zone().id,
            night = graph.night.now(),
        )
    }

    /** What the page of the top entry draws with: new when it wears another look. */
    private fun dressed(read: Read): UiDeps {
        val now = look(top, read)
        if (now != look) {
            val turned = now.night != look.night
            look = now
            deps = deps(now)
            if (turned) NightWindow.under(activity, deps.palette.page)
        }
        val theme = NightWindow.startingTheme(read.ui.app, read.night)
        if (theme != startsIn) {
            startsIn = theme
            NightWindow.starting(activity, theme)
        }
        return deps
    }

    private fun run(effect: Effect) {
        when (effect) {
            is Effect.Say -> announce(effect.said as Said)
            Effect.Leave -> activity.finish()
        }
    }

    /** Speaks [said] in the app language; a value name in the field-names language. */
    // The Karoo runs Android 12; the announcement is what the app's design asks for there.
    @Suppress("DEPRECATION")
    private fun announce(said: Said) {
        val now = builtFrom ?: read()
        val t = graph.strings(now.appLang)
        val valueNames = graph.strings(now.fieldLang)
        host.announceForAccessibility(said.text(t, valueNames, graph.catalogue))
    }

    private fun factory(): ElementViewFactory = ElementViewFactory.withKitViews().also {
        FieldViews.register(it, FieldDeps(previews, graph.fonts, graph.icons, thumbs))
    }

    private fun deps(look: Look) = UiDeps(
        AppPalette.of(look.colour, look.night),
        fonts,
        icons,
        pictures.inLook(look.pictures),
    )

    /** The notices the Licences screen shows: the APK's asset, read once. */
    private fun readNotices(): String = try {
        activity.assets.open(NOTICES).bufferedReader().use { it.readText() }
    } catch (e: IOException) {
        Timber.w(e, "ui.notices missing")
        ""
    }

    /** What a page wears: a rider colour, by day or at [night]. */
    internal data class Look(val colour: ColourId, val night: Boolean) {
        /** The look of its pictures ([PictureSlots.inLook]): at night the files `pic_…_night`. */
        val pictures: String? get() = if (night) "night" else null
    }

    /** What a context reads: the stores and the language [read], the device's settings [env]. */
    internal data class Built(val read: Read, val env: Env)

    /**
     * The records, the Karoo's language tag and its time zone, and the two languages they give;
     * [night]: what the pages' look can hang on.
     */
    internal data class Read(
        val ui: UiState,
        val tag: String,
        val zone: String,
        val night: NightNow,
    ) {
        val appLang: Lang get() = LangRule.app(ui.app, tag, zone)
        val fieldLang: Lang get() = LangRule.field(ui.app, tag, zone)
    }

    companion object {
        private const val NOTICES = "notices.txt"

        /** How long the page with a phone's QR code waits for one with the screen on: 10 min. */
        private const val AWAKE_MS = 10 * 60 * 1_000L

        /** After that, how soon it looks whether one has asked again. */
        private const val WOKEN_MS = 5_000L

        /** The number of the question that [PhoneAsks.allow] opens. */
        private const val LOCATION_REQUEST = 238

        /**
         * The pictures of the process: one for the app's life, so a moving picture goes on where
         * it was when the app opens again, and one loader thread serves every opening.
         */
        // It holds the application's context only, which lives as long as the process.
        @SuppressLint("StaticFieldLeak")
        private var shared: PictureSlots? = null

        /** Where the rider is, for the debug log: `field/3 focus=rMain depth=2`. */
        private fun where(state: ShellState): String {
            val top = state.stack.last()
            val route = top.route as Route
            val parts = listOfNotNull(
                route.screen.id, route.slot?.n, route.special?.n, route.card, route.role,
            )
            return "${parts.joinToString("/")} focus=${top.focus?.id ?: "-"} " +
                "depth=${state.stack.size}"
        }

        private fun pictures(
            app: Context,
            config: ConfigStore,
        ): PictureSlots = shared ?: PictureSlots(app).apply {
            register(PictureIds.WELCOME.value, WelcomeFloat())
            val shown = app.getSharedPreferences(HomeCities.FILE, Context.MODE_PRIVATE)
            val ride = HomeRide(
                cities = HomeCities(PrefsKeyValue(shown)),
                longCities = { config.app.value.longCities },
            )
            register(PictureIds.HOME.value, ride)
            val stills = HomeStills()
            register(PictureIds.HOME.value, stills)
            register(PictureIds.HOME_CARD.value, stills)
            val looks = LookStills()
            register(PictureIds.LOOK_AUTO.value, looks)
            register(PictureIds.LOOK_LIGHT.value, looks)
            register(PictureIds.LOOK_DARK.value, looks)
            register(PictureIds.TRIM_PEAKS.value, TrimChart())
        }.also { shared = it }

        /**
         * The stack Doppio opens with: `welcome` until the introduction is done, then `home`. A
         * rider who is set up gets the pages after the update once, before Home ([UpdatePages],
         * KE-214). One of them, How should Doppio talk? (KE-189), also comes alone, after a change
         * that brought [voices], both voices of the app language. `null`: it has one, so there is
         * nothing to ask.
         */
        internal fun launch(state: AppState, voices: Voices?): ShellState {
            val screen = when {
                !state.introDone -> ScreenId.WELCOME
                state.updateSeen != UpdatePages.VERSION -> UpdatePages.ALL.first()
                voices != null && !state.voiceAsked -> ScreenId.VOICE_NEW
                else -> ScreenId.HOME
            }
            return ShellState(listOf(Entry(Route(screen))))
        }

        /**
         * What a start from the launcher's icon opens over the running [shown]: what [launch]
         * opens, when a card or a ride field's tap opened its stack ([PageLink]), as Home cannot
         * be reached from there (KE-163). So does the list of the specialty fields alone at the
         * bottom: there Clear took the place of a page that a tap opened (KE-206). `null`, so the
         * rider stays where they are, on every other stack: the setup's, or one that began on Home.
         */
        internal fun fromIcon(shown: ShellState, state: AppState, voices: Voices?): ShellState? {
            val bottom = (shown.stack.first().route as Route).screen
            val linked = PageLink.entries.any { it.screen == bottom }
            if (!linked && bottom != ScreenId.SPECIALS) return null
            return launch(state, voices)
        }

        /**
         * Settings › Developer has both parts on: a cold start begins the first run again, once the
         * rider has gone through the pages after an update.
         */
        internal fun firstRunAgain(app: AppSettings, state: AppState): Boolean =
            app.tourEachTime && app.setupEachTime && state.updateSeen == UpdatePages.VERSION

        /**
         * The part of the first run that a cold start opens for a rider who is set up, by the
         * switches of Settings › Developer: the welcome tour or the welcome setup alone. `null`
         * with no switch on, and where [launch] opens the first run whole: while it is not done,
         * and with both on ([firstRunAgain]). The pages after an update go first too (KE-214).
         */
        internal fun part(app: AppSettings, state: AppState): ShellState? = when {
            !state.introDone || state.updateSeen != UpdatePages.VERSION -> null
            firstRunAgain(app, state) -> null
            app.tourEachTime -> ScreenId.WELCOME
            app.setupEachTime -> ScreenId.LANG
            else -> null
        }?.let { ShellState(listOf(Entry(Route(it)))) }

        /**
         * The colour of the app on the page of [screen]: Doppio's own on the introduction until
         * the rider has reached Match your kit or finished the first run, else the stored one.
         */
        internal fun shownColour(screen: ScreenId, ui: UiState): ColourId =
            if (screen in INTRODUCTION && !ui.state.kitSeen && !ui.state.introDone) {
                ColourIds.DOPPIO
            } else {
                ui.style.colour
            }

        /**
         * What the page of [route] wears: the own colour of the field it is about ([ownColour]),
         * else the app's ([shownColour]), and the night as the one rule gives it.
         */
        internal fun look(route: Route, read: Read) = Look(
            read.ui.ownColour(route) ?: shownColour(route.screen, read.ui),
            NightRule.night(read.ui.app, read.night),
        )

        /** The pages before the first choice. */
        private val INTRODUCTION = setOf(
            ScreenId.WELCOME,
            ScreenId.INTRO1,
            ScreenId.INTRO2,
            ScreenId.INTRO3,
            ScreenId.INTRO4,
        )
    }
}

/**
 * The text of an announcement: its template in the app language [t], a value said by its name
 * from [valueNames], a group or another text by its id from [t]. A value the catalogue does not
 * know is said by its id.
 */
internal fun Said.text(t: Strings, valueNames: Strings, catalogue: Catalogue): String {
    val words = args.map<Arg, Any> { arg ->
        when (arg) {
            is Arg.Text -> arg.text
            is Arg.Str -> t[arg.id]
            is Arg.Value -> catalogue.byId(arg.id)?.let { valueNames[it.name] } ?: arg.id.value
            is Arg.Num -> arg.n
        }
    }
    return t.format(id, *words.toTypedArray())
}
