package com.alex.karoo.doppio.app.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.alex.karoo.doppio.app.BuildConfig
import com.alex.karoo.doppio.app.DoppioApp
import com.alex.karoo.doppio.app.PageLink
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.model.Blends
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.Specials
import com.alex.karoo.doppio.app.ride.RideLog
import com.alex.karoo.doppio.app.shell.Arg
import com.alex.karoo.doppio.app.shell.FieldSizes
import com.alex.karoo.doppio.app.shell.PhoneLinks
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.Said
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.SpecialSizes
import com.alex.karoo.doppio.app.shell.blocks.BASELINE_PAGES
import com.alex.karoo.doppio.app.shell.blocks.asksBaselinePages
import com.alex.karoo.doppio.ui.Entry
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.ShellState
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.android.KeyMap
import com.alex.karoo.doppio.ui.android.ViewDump
import java.io.FileDescriptor
import java.io.PrintWriter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import timber.log.Timber

/**
 * The app's one activity: it shows [ShellController]'s host full screen, without the system's
 * bars, and hands it the four keys.
 *
 * - Keys: [KeyMap] turns a key event into a key; the key-down and the key-up of each of the four
 *   are consumed, and each key-down that is no auto-repeat is one `ShellEvent.Press`. Every other
 *   key goes to the system.
 * - The stack is saved in [onSaveInstanceState] as [SavedStack]'s JSON, each entry with its
 *   `moved` and `dragged`. The manifest's `configChanges` keep the activity through a
 *   configuration change, so that is only the safety net.
 * - `adb shell dumpsys activity <application id>/com.alex.karoo.doppio.app.ui.MainActivity` prints
 *   one JSON line in the form of a walk step ([DumpLine]); with the argument `views` the lines of
 *   [ViewDump] follow.
 * - A [PageLink] action opens its page alone: the stack becomes that one entry, so ◀ closes
 *   Doppio and the rider is back where they were (KE-113). It comes from a Control Center card's
 *   Open, or from a tap on a ride field (KE-38), which carries [PageLink.EXTRA_TAPPED], its number
 *   in [PageLink.EXTRA_SLOT] or [PageLink.EXTRA_SPECIAL] ([PageLink.route] says which page that
 *   opens), and for Open this field the field's size in [PageLink.EXTRA_CELL]. Before the first
 *   run is done a card opens nothing of its own: the app starts, or stays, as from its icon; a
 *   ride field's tap opens its page all the same (KE-119). A card's start asks for the cards again
 *   (`AppGraph.cardsAgain`), as the Karoo removed the one that was tapped; a tap's leaves them as
 *   they are. A later start from the app's icon opens Home over such a page, not the page again
 *   (KE-163).
 * - In a debug build only, the extras [EXTRA_ROUTE] and [EXTRA_VIEW] open a screen directly: the
 *   stack becomes one entry for the route, with that picker view, focus on the frame's start
 *   stop, scroll 0, the ring hidden and `moved` false.
 * - A new activity reads both in [onCreate], unless it is made again from a saved state or
 *   relaunched from Recents (whose intent still holds the first start's). The launch mode is
 *   `singleTask`, so a running activity gets a later start in [onNewIntent]; there the stack on
 *   screen is replaced. A debug form it cannot read is logged, and the app opens, or stays, as
 *   it would without the extras.
 */
class MainActivity : Activity() {
    private var controller: ShellController? = null

