package com.alex.karoo.doppio.ui.android.lab

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Key
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.ShellEvent
import com.alex.karoo.doppio.ui.ShellFrame
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.TabMark
import com.alex.karoo.doppio.ui.Tabs
import com.alex.karoo.doppio.ui.android.KeyMap
import com.alex.karoo.doppio.ui.android.ShellHost
import com.alex.karoo.doppio.ui.android.ViewDump
import com.alex.karoo.doppio.ui.android.elements.ElementViewFactory
import com.alex.karoo.doppio.ui.android.elements.UiDeps
import com.alex.karoo.doppio.ui.engine.EngineDims
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.partOf
import java.io.FileDescriptor
import java.io.PrintWriter
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

/**
 * The lab: an activity that shows named, hand-made frames through [ShellHost], with no engine and
 * no store. Abstract and declared in no manifest: an app makes it an activity of its own.
 *
 * Extras of the intent, each on top of what the frame says:
 * - `frame` (string): the frame's name. For one the lab does not know, the dump lists the names
 *   and nothing else.
 * - `focus` (string): the id of the focused stop.
 * - `ring` (boolean): whether the focus shows.
 * - `scroll`, `strip` (int): the page scroll and the strip scroll.
 * - `tabs` (string): two names of [TabMark], `UP,DOWN`, or `none`.
 * - `pill` (string): a name of [PillWord], or `none`. `word` (boolean): it draws its word.
 * - `click` (string): after the frame shows, the accessibility click on the view of this stop, or
 *   of this element: what a screen reader does.
 * - `redress` (boolean): after the frame shows, the host gets new deps.
 *
 * Start it with `--activity-single-top`: a lab that is open then shows the next frame itself. Two
 * frames with one screen id are one screen to the host: it eases from the scroll of the first to
 * that of the second.
 *
 * What moves a page stays alive: ▲ and ▼ scroll it, eased, and a drag scrolls the page or the
 * strip, clamped as an engine does. Every other event is only noted.
 *
 * `dumpsys activity <component>` prints one JSON object per line: the lab (`lab`, `events` since
 * the frame was asked for, `scrolls`: [ms, scroll] at each drawn frame that moved the page), the
 * lines of [ViewDump], and `check`: how many of the frame's elements were `compared`, which are
 * `off` their rect by a px or more, which within 400 px of the screen are `missing`, and which
 * are attached `tooFar` from it. All three lists are empty when the host is right.
 */
abstract class LabScaffold : Activity() {
    /** The frames, by name. */
    abstract fun frames(): Map<String, () -> ShellFrame<*>>

    /** The registry with the kit's views and the app's. */
    abstract fun factory(): ElementViewFactory

    abstract fun deps(): UiDeps

    private lateinit var host: ShellHost
    private val events = mutableListOf<String>()
    private val scrolls = mutableListOf<Pair<Long, Int>>()
    private var since = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val factory = factory()
        factory.register(LabBox::class.java) { context, _ -> LabBoxView(context) }
        host = ShellHost(this, factory, deps(), ::on)
        setContentView(host)
        // The frame has the whole screen, as on the Karoo: no bar of the system is in the way.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, host).hide(WindowInsetsCompat.Type.systemBars())
        host.viewTreeObserver.addOnPreDrawListener {
            if (scrolls.lastOrNull()?.second != host.shownScroll) {
                scrolls += SystemClock.uptimeMillis() - since to host.shownScroll
            }
            true
        }
        open(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        open(intent)
    }

    private fun open(intent: Intent) {
        val make = frames()[intent.getStringExtra("frame")] ?: return
        note()
        host.show(make().asked(intent))
        host.post {
            intent.getStringExtra("click")?.let(::click)
            if (intent.getBooleanExtra("redress", false)) host.frame?.let { host.show(it, deps()) }
        }
    }

    /** What happens from now on belongs to this moment. */
    private fun note() {
        since = SystemClock.uptimeMillis()
        events.clear()
        scrolls.clear()
        scrolls += 0L to host.shownScroll
    }

    private fun <C> ShellFrame<C>.asked(extras: Intent): ShellFrame<C> {
        val pill = when (val name = extras.getStringExtra("pill")) {
            null -> pill
            "none" -> null
            else -> HostFrames.pill(
                PillWord.valueOf(name),
                extras.getBooleanExtra("word", false),
            )
        }
        val tabs = when (val marks = extras.getStringExtra("tabs")) {
            null -> tabs
            "none" -> null
            else -> marks.split(",").map(TabMark::valueOf).let { (up, down) -> Tabs(up, down) }
        }
        val asked = copy(
            focus = extras.getStringExtra("focus")?.let(::StopId) ?: focus,
            ring = extras.getBooleanExtra("ring", ring),
            scroll = extras.getIntExtra("scroll", scroll),
            tabs = tabs,
            pill = pill,
        )
        // Without the extra the chips stay where the frame has them.
        return if (extras.hasExtra("strip")) asked.stripAt(extras.getIntExtra("strip", 0))
        else asked
    }

