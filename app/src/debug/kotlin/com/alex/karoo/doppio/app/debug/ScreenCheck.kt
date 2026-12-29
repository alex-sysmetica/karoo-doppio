package com.alex.karoo.doppio.app.debug

import android.app.Activity
import android.app.Application
import android.app.Instrumentation
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.PixelCopy
import android.view.WindowManager
import androidx.core.graphics.createBitmap
import com.alex.karoo.doppio.app.DevMark
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.ui.MainActivity
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import timber.log.Timber

/**
 * DEBUG BUILDS ONLY: the runs of [ScreenOpener]'s modes `check` and `walk`, in the app's own
 * process on a thread of their own, as the field lab runs. The opener finishes at once; the run
 * opens each screen as the mode `open` does, in this process, so what the store keeps only in
 * memory (`whatsNewSeen` unset) holds as recorded, and reads `MainActivity` through its public
 * `dump` on the main thread. Each start carries a number of its own ([EXTRA_NONCE]), so only the
 * activity it made is read.
 *
 * Keys go through `Instrumentation.sendKeySync`, injected into the app's own window: the real
 * input path, `KeyMap` included. The key's up is not sent when its down left Doppio. The screen
 * is kept on while a run goes.
 *
 * Output in [DIR] under the app's files: `check-<lang>.jsonl` or `walks-<lang>.jsonl`, each
 * written line by line as the run goes and with its head first once its language is done,
 * `shots/` on request, then `DONE` (a summary) or `FAILED` (why). Both markers are deleted
 * before the run starts, as are the outputs of the mode that runs. An error on one line or walk
 * is a difference of the kind `error` there, and the run goes on; three opens in a row that show
 * no `MainActivity` stop it with `FAILED`. One run at a time.
 */
internal object ScreenCheck {
    /** The folder under the app's `files/`. */
    const val DIR = "lab/screencheck"

    private const val DONE = "DONE"
    private const val FAILED = "FAILED"
    private const val SHOTS = "shots"
    private const val THREAD = "screen-check"

    private val running = AtomicBoolean(false)

    /** Starts in this process: each start's number, its [EXTRA_NONCE], never used twice. */
    private val starts = AtomicLong()

    /** Whether a run is going. */
    val isRunning: Boolean get() = running.get()

    /**
     * Checks every line of `screens-<lang>.jsonl` in [langs], or those of [screen] and [state].
     * [shots]: a PNG of the window per line. Main thread. `false` when a run is going.
     */
    fun check(
        app: Application,
        langs: List<Lang>,
        screen: String?,
        state: String?,
        shots: Boolean,
    ): Boolean = start(app) { dir -> Run(app, dir).check(langs, screen, state, shots) }

    /** Measures every recorded width of [langs] again ([TextFitAudit]). Main thread. */
    fun textfit(app: Application, langs: List<Lang>): Boolean =
        start(app) { dir -> TextFitAudit(app, dir).run(langs) }

    /** Replays the key walks of `walks.jsonl` in [langs], or only [walk]. Main thread. */
    fun walk(app: Application, langs: List<Lang>, walk: String?): Boolean =
        start(app) { dir -> Run(app, dir).walks(langs, walk) }

    /** A request the opener cannot serve: the log line, and `FAILED` so a script stops waiting. */
    fun refuse(app: Application, what: String) {
        ScreenOpener.unknown(what)
        val dir = File(app.filesDir, DIR).apply { mkdirs() }
        File(dir, DONE).delete()
        File(dir, FAILED).writeText("opener.unknown $what\n")
    }

    private fun start(app: Application, run: (File) -> String): Boolean {
        if (!running.compareAndSet(false, true)) return false
        val dir = File(app.filesDir, DIR).apply { mkdirs() }
        // Before the thread, so a script that waits for a marker never reads the last run's.
        listOf(DONE, FAILED).forEach { File(dir, it).delete() }
        Tracker.watch(app)
        Tracker.keepOn(true)
        Crashes.watch(File(dir, FAILED))
        // The recording has the version where Doppio DEV names its build.
        DevMark.shown = false
        thread(name = THREAD) {
            try {
                File(dir, DONE).writeText(run(dir) + "\n")
            } catch (e: Refused) {
                ScreenOpener.unknown(e.what)
                File(dir, FAILED).writeText("opener.unknown ${e.what}\n")
            } catch (e: Throwable) {
                // An Error too (out of memory on a busy emulator): a script waits for FAILED.
                Timber.tag(ScreenOpener.TAG).e(e, "screencheck failed")
                File(dir, FAILED).writeText(e.stackTraceToString())
            } finally {
                Handler(Looper.getMainLooper()).post { Tracker.keepOn(false) }
                DevMark.shown = true
                running.set(false)
            }
        }
        return true
    }