    private val log: RideLog get() = (application as DoppioApp).graph.log

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        log.d { "ui.create saved=${savedInstanceState != null}" }
        val graph = (application as DoppioApp).graph
        var start = if (savedInstanceState != null) restored(savedInstanceState) else asked(intent)
        // A debug build, unless its Debug switch says otherwise, begins the first run again at
        // each cold start, at Welcome or at the build's debug start; so do Settings › Developer's
        // two switches together, at Welcome, and one of them opens its part alone. A page opened
        // alone keeps the stored state.
        if (savedInstanceState == null && start == null) {
            val app = graph.config.app.value
            val debug = BuildConfig.DEBUG && !DebugTools(applicationContext).rememberFirstRun
            if (debug || ShellController.firstRunAgain(app, graph.config.state.value)) {
                graph.config.edit { state { it.copy(introDone = false, kitSeen = false) } }
            }
            start = if (debug) {
                val lang = LangRule.app(app, graph.locale.system.value, graph.locale.zone().id)
                debugStart(
                    BuildConfig.DEBUG_START,
                    baseline = asksBaselinePages(graph.config.style.value),
                    voices = graph.voices(lang) != null,
                )
            } else {
                ShellController.part(app, graph.config.state.value)
            }
        }
        if (BuildConfig.DEBUG) homeRideSwitches(intent)
        val controller = ShellController(this, graph, start)
        this.controller = controller
        setContentView(controller.host)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, controller.host).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        controller.send(ShellEvent.Refresh)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val controller = controller ?: return
        (asked(intent) ?: fromIcon(intent, controller))?.let(controller::open)
    }

    /**
     * What a start from the launcher's icon opens over what [controller] shows
     * ([ShellController.fromIcon]); `null` for no such start. One from Recents goes on where the
     * rider was.
     */
    private fun fromIcon(intent: Intent, controller: ShellController): ShellState? {
        val fromRecents = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        if (intent.action != Intent.ACTION_MAIN || fromRecents) return null
        return controller.fromIcon().also { log.d { "ui.icon opens=${it != null}" } }
    }

    override fun onStart() {
        super.onStart()
        // Without animators the pages and the pictures stand still, and nothing else says why.
        log.d { "ui.start animators=${ValueAnimator.areAnimatorsEnabled()}" }
        controller?.watch()
    }

    override fun onStop() {
        log.d { "ui.stop finishing=$isFinishing" }
        controller?.unwatch()
        super.onStop()
    }

    override fun onDestroy() {
        log.d { "ui.destroy" }
        controller?.close()
        controller = null
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        controller?.let { outState.putString(SAVED, SavedStack.encode(it.state).toString()) }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        controller?.answered(requestCode)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val key = KeyMap.key(event.keyCode, event.scanCode)
        // A key that is none of the four too: a new Karoo can send other codes (KE-86).
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            log.d { "ui.key code=${event.keyCode} scan=${event.scanCode} is=${key ?: "none"}" }
        }
        if (key == null) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            controller?.send(ShellEvent.Press(key))
        }
        return true
    }

    override fun dump(
        prefix: String,
        fd: FileDescriptor?,
        writer: PrintWriter,
        args: Array<out String>?,
    ) {
        val controller = controller ?: return writer.println(JsonNull)
        val frame = controller.frame ?: return writer.println(JsonNull)
        writer.println(DumpLine.of(frame, controller.top, controller.said))
        if (args?.contains(VIEWS) == true) writer.println(ViewDump.text(controller.host))
    }

    /** The stack saved before the activity was made again; `null` when it cannot be read. */
    private fun restored(saved: Bundle): ShellState? {
        val text = saved.getString(SAVED) ?: return null
        return readOrNull("saved stack", text) { SavedStack.decode(Json.parseToJsonElement(text)) }
    }

    /**
     * The stack [intent] asks for: a [PageLink]'s page alone, for a card only once the first run
     * is done, or, in a debug build, the debug extras' screen; `null` for none. A start from
     * Recents carries the first start's action and extras again: it opens the launch screen
     * instead.
     */
    private fun asked(intent: Intent?): ShellState? {
        val fromRecents = Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY
        if (intent == null || (intent.flags and fromRecents) != 0) {
            log.d { "ui.link none: ${if (intent == null) "no intent" else "from Recents"}" }
            return null
        }
        PageLink.of(intent.action, packageName)?.let { link ->
            val graph = (application as DoppioApp).graph
            // A tap on a ride field (KE-38) used no card: the cards stay as they are.
            val tapped = intent.getBooleanExtra(PageLink.EXTRA_TAPPED, false)
            // The Karoo removed the card whose Open was tapped: post the cards again.
            if (!tapped) graph.cardsAgain.ask()
            val introDone = graph.config.state.value.introDone
            val slot = intent.getIntExtra(PageLink.EXTRA_SLOT, 0)
            val special = intent.getIntExtra(PageLink.EXTRA_SPECIAL, 0)
            // After a tap the first run still comes at the next start from the launcher.
            val opens = PageLink.opensNow(tapped, introDone)
            log.d {
                "ui.link $link slot=$slot special=$special tapped=$tapped " +
                    "introDone=$introDone opens=$opens"
            }
            if (!opens) return null
            val cell = intent.getStringExtra(PageLink.EXTRA_CELL)
            val config = graph.config
            val route = link.route(slot, config.fields.value, special, config.specials.value)
            return linked(link, route, cell)
        }
        if (BuildConfig.DEBUG) {
            val route = intent.getStringExtra(EXTRA_ROUTE) ?: return null
            val view = intent.getStringExtra(EXTRA_VIEW)
            return readOrNull("debug extras", "$route $view") { SavedStack.opened(route, view) }
        }
        return null
    }

    /**
     * The Home ride's debug switches from the launch extras: `home_seed` (an Int: the world to
     * build, read each time the ride starts at its still), `home_fps` (frames a second, 1 to 60),
     * `home_snap` (pieces on whole pixels), `home_city` (the id of the city it begins with),
     * `home_all` (every district of a city in one passage), `home_at` (how many seconds into its
     * road it begins). For example
     * `am start -n <app>/.ui.MainActivity --ei home_fps 30 --ez home_snap true`.
     */
    private fun homeRideSwitches(intent: Intent) {
        HomeRide.Debug.log = { Timber.i(it) }
        if (intent.hasExtra(HOME_SEED)) HomeRide.Debug.seed = intent.getIntExtra(HOME_SEED, 0)
        if (intent.hasExtra(HOME_FPS)) {
            HomeRide.Debug.fps = intent.getIntExtra(HOME_FPS, 60).coerceIn(1, 60)
        }
        if (intent.hasExtra(HOME_SNAP)) {
            HomeRide.Debug.snap = intent.getBooleanExtra(HOME_SNAP, false)
        }
        if (intent.hasExtra(HOME_CITY)) HomeRide.Debug.first = intent.getStringExtra(HOME_CITY)
        if (intent.hasExtra(HOME_AT)) {
            HomeRide.Debug.at = intent.getIntExtra(HOME_AT, 0).coerceAtLeast(0)
        }
        if (intent.hasExtra(HOME_ALL)) {
            HomeRide.Debug.all = intent.getBooleanExtra(HOME_ALL, false)
        }
    }

    /**
     * The stack a debug build's cold start opens on when it was built with
     * `-Pdoppio.debugStart=<screen id>`, for the setup work: a setup page has the setup's pages
     * before it under it, as a rider who came through them has, Main size and Long names only
     * where the style asks them ([baseline]) and How should Doppio talk? only in a language with
     * both [voices], so ◀ goes back page by page; any other screen stands alone. `null` with no
     * such property, or an id no screen has, which opens Welcome as before.
     */
    private fun debugStart(id: String, baseline: Boolean, voices: Boolean): ShellState? {
        if (id.isEmpty()) return null
        val screen = ScreenId.entries.firstOrNull { it.id == id }
            ?: return null.also { Timber.w("ui.unread debug start: %s", id) }
        val stack = if (screen in SETUP_PAGES) {
            SETUP_PAGES.take(SETUP_PAGES.indexOf(screen) + 1)
                .filter { it == screen || it !in BASELINE_PAGES || baseline }
                .filter { it == screen || it != ScreenId.VOICE || voices }
        } else {
            listOf(screen)
        }
        return ShellState(stack.map { Entry(Route(it)) })
    }

    /**
     * [link]'s page [route] alone: ◀ there closes Doppio. [cell]: the size of the ride field a tap
     * came from, at which the field's own page opens its example (KE-146).
     */
    private fun linked(link: PageLink, route: Route?, cell: String?): ShellState? {
        if (route == null) return null
        // The intent is anyone's: only a size the engine has is taken.
        val example = when (link) {
            PageLink.BLEND -> cell?.let(FieldSizes::known)
            PageLink.SPECIAL -> cell?.let(SpecialSizes::known)
            PageLink.FIELDS, PageLink.STYLE -> null
        }
        return ShellState(listOf(Entry(route, view = ViewState(example = example))))
    }

    private fun <T> readOrNull(what: String, text: String, read: () -> T): T? = try {
        read()
    } catch (e: IllegalArgumentException) {
        Timber.w(e, "ui.unread %s: %s", what, text)
        null
    } catch (e: IllegalStateException) {
        Timber.w(e, "ui.unread %s: %s", what, text)
        null
    }

    companion object {
        /** Debug builds: the route to open, `{screen, slot, role}` as in `states.json`. */
        const val EXTRA_ROUTE = "doppio.debug.route"

        /** Debug builds: the picker view of that entry, `{filter, folded, stripScroll}`. */
        const val EXTRA_VIEW = "doppio.debug.view"

        /** The setup's pages, in order, for the debug start's stack. */
        internal val SETUP_PAGES = listOf(
            ScreenId.LANG,
            ScreenId.TINT,
            ScreenId.NIGHT,
            ScreenId.VOICE,
            ScreenId.SETUP1,
            ScreenId.SETUP_SIZE,
            ScreenId.SETUP_FONT,
            ScreenId.SETUP2,
            ScreenId.SETUP_ZONES,
            ScreenId.DONE,
        )

        /** The key of the saved stack in the activity's saved state. */
        private const val SAVED = "doppio.stack"

        /** The Home ride's debug launch extras ([homeRideSwitches]). */
        private const val HOME_SEED = "home_seed"
        private const val HOME_FPS = "home_fps"
        private const val HOME_CITY = "home_city"
        private const val HOME_AT = "home_at"
        private const val HOME_ALL = "home_all"
        private const val HOME_SNAP = "home_snap"

        /** The dump's argument that adds the views. */
        private const val VIEWS = "views"
    }
}