    /** As a screen does: the chips' rects carry the strip scroll. */
    private fun <C> ShellFrame<C>.stripAt(strip: Int): ShellFrame<C> = copy(
        stripScroll = strip,
        screen = screen.copy(
            elements = screen.elements.map {
                if (it is Chip) it.at(it.rect.copy(x = (it.stripX - strip).toDouble())) else it
            },
        ),
    )

    private fun on(event: ShellEvent) {
        events += event.toString()
        val frame = host.frame ?: return
        when (event) {
            is ShellEvent.PageDrag -> host.show(frame.scrolledTo(frame.scroll - event.dy))
            is ShellEvent.StripDrag -> {
                val end = frame.screen.elements.filterIsInstance<Chip>()
                    .maxOfOrNull { it.stripX + it.rect.w.roundToInt() } ?: 0
                val last = maxOf(0, end - EngineDims.STRIP_RIGHT)
                host.show(frame.stripAt((event.start - event.dx).coerceIn(0, last)))
            }
            ShellEvent.Press(Key.UP) -> step(frame, -EngineDims.STEP_PAGE)
            ShellEvent.Press(Key.DOWN) -> step(frame, EngineDims.STEP_PAGE)
            else -> Unit
        }
    }

    private fun step(frame: ShellFrame<*>, px: Int) =
        host.show(frame.scrolledTo(frame.scroll + px))

    private fun <C> ShellFrame<C>.scrolledTo(scroll: Int): ShellFrame<C> =
        copy(scroll = scroll.coerceIn(0, screen.contentHeight - Dims.SCREEN_H))

    /** ◀ stays the system's here: it closes the lab. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val key = KeyMap.key(event.keyCode, event.scanCode)
        if (key == null || key == Key.BACK) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            note()
            on(ShellEvent.Press(key))
        }
        return true
    }

    private fun click(id: String) {
        val screen = host.frame?.screen ?: return
        val stop = screen.stops.firstOrNull { it.id.id == id }
        val view = host.view(stop?.element ?: ElementId(id))
        val target = if (stop == null) view else view?.partView(screen.partOf(stop.id))
        val done = target?.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null)
        events += "click on $id: $done"
    }

    override fun dump(
        prefix: String,
        fd: FileDescriptor?,
        writer: PrintWriter,
        args: Array<out String>?,
    ) {
        val lab = JSONObject()
            .put("lab", intent.getStringExtra("frame"))
            .put("events", JSONArray(events))
            .put("scrolls", JSONArray(scrolls.map { (ms, px) -> JSONArray(listOf(ms, px)) }))
            .put("inputFocus", currentFocus?.javaClass?.simpleName ?: "none")
            .put("binds", listOf(host.page, host.chrome, host.pills).sumOf { layer ->
                layer.shown.sumOf { it.binds }
            })
        val names = frames().keys
        if (intent.getStringExtra("frame") !in names) {
            // No views and no check: what is on screen is the frame before, which would pass.
            writer.println(lab.put("frames", JSONArray(names)))
            return
        }
        writer.println(lab)
        writer.println(ViewDump.text(host))
        writer.println(JSONObject().put("check", check()))
    }

    /** The views against the frame's own rects, by the dump's numbers. */
    private fun check(): JSONObject {
        val frame = host.frame ?: return JSONObject()
        val lines = ViewDump.lines(host).filter { it.has("id") }.associateBy { it.getString("id") }
        val reach = frame.scroll - REACH..frame.scroll + Dims.SCREEN_H + REACH
        val near = frame.screen.elements.filter {
            it.fixed || (it.rect.y < reach.last && it.rect.y + it.rect.h > reach.first)
        }
        val (there, missing) = near.partition { it.id.id in lines }
        val off = there.filter { e ->
            val (x, y) = e.rect.x.roundToInt() to e.rect.y.roundToInt()
            val w = (e.rect.x + e.rect.w).roundToInt() - x
            val h = (e.rect.y + e.rect.h).roundToInt() - y
            val at = listOf(x, if (e.fixed) y else y - frame.scroll, w, h)
            val line = lines.getValue(e.id.id)
            line.getJSONArray("rect").toString() != JSONArray(listOf(x, y, w, h)).toString() ||
                line.getJSONArray("at").toString() != JSONArray(at).toString()
        }
        return JSONObject()
            .put("elements", frame.screen.elements.size)
            .put("compared", there.size)
            .put("off", JSONArray(off.map { it.id.id }))
            .put("missing", JSONArray(missing.map { it.id.id }))
            .put("tooFar", JSONArray(lines.keys.filter { id -> tooFar(id, frame, near) }))
    }

    /** An attached view whose element is of the page and out of reach. */
    private fun tooFar(id: String, frame: ShellFrame<*>, near: List<Element>): Boolean =
        near.none { it.id.id == id } && frame.screen.elements.any { it.id.id == id }

    private companion object {
        /** How far over and under the screen a view is attached. */
        const val REACH = 400
    }
}