    /** What the run is on: a line or a walk, for a crash's `FAILED`. */
    @Volatile
    private var current: String = ""

    /**
     * A crash of the app while a run goes (a screen that throws as it is built, a key that
     * throws) ends the process and the run with it: `FAILED` says so before the system's own
     * handler, so a script that waits for a marker never waits for ever.
     */
    private object Crashes {
        private val installed = AtomicBoolean(false)

        @Volatile
        private var failed: File? = null

        fun watch(file: File) {
            failed = file
            if (!installed.compareAndSet(false, true)) return
            val system = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { t, e ->
                val file = failed
                if (running.get() && file != null) {
                    val why = "the app crashed on ${t.name} at $current"
                    runCatching { file.writeText("$why\n${e.stackTraceToString()}") }
                }
                system?.uncaughtException(t, e)
            }
        }
    }

    /** A request found unservable once the run has read the assets. */
    private class Refused(val what: String) : Exception(what)

    /** The main thread did not answer in time: a poll that saw nothing. */
    private class MainTimeout : IllegalStateException("the main thread did not answer")

    /** What stops a whole run: the device stopped showing the screens. */
    private class StoppedRun(why: String) : IllegalStateException(why)

    /** One run: its thread only. */
    private class Run(private val app: Application, private val dir: File) {
        private val main = Handler(Looper.getMainLooper())
        private val keys = Instrumentation()
        private val started = SystemClock.elapsedRealtime()

        /** Opens in a row that showed no `MainActivity` of their own. */
        private var missed = 0

        fun check(langs: List<Lang>, screen: String?, state: String?, shots: Boolean): String {
            langs.map(ScreenTargets::linesAsset).firstOrNull { !exists(it) }?.let {
                throw Refused("asset $it")
            }
            dir.listFiles().orEmpty().filter { it.name.startsWith(CHECK) }.forEach { it.delete() }
            val shotDir = if (shots) {
                File(dir, SHOTS).apply {
                    deleteRecursively()
                    mkdirs()
                }
            } else {
                null
            }
            val counts = langs.map { lang -> checkLang(lang, screen, state, shotDir) }
            if (counts.sumOf { it.first } == 0) {
                throw Refused("line: none of screen=${screen ?: "*"} state=${state ?: "*"}")
            }
            return (listOf("check") + counts.map { it.second } + RecordLab.device() + took())
                .joinToString("\n")
        }

        fun walks(langs: List<Lang>, only: String?): String {
            val states = ScreenOpener.readText(app, ScreenTargets.STATES)
                ?: throw Refused("asset ${ScreenTargets.STATES}")
            val all = ScreenOpener.readLines(app, ScreenTargets.WALKS) { lines ->
                lines?.let(ScreenCompare::walks)
            } ?: throw Refused("asset ${ScreenTargets.WALKS}")
            val chosen = all.filter { it.keys && (only == null || it.id == only) }
            if (chosen.isEmpty()) throw Refused("walk ${only ?: "(no key walk)"}")
            dir.listFiles().orEmpty().filter { it.name.startsWith(WALKS) }.forEach { it.delete() }
            val lines = langs.map { lang ->
                walkLang(lang, chosen.filter { it.lang == lang.value }, states)
            }
            return (listOf("walk") + lines + RecordLab.device() + took()).joinToString("\n")
        }

        private fun took(): String = "in ${(SystemClock.elapsedRealtime() - started) / MS_PER_S} s"