/**
 * The navigator state as JSON, and back: the form of the saved stack, and of the route and the
 * picker view the debug extras carry.
 *
 * ```
 * {"ring": false, "stack": [{"route": {"screen": "field", "slot": 1, "role": null},
 *   "focus": "rMain", "scroll": 0,
 *   "view": {"filter": null, "folded": [], "stripScroll": 0}, "moved": true,
 *   "dragged": false}]}
 * ```
 *
 * `screen` is a `ScreenId`'s id, `slot` a Blend's number or `null`, `role` `main`, `second` or
 * `null`, `special` a specialty field's number and `card` one of its cards from 0, both only on a
 * page about one (KE-201), `link` what a QR code is for, only on its page (KE-238), `focus` a stop
 * id or `null` (the frame's start stop). The stack's first entry is its bottom. A page an older
 * build saved and this one no longer has ([RETIRED]) is left out of the stack, so the page under it
 * opens. Reading a route or a view, a key that is missing takes its default: `null`, an empty list,
 * 0, `false`. A form it cannot read throws `IllegalArgumentException` or `IllegalStateException`.
 */
object SavedStack {
    fun encode(state: ShellState): JsonObject = buildJsonObject {
        put("ring", state.ring)
        putJsonArray("stack") {
            for (entry in state.stack) {
                add(
                    buildJsonObject {
                        put("route", json(entry.route as Route))
                        put("focus", entry.focus?.id)
                        put("scroll", entry.scroll)
                        put("view", json(entry.view))
                        put("moved", entry.moved)
                        put("dragged", entry.dragged)
                    },
                )
            }
        }
    }

    fun decode(json: JsonElement): ShellState {
        val o = json.jsonObject
        val saved = requireNotNull(o["stack"]) { "No stack: $json" }.jsonArray
        val stack = saved.filterNot { retired(it.jsonObject) }.map { item ->
            val entry = item.jsonObject
            Entry(
                route = routeOf(requireNotNull(entry["route"]) { "An entry needs a route: $item" }),
                focus = entry.text("focus")?.let(::StopId),
                scroll = entry.number("scroll") ?: 0,
                view = entry["view"]?.let(::viewOf) ?: ViewState(),
                moved = entry.flag("moved"),
                dragged = entry.flag("dragged"),
            )
        }
        require(stack.isNotEmpty()) { "The saved stack holds no entry" }
        return ShellState(stack, ring = o.flag("ring"))
    }

    /** Whether the saved [entry] is of a page in [RETIRED]. */
    private fun retired(entry: JsonObject): Boolean =
        (entry["route"] as? JsonObject)?.get("screen")?.let { it as? JsonPrimitive }
            ?.content in RETIRED

    /**
     * The one-entry stack the debug extras ask for: [route] and, when given, [view], both JSON
     * texts. The ring is hidden, the focus on the frame's start stop.
     */
    fun opened(route: String, view: String?): ShellState = ShellState(
        listOf(
            Entry(
                route = routeOf(Json.parseToJsonElement(route)),
                view = view?.let { viewOf(Json.parseToJsonElement(it)) } ?: ViewState(),
            ),
        ),
    )