        /** Checks the lines of [lang]; the number of lines checked and the summary line. */
        private fun checkLang(
            lang: Lang,
            screen: String?,
            state: String?,
            shots: File?,
        ): Pair<Int, String> {
            val file = File(dir, "$CHECK${lang.value}.jsonl").apply { writeText("") }
            val counts = LinkedHashMap<LineResult, Int>()
            var lines = 0
            var notCompared = 0
            ScreenOpener.readLines(app, ScreenTargets.linesAsset(lang)) { rows ->
                rows.orEmpty().drop(1).filter { it.isNotBlank() }.forEach { row ->
                    val line = Json.parseToJsonElement(row) as? JsonObject ?: return@forEach
                    if (screen != null && line.word("screen") != screen) return@forEach
                    if (state != null && line.word("state") != state) return@forEach
                    lines++
                    val id = line.word("id") ?: "?"
                    current = "$id ${lang.value}"
                    val compared = guarded { checkLine(line, lang, shots) }
                    counts[compared.result] = (counts[compared.result] ?: 0) + 1
                    notCompared += compared.notCompared
                    if (compared.result != LineResult.PASS) {
                        file.appendText("${ScreenCompare.checkLine(id, compared)}\n")
                    }
                    Timber.tag(ScreenOpener.TAG)
                        .d("screencheck %s %s %s", lang.value, id, compared.result.written)
                }
            }
            val head =
                ScreenCompare.checkHead(lang.value, RecordLab.device(), lines, counts, notCompared)
            file.writeText("$head\n${file.readText()}")
            val summary = "screencheck lang=${lang.value} lines=$lines " +
                "pass=${counts[LineResult.PASS] ?: 0} fail=${counts[LineResult.FAIL] ?: 0} " +
                "debugRow=${counts[LineResult.DEBUG_ROW] ?: 0} notCompared=$notCompared"
            Timber.tag(ScreenOpener.TAG).i(summary)
            return lines to summary
        }

        /**
         * Opens [line] and compares what the device shows with it: the first stable dump, then
         * one after each ▼ while an element of the line has not been seen and ▼ still changes
         * the frame.
         */
        private fun checkLine(line: JsonObject, lang: Lang, shots: File?): Compared {
            val id = line.word("id") ?: "?"
            val target = when (val found = ScreenTargets.fromLine(line, lang)) {
                is Found.Unknown -> return failed(
                    Diff(null, DiffKind.OPEN, JsonPrimitive(id), JsonPrimitive(found.what)),
                )
                is Found.Target -> found.target
            }
            val first = open(target, views = true)
            if (!first.stable) return failed(timeout(target.route, first.polled))
            val activity = checkNotNull(first.polled.activity)
            val seen = LinkedHashMap<String, ViewLine>()
            first.polled.dump.views.forEach { seen.putIfAbsent(it.id, it) }
            if (shots != null && !shot(activity, File(shots, "${id}__${lang.value}.png"))) {
                Timber.tag(ScreenOpener.TAG).w("screencheck no shot of %s %s", id, lang.value)
            }
            val found = mutableListOf<Diff>()
            if (ScreenCompare.unseen(line, seen).isNotEmpty()) {
                scroll(line, target, first.polled, seen, found)
            }
            val compared = ScreenCompare.compare(line, seen)
            return compared.copy(diffs = found + compared.diffs)
        }

        /** Presses ▼ until every element of [line] was seen or ▼ changes nothing any more. */
        private fun scroll(
            line: JsonObject,
            target: OpenTarget,
            start: Polled,
            seen: MutableMap<String, ViewLine>,
            found: MutableList<Diff>,
        ) {
            val activity = start.activity ?: return
            var last = start.dump.line
            repeat(MAX_PRESSES) {
                if (!awaitFocus(activity)) {
                    found += Diff(null, DiffKind.TIMEOUT, JsonPrimitive(FOCUS), JsonNull)
                    return
                }
                press(WalkKey.DOWN)?.let { note ->
                    found += Diff(null, DiffKind.KEY, JsonPrimitive(DOWN), JsonPrimitive(note))
                    return
                }
                val next = settle(views = true, KEY_MS) { it.activity === activity }
                if (!next.stable) {
                    found += timeout(target.route, next.polled)
                    return
                }
                next.polled.dump.views.forEach { seen.putIfAbsent(it.id, it) }
                val now = next.polled.dump.line
                if (ScreenCompare.unseen(line, seen).isEmpty() || now == last) return
                last = now
            }
        }