    fun json(route: Route): JsonObject = buildJsonObject {
        put("screen", route.screen.id)
        put("slot", route.slot?.n)
        put("role", route.role?.name?.lowercase())
        // Only on a page about a specialty field.
        route.special?.let { put("special", it.n) }
        route.card?.let { put("card", it) }
        route.link?.let { put("link", it) }
    }

    fun json(view: ViewState): JsonObject = buildJsonObject {
        put("filter", view.filter)
        putJsonArray("folded") { view.folded.sorted().forEach { add(it) } }
        put("stripScroll", view.stripScroll)
        view.example?.let { put("example", it) }
        view.before?.let { put("before", it) }
        view.picked?.let { ids -> putJsonArray("picked") { ids.sorted().forEach { add(it) } } }
    }

    /**
     * A route. `field` needs the slot of a Blend, `special`, `specialCard`, `specialPlace` and
     * `houseTrios` a specialty field, `blends`, `pickValue`, `onTap` and `trim` one of the two;
     * `specialCard` and `specialPlace` need their card, `pickValue` a role. A route without them
     * could not be built.
     */
    fun routeOf(json: JsonElement): Route {
        val o = json.jsonObject
        val id = requireNotNull(o.text("screen")) { "A route needs a screen: $json" }
        val screen = requireNotNull(ScreenId.entries.firstOrNull { it.id == id }) {
            "No screen $id"
        }
        val slot = o.number("slot")?.let { n ->
            require(n in 1..Blends.COUNT) { "No slot $n" }
            Slot(n)
        }
        val role = o.text("role")?.let { name ->
            val role = PickRole.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
            requireNotNull(role) { "No role $name" }
        }
        val special = o.number("special")?.let { n ->
            require(n in 1..Specials.COUNT) { "No specialty field $n" }
            SpecialSlot(n)
        }
        val card = o.number("card")?.also {
            require(it in 0 until Specials.CARDS) { "No card $it" }
        }
        require(slot != null || screen !in WITH_SLOT || special != null && screen in WITH_EITHER) {
            "The screen $id needs a slot"
        }
        require(special != null || screen !in WITH_SPECIAL) { "The screen $id needs a place" }
        require(card != null || screen !in WITH_CARD) { "The screen $id needs a card" }
        require(role != null || screen != ScreenId.PICK_VALUE) { "The screen $id needs a role" }
        val link = o.text("link")?.also {
            val asks = screen == ScreenId.SHOT_DELETE && PhoneLinks.isSeveral(it)
            require(asks || PhoneLinks.known(it)) { "No link $it" }
        }
        return Route(screen, slot, role, special, card, link)
    }

    fun viewOf(json: JsonElement): ViewState {
        val o = json.jsonObject
        return ViewState(
            filter = o.text("filter"),
            folded = o["folded"]?.takeUnless { it is JsonNull }?.jsonArray
                ?.mapTo(LinkedHashSet()) { it.jsonPrimitive.content }
                .orEmpty(),
            stripScroll = o.number("stripScroll") ?: 0,
            example = o.text("example"),
            before = o.text("before"),
            picked = o["picked"]?.takeUnless { it is JsonNull }?.jsonArray
                ?.mapTo(LinkedHashSet()) { it.jsonPrimitive.content },
        )
    }

    /**
     * The pages a saved stack may still name: `setupIcons`, the first run's Icons page until
     * KE-145. It stood on Zones, or under All set.
     */
    private val RETIRED = setOf("setupIcons")

    /** The screens that read a Blend or, all but its own page, a specialty field. */
    private val WITH_EITHER =
        setOf(ScreenId.BLENDS, ScreenId.PICK_VALUE, ScreenId.ON_TAP, ScreenId.TRIM)
    private val WITH_SLOT = WITH_EITHER + ScreenId.FIELD
    private val WITH_CARD = setOf(ScreenId.SPECIAL_CARD, ScreenId.SPECIAL_PLACE)
    private val WITH_SPECIAL = WITH_CARD + setOf(ScreenId.SPECIAL, ScreenId.HOUSE_TRIOS)

    private fun JsonObject.text(key: String): String? =
        get(key)?.takeUnless { it is JsonNull }?.jsonPrimitive?.also {
            require(it.isString) { "$key is no text: $it" }
        }?.content

    private fun JsonObject.number(key: String): Int? =
        get(key)?.takeUnless { it is JsonNull }?.jsonPrimitive?.let {
            requireNotNull(it.intOrNull) { "$key is no whole number: $it" }
        }

    private fun JsonObject.flag(key: String): Boolean =
        get(key)?.takeUnless { it is JsonNull }?.jsonPrimitive?.boolean ?: false
}

/**
 * The line `MainActivity.dump` prints: one step of a walk of `walks.jsonl.gz`, its keys in this
 * order and nothing more.
 *
 * ```
 * {"screen": "intro1", "slot": null, "role": null, "focus": "next", "ring": true, "scroll": 0,
 *  "stripScroll": 0, "pill": null, "tabs": null, "said": null}
 * ```
 *
 * `screen` is the frame's screen id; `slot` and `role` those of the top entry's route, with
 * `special` and `card` after them on a page about a specialty field (KE-201); `pill` the
 * shown pill's word and `tabs` the two marks, lower-case; `said` `{id, args}`, each argument
 * `{type: "Value", id}`, `{type: "Str", id}`, `{type: "Num", n}` or `{type: "Text", text}`.
 */
object DumpLine {
    fun of(frame: ShellFrame<*>, route: Route, said: Said?): JsonObject = buildJsonObject {
        put("screen", frame.screen.id)
        put("slot", route.slot?.n)
        put("role", route.role?.name?.lowercase())
        route.special?.let { put("special", it.n) }
        route.card?.let { put("card", it) }
        put("focus", frame.focus?.id)
        put("ring", frame.ring)
        put("scroll", frame.scroll)
        put("stripScroll", frame.stripScroll)
        put("pill", frame.pill?.word?.name?.lowercase())
        put(
            "tabs",
            frame.tabs?.let { tabs ->
                buildJsonObject {
                    put("up", tabs.up.name.lowercase())
                    put("down", tabs.down.name.lowercase())
                }
            } ?: JsonNull,
        )
        put("said", said?.let(::json) ?: JsonNull)
    }

    private fun json(said: Said): JsonObject = buildJsonObject {
        put("id", said.id.value)
        put("args", JsonArray(said.args.map(::json)))
    }

    private fun json(arg: Arg): JsonObject = buildJsonObject {
        when (arg) {
            is Arg.Value -> {
                put("type", "Value")
                put("id", arg.id.value)
            }
            is Arg.Str -> {
                put("type", "Str")
                put("id", arg.id.value)
            }
            is Arg.Num -> {
                put("type", "Num")
                put("n", JsonPrimitive(arg.n))
            }
            is Arg.Text -> {
                put("type", "Text")
                put("text", arg.text)
            }
        }
    }
}