        /** Replays the walks [walks] of [lang]; the summary line. */
        private fun walkLang(lang: Lang, walks: List<Walk>, states: String): String {
            var steps = 0
            var pass = 0
            var fail = 0
            var skipped = 0
            val file = File(dir, "$WALKS${lang.value}.jsonl").apply { writeText("") }
            for (walk in walks) {
                steps += walk.steps.size
                val replayed = try {
                    replay(walk, lang, states)
                } catch (e: StoppedRun) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(ScreenOpener.TAG).w(e, "screenwalk error in %s", walk.id)
                    val note = "error: ${e.javaClass.simpleName}: ${e.message}"
                    val rest = walk.steps.size - 1
                    val first = walk.steps.first().frame
                    val line = ScreenCompare.walkFail(walk, 1, first, JsonNull, rest, note)
                    Replayed(0, 1, rest, line)
                }
                pass += replayed.pass
                fail += replayed.fail
                skipped += replayed.skipped
                replayed.line?.let { file.appendText("$it\n") }
                Timber.tag(ScreenOpener.TAG).d(
                    "screenwalk %s %s %s",
                    lang.value,
                    walk.id,
                    if (replayed.line == null) "pass" else "fail",
                )
            }
            val head = ScreenCompare.walkHead(lang.value, walks.size, steps, pass, fail, skipped)
            file.writeText("$head\n${file.readText()}")
            val summary = "screenwalk lang=${lang.value} walks=${walks.size} steps=$steps " +
                "pass=$pass fail=$fail skipped=$skipped"
            Timber.tag(ScreenOpener.TAG).i(summary)
            return summary
        }

        /**
         * Opens [walk]'s start and sends its keys one by one, each frame compared with the
         * step's once the dump line is stable. The walk stops at its first step that differs:
         * the steps after it depend on it, so they are counted as skipped.
         */
        private fun replay(walk: Walk, lang: Lang, states: String): Replayed {
            val n = walk.steps.size
            if (n == 0) return Replayed(0, 0, 0, null)
            fun failAt(i: Int, device: JsonElement, note: String?): Replayed {
                val skipped = n - i - 1
                val line = ScreenCompare
                    .walkFail(walk, i + 1, walk.steps[i].frame, device, skipped, note)
                return Replayed(i, 1, skipped, line)
            }
            val target = when (val found = ScreenTargets.fromWalk(states, walk, lang)) {
                is Found.Unknown ->
                    return failAt(0, JsonNull, "start: opener.unknown ${found.what}")
                is Found.Target -> found.target
            }
            val start = open(target, views = false)
            if (!start.stable) {
                return failAt(0, start.polled.dump.line ?: JsonNull, "start: $NOT_STABLE")
            }
            var activity = start.polled.activity
            walk.steps.forEachIndexed { i, step ->
                current = "${walk.id} ${lang.value} step ${i + 1}"
                try {
                    val key = step.key ?: return failAt(i, JsonNull, "no key: ${step.event}")
                    val before = activity
                    if (before == null || !awaitFocus(before)) return failAt(i, JsonNull, FOCUS)
                    press(key)?.let { note -> return failAt(i, JsonNull, note) }
                    val now = settle(views = false, KEY_MS) { true }
                    val device = now.polled.dump.line.takeIf { now.polled.activity != null }
                    if (!now.stable) return failAt(i, device ?: JsonNull, NOT_STABLE)
                    if (!ScreenCompare.sameFrame(step.frame, device)) {
                        return failAt(i, device ?: JsonNull, null)
                    }
                    // A step that leaves Doppio: the activity finished, not only paused.
                    val gone = onMain { before.isFinishing || before.isDestroyed }
                    if (step.frame is JsonNull && !gone) {
                        return failAt(i, JsonNull, "paused, not finished")
                    }
                    activity = now.polled.activity
                } catch (e: StoppedRun) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(ScreenOpener.TAG).w(e, "screenwalk error in %s", walk.id)
                    return failAt(i, JsonNull, "error: ${e.javaClass.simpleName}: ${e.message}")
                }
            }
            return Replayed(n, 0, 0, null)
        }

        /**
         * Writes [target]'s records, starts `MainActivity` on it as the mode `open` does, and
         * waits for a new activity that shows its route, stable, with the window focus.
         */
        private fun open(target: OpenTarget, views: Boolean): Settled {
            val nonce = starts.incrementAndGet()
            ScreenOpener.write(app, target.ui)
            ScreenOpener.start(app, target) { it.putExtra(EXTRA_NONCE, nonce) }
            val settled = settle(views, OPEN_MS) {
                it.nonce == nonce && it.focused && ScreenCompare.shows(it.dump.line, target.route)
            }
            missed = if (settled.polled.nonce == nonce) 0 else missed + 1
            if (missed >= MISSED_OPENS) {
                throw StoppedRun("MainActivity did not show for $MISSED_OPENS opens in a row")
            }
            return settled
        }

        /**
         * [block], or an `error` difference for what it threw, so one line does not end the run;
         * a [StoppedRun] does.
         */
        private fun guarded(block: () -> Compared): Compared = try {
            block()
        } catch (e: StoppedRun) {
            throw e
        } catch (e: Exception) {
            Timber.tag(ScreenOpener.TAG).w(e, "screencheck error")
            val why = JsonPrimitive("${e.javaClass.simpleName}: ${e.message}")
            failed(Diff(null, DiffKind.ERROR, JsonNull, why))
        }

        /**
         * Polls the dump until two polls in a row are equal and [ready] holds; not [Settled.stable]
         * when [timeoutMs] passes first.
         */
        private fun settle(views: Boolean, timeoutMs: Long, ready: (Polled) -> Boolean): Settled {
            val end = SystemClock.uptimeMillis() + timeoutMs
            var last = poll(views)
            while (true) {
                Thread.sleep(POLL_MS)
                val now = poll(views)
                if (now.activity === last.activity && now.text == last.text && ready(now)) {
                    return Settled(now, true)
                }
                if (SystemClock.uptimeMillis() > end) return Settled(now, false)
                last = now
            }
        }

        /**
         * The dump of the `MainActivity` on screen; no activity when none shows or it leaves, or
         * while the main thread does not answer, so [settle] waits to its own end.
         */
        private fun poll(views: Boolean): Polled = try {
            dump(views)
        } catch (_: MainTimeout) {
            Polled(null, null, false, NO_NONCE)
        }

        private fun dump(views: Boolean): Polled = onMain {
            val activity = Tracker.shown?.takeUnless { it.isFinishing || it.isDestroyed }
            if (activity == null) {
                Polled(null, null, false, NO_NONCE)
            } else {
                val out = StringWriter()
                PrintWriter(out).use { writer ->
                    val args = if (views) arrayOf(VIEWS) else emptyArray()
                    activity.dump("", null, writer, args)
                }
                val nonce = activity.intent.getLongExtra(EXTRA_NONCE, NO_NONCE)
                Polled(activity, out.toString(), activity.hasWindowFocus(), nonce)
            }
        }

        private fun awaitFocus(activity: Activity): Boolean {
            val end = SystemClock.uptimeMillis() + FOCUS_MS
            while (SystemClock.uptimeMillis() < end) {
                val focused = try {
                    onMain { !activity.isFinishing && activity.hasWindowFocus() }
                } catch (_: MainTimeout) {
                    false
                }
                if (focused) return true
                Thread.sleep(POLL_MS)
            }
            return false
        }

        /**
         * Sends [key] down, then up, to the focused window; `null`, or why it could not. `KeyMap`
         * acts on the down: when that left Doppio (◀ on the first page finishes the activity), the
         * up is not sent, as no window of the app would take it, and the system cancels the key
         * for the window it left.
         */
        private fun press(key: WalkKey): String? {
            val code = code(key)
            val down = SystemClock.uptimeMillis()
            return try {
                keys.sendKeySync(KeyEvent(down, down, KeyEvent.ACTION_DOWN, code, 0))
                val left = onMain { Tracker.shown.let { it == null || it.isFinishing } }
                if (!left) {
                    val up = SystemClock.uptimeMillis()
                    keys.sendKeySync(KeyEvent(down, up, KeyEvent.ACTION_UP, code, 0))
                }
                null
            } catch (e: RuntimeException) {
                "key ${key.written}: ${e.javaClass.simpleName}: ${e.message}"
            }
        }

        /** A PNG of [activity]'s window, as `PixelCopy` reads it, into [file]. */
        private fun shot(activity: Activity, file: File): Boolean {
            val latch = CountDownLatch(1)
            var result = PixelCopy.ERROR_UNKNOWN
            val bitmap = onMain {
                val view = activity.window.decorView
                if (view.width <= 0 || view.height <= 0) return@onMain null
                createBitmap(view.width, view.height).also {
                    val done = PixelCopy.OnPixelCopyFinishedListener { code ->
                        result = code
                        latch.countDown()
                    }
                    PixelCopy.request(activity.window, it, done, main)
                }
            } ?: return false
            val copied = latch.await(SHOT_MS, TimeUnit.MILLISECONDS) && result == PixelCopy.SUCCESS
            if (copied) {
                file.outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
                }
            }
            bitmap.recycle()
            return copied
        }

        private fun <T> onMain(block: () -> T): T {
            val latch = CountDownLatch(1)
            var result: Result<T>? = null
            main.post {
                result = runCatching(block)
                latch.countDown()
            }
            if (!latch.await(MAIN_MS, TimeUnit.MILLISECONDS)) throw MainTimeout()
            return checkNotNull(result).getOrThrow()
        }

        private fun exists(asset: String): Boolean =
            ScreenOpener.readLines(app, asset) { it != null }

        private fun failed(diff: Diff) = Compared(listOf(diff), 0)

        private fun timeout(route: JsonObject, polled: Polled) =
            Diff(null, DiffKind.TIMEOUT, route, polled.dump.line ?: JsonNull)
    }

    /** One poll: the activity on screen, what its dump printed, whether its window has focus. */
    private class Polled(
        val activity: MainActivity?,
        val text: String?,
        val focused: Boolean,
        val nonce: Long,
    ) {
        val dump: Dump by lazy {
            text?.let(ScreenCompare::parseDump) ?: Dump(null, null, emptyList())
        }
    }

    private class Settled(val polled: Polled, val stable: Boolean)

    /** One walk's counts, and its line for the report when a step differed. */
    private class Replayed(val pass: Int, val fail: Int, val skipped: Int, val line: JsonObject?)

    /**
     * The `MainActivity` on screen, from its resume to its pause, and the screen kept on while
     * a run goes. Registered once per process.
     */
    private object Tracker : Application.ActivityLifecycleCallbacks {
        @Volatile
        var shown: MainActivity? = null
            private set

        private var keepOn = false
        private val registered = AtomicBoolean(false)

        fun watch(app: Application) {
            if (registered.compareAndSet(false, true)) app.registerActivityLifecycleCallbacks(this)
        }

        /** Main thread. */
        fun keepOn(on: Boolean) {
            keepOn = on
            val window = shown?.window ?: return
            val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            if (on) window.addFlags(flag) else window.clearFlags(flag)
        }

        override fun onActivityResumed(activity: Activity) {
            if (activity !is MainActivity) return
            shown = activity
            if (keepOn) activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        override fun onActivityPaused(activity: Activity) {
            if (activity === shown) shown = null
        }

        override fun onActivityDestroyed(activity: Activity) {
            if (activity === shown) shown = null
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

        override fun onActivityStarted(activity: Activity) = Unit

        override fun onActivityStopped(activity: Activity) = Unit

        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    }

    private fun code(key: WalkKey): Int = when (key) {
        WalkKey.UP -> KeyEvent.KEYCODE_DPAD_UP
        WalkKey.DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
        WalkKey.SELECT -> KeyEvent.KEYCODE_DPAD_CENTER
        WalkKey.BACK -> KeyEvent.KEYCODE_BACK
    }

    private fun JsonObject.word(key: String): String? =
        (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** The extra that tells one start's activity from another's. */
    const val EXTRA_NONCE = "doppio.debug.start"
    private const val NO_NONCE = -1L
    private const val MISSED_OPENS = 3

    private const val CHECK = "check-"
    private const val WALKS = "walks-"
    private const val VIEWS = "views"
    private const val DOWN = "down"
    private const val FOCUS = "no window focus"
    private const val NOT_STABLE = "no stable frame"

    /** The first frame of a screen may wait for the graph and the fonts of a new process. */
    private const val OPEN_MS = 20_000L
    private const val KEY_MS = 5_000L
    private const val FOCUS_MS = 5_000L
    private const val MAIN_MS = 10_000L
    private const val SHOT_MS = 5_000L
    private const val POLL_MS = 80L
    private const val MS_PER_S = 1000
    private const val PNG_QUALITY = 100

    /** ▼ presses per line at most: the longest page (`blends`) has fewer stops. */
    private const val MAX_PRESSES = 400
}
