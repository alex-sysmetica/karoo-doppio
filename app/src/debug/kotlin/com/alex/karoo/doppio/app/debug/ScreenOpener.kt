package com.alex.karoo.doppio.app.debug

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.alex.karoo.doppio.app.DoppioApp
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.UiState
import com.alex.karoo.doppio.app.ui.DebugTools
import com.alex.karoo.doppio.app.ui.MainActivity
import java.io.IOException
import java.io.InputStream
import kotlin.concurrent.thread
import timber.log.Timber

/**
 * DEBUG BUILDS ONLY: opens one screen of the screen fixtures with the records its fixture state
 * holds, and runs the per-screen check and the key walks against the fixtures on the
 * emulator (KE-37). The extra `mode` picks what it does: `open` (the default), `check`, `walk`,
 * `textfit` ([TextFitAudit]).
 *
 * Every mode but `textfit` replaces every stored record (the Blends, style, app settings,
 * state) without asking, and turns the Debug page's switch to remember the first run: those are
 * tools for the emulator, never for a rider's Karoo.
 *
 * It reads the debug assets of the screen fixtures, git-ignored and absent from a clone without
 * them: `states.json` at the root of the assets, `fixtures/screens/screens-<lang>.jsonl` and
 * `fixtures/screens/walks.jsonl`. The build unpacks the `.gz` files and drops their ending, so
 * they are read as plain text; the first line of a `.jsonl` is its head and is skipped.
 *
 * A request it cannot serve is one log line `opener.unknown <what>` (tag `ScreenOpener`): an
 * unknown mode, screen, state, language, line or walk, a screen its state does not record
 * (`pair`), a missing asset, records the store's strict decoder refuses, a route `MainActivity`
 * would refuse. `open` then writes nothing. `check` and `walk` check the mode, the languages,
 * the screen, the state, the walk and the assets before they start, and write only `FAILED`
 * (the same words) for one they cannot serve; a line or a walk start whose records or route are
 * refused once running is a difference in the output (`open`, or the walk's note), and the run
 * goes on. A start while a check or a walk runs logs `opener.busy` and does nothing.
 *
 * ## `open`
 *
 * ```
 * APP=com.alex.karoo.doppio.dev
 * adb shell am start --activity-clear-task -n $APP/com.alex.karoo.doppio.app.debug.ScreenOpener \
 *   --es screen settings --es lang uk --es state fresh
 * adb shell am start --activity-clear-task -n $APP/com.alex.karoo.doppio.app.debug.ScreenOpener \
 *   --es line pickValue-1-second__filled --es lang de
 * ```
 *
 * `--activity-clear-task`: while Doppio's task is in front, a plain start may only bring that
 * task forward and never create the opener (seen on the Karoo emulator, API 32).
 *
 * - `screen` and `state`: the route and the picker view of that screen in that state of
 *   `states.json`, and the state's records. `states.json` keeps one route per screen and state
 *   (Blend 1, the main value).
 * - `line`: a line of `screens-<lang>.jsonl` by its id, `<screen>[-<slot>[-<role>]]__<state>`:
 *   its route, view and records. It reaches the lines `states.json` cannot: Blends 2 to 4 and the
 *   second value in `filled`, the second value in `fields_en`.
 * - `lang`: `en`, `de`, `pl`, `uk` or `ja`.
 * - The records are read through the store's own strict decoder (`StateJson.read`) and the
 *   language is pinned ([ScreenTargets.pin]); every record is written through
 *   `ConfigStore.edit`; `MainActivity` starts in a new task (`NEW_TASK | CLEAR_TASK`) with the
 *   extras `doppio.debug.route` and `doppio.debug.view`; the opener finishes.
 * - The language pin: the recording passes the run language as the Karoo's own and stores no
 *   language, while the emulator's own language is not the run's. So the opener stores both the
 *   language in effect and Field names in English, as the app's `keepLanguage` does:
 *   `language = stored ?: lang`, `fieldNamesEnglish = stored ?: (lang == en)`. The screens then
 *   read the recording's languages whatever the emulator's language and time zone.
 * - The Debug page's switch is set to remember the first run (through `DebugTools`): a cold start
 *   then keeps the opened records, and `debug__fresh` shows the recording's stand-in.
 * - The pages go with the emulator's night mode unless the state sets its own pick, here and in
 *   the shots of `check`, as the demo ride is active there (`DemoFeed`): `adb shell cmd uimode
 *   night no` for a state by day.
 *
 * ## `check`
 *
 * ```
 * APP=com.alex.karoo.doppio.dev
 * adb shell run-as $APP rm -f files/lab/screencheck/DONE \
 *   files/lab/screencheck/FAILED
 * adb shell am start -S -W -n $APP/com.alex.karoo.doppio.app.debug.ScreenOpener --es mode check \
 *   [--es lang ja[,uk]] [--es screen settings] [--es state fresh] [--ez shots true]
 * adb shell run-as $APP test -f files/lab/screencheck/DONE
 * adb exec-out run-as $APP cat files/lab/screencheck/check-ja.jsonl
 * ```
 *
 * The per-screen check, in this process on a thread of its own ([ScreenCheck]). For each
 * line of `screens-<lang>.jsonl` (all five languages without `lang`; `screen` and `state` filter
 * the lines) it opens the line as `open` does, waits for a stable dump of `MainActivity` that
 * shows the line's route, and compares its `ViewDump` with the line ([ScreenCompare]):
 *
 * - Elements by id. The expected rect is the fixture's on whole px as `ShellHost` places a view,
 *   `[round(x), round(y), round(x+w)-round(x), round(y+h)-round(y)]`, rounded half up; compared
 *   at 0 px. The words are compared for every kind `ViewDump` writes words of (texts, rows,
 *   options, cards, pills, callouts…), in `ViewDump`'s order; not for the app's own elements,
 *   pictures and chips, which it writes none of.
 * - `ViewDump` lists the views within 400 px of the screen only: while an element has not been
 *   seen, ▼ is pressed (`KEYCODE_DPAD_DOWN`, injected into the app's window) and the views
 *   dumped again, until all were seen or ▼ changes nothing. A segmented option (`segopt`) has no
 *   view of its own: not compared, and counted.
 * - The debug build's Developer page has the row `rDebug` after its last, `sSetup`, which the
 *   recording lacks. Where it stands at `sSetup`'s bottom, it is a difference of the kind
 *   `debugRow`: neither pass nor fail.
 * - `shots`: after the first dump, a PNG of the window (`PixelCopy`, the window's size, 480 ×
 *   800 on the Karoo emulator) in `files/lab/screencheck/shots/<line id>__<lang>.png`. Moving
 *   pictures make shots differ between runs unless the animator scale is 0, and the check itself
 *   runs at scale 1.
 *
 * Output in `files/lab/screencheck/`: `check-<lang>.jsonl`, whose head is
 * `{lang, device, lines, pass, fail, debugRow, notCompared}` (`notCompared` counts elements),
 * then one line per fixture line that is no plain pass:
 * `{line, result: fail|debugRow, diffs: [{id, kind, fixture, device}]}`, `kind` one of `rect`,
 * `text`, `missing`, `extra`, `timeout`, `open`, `key`, `error`, `debugRow` (`id` `null` for
 * the whole line). One log line per language, `screencheck lang=en lines=198 pass=… fail=…
 * debugRow=… notCompared=…`, then `DONE` (the summary) or `FAILED` (why). The emulator needs
 * its clock at 24 h (`settings put system time_12_24 24`) and the animator scale at 1, as the
 * recording pins.
 *
 * ## `walk`
 *
 * ```
 * APP=com.alex.karoo.doppio.dev
 * adb shell am start -S -W -n $APP/com.alex.karoo.doppio.app.debug.ScreenOpener --es mode walk \
 *   [--es lang en] [--es walk tabs]
 * adb exec-out run-as $APP cat files/lab/screencheck/walks-en.jsonl
 * ```
 *
 * Replays the key walks of `walks.jsonl` (`keys` true, 15 per language) in this process: each
 * opens its start (the records of its state, its route) as `open` does, then sends its keys
 * one by one (▲ `KEYCODE_DPAD_UP`, ▼ `KEYCODE_DPAD_DOWN`, ● `KEYCODE_DPAD_CENTER`, ◀
 * `KEYCODE_BACK`, as `KeyMap` maps them), and compares the dump line, once stable, with the
 * step's frame as JSON. A step that leaves Doppio has no frame: it passes when no
 * `MainActivity` shows any more. A walk stops at its first step that differs; the steps after
 * it are counted as skipped.
 *
 * Output: `walks-<lang>.jsonl`, whose head is `{lang, walks, steps, pass, fail, skipped}`, then
 * one line per failing step: `{walk, step (from 1), event, fixture, device, skipped, note?}`.
 * One log line per language, `screenwalk lang=en walks=15 steps=… pass=… fail=… skipped=…`,
 * then `DONE` or `FAILED`.
 *
 * `check` and `walk` delete `DONE`, `FAILED` and their own earlier output first, `shots/` only
 * when they take shots. `am start -S` gives them a fresh process, and stops a run that is going
 * (then no `DONE` comes).
 */
class ScreenOpener : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Made again from a saved state: the request was served the first time.
        if (savedInstanceState != null) return finish()
        val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_OPEN
        if (ScreenCheck.isRunning) {
            Timber.tag(TAG).w("opener.busy %s", mode)
            return finish()
        }
        when (mode) {
            MODE_OPEN -> return open()
            MODE_CHECK -> check()
            MODE_WALK -> walk()
            MODE_TEXTFIT -> textfit()
            else -> ScreenCheck.refuse(application, "mode $mode")
        }
        finish()
    }

    /** Finds the screen off the main thread, writes its records, starts it, then finishes. */
    private fun open() {
        val lang = intent.getStringExtra(EXTRA_LANG)
        val line = intent.getStringExtra(EXTRA_LINE)
        val screen = intent.getStringExtra(EXTRA_SCREEN)
        val state = intent.getStringExtra(EXTRA_STATE)
        val app = application
        thread(name = THREAD) {
            val found = try {
                find(app, lang, line, screen, state).also {
                    if (it is Found.Target) write(app, it.target.ui)
                }
            } catch (e: RuntimeException) {
                Timber.tag(TAG).e(e, "opener.failed")
                null
            }
            runOnUiThread {
                when (found) {
                    is Found.Target -> start(app, found.target)
                    is Found.Unknown -> unknown(found.what)
                    null -> Unit
                }
                finish()
            }
        }
    }

    private fun check() {
        val langs = ScreenTargets.langs(intent.getStringExtra(EXTRA_LANG))
            ?: return ScreenCheck.refuse(application, "lang ${intent.getStringExtra(EXTRA_LANG)}")
        val screen = intent.getStringExtra(EXTRA_SCREEN)
        if (screen != null && ScreenId.entries.none { it.id == screen }) {
            return ScreenCheck.refuse(application, "screen $screen")
        }
        val state = intent.getStringExtra(EXTRA_STATE)
        if (state != null && !knownState(state)) {
            return ScreenCheck.refuse(application, "state $state")
        }
        if (screen != null && state != null && !knownPair(screen, state)) {
            return ScreenCheck.refuse(application, "pair $screen in state $state")
        }
        val shots = intent.getBooleanExtra(EXTRA_SHOTS, false)
        ScreenCheck.check(application, langs, screen, state, shots)
    }

    /** [TextFitAudit]: it writes no record, so it may run on a rider's Karoo. */
    private fun textfit() {
        val langs = ScreenTargets.langs(intent.getStringExtra(EXTRA_LANG))
            ?: return ScreenCheck.refuse(application, "lang ${intent.getStringExtra(EXTRA_LANG)}")
        ScreenCheck.textfit(application, langs)
    }

    /** Whether [state] of `states.json` records [screen]; `false` too without the asset. */
    private fun knownPair(screen: String, state: String): Boolean =
        readText(this, ScreenTargets.STATES)?.let { ScreenTargets.screensOf(it, state) }
            ?.contains(screen) ?: false

    /** Whether `states.json` names [state]; `false` too without the asset. */
    private fun knownState(state: String): Boolean =
        readText(this, ScreenTargets.STATES)?.let { ScreenTargets.stateIds(it) }?.contains(state)
            ?: false

    private fun walk() {
        val langs = ScreenTargets.langs(intent.getStringExtra(EXTRA_LANG))
            ?: return ScreenCheck.refuse(application, "lang ${intent.getStringExtra(EXTRA_LANG)}")
        ScreenCheck.walk(application, langs, intent.getStringExtra(EXTRA_WALK))
    }

    internal companion object {
        /** The log tag of the opener and its runs. */
        const val TAG = "ScreenOpener"

        const val EXTRA_MODE = "mode"
        const val EXTRA_SCREEN = "screen"
        const val EXTRA_STATE = "state"
        const val EXTRA_LANG = "lang"
        const val EXTRA_LINE = "line"
        const val EXTRA_SHOTS = "shots"
        const val EXTRA_WALK = "walk"
        const val MODE_OPEN = "open"
        const val MODE_CHECK = "check"
        const val MODE_WALK = "walk"
        const val MODE_TEXTFIT = "textfit"
        private const val THREAD = "screen-opener"

        /** The screen a request names: by `line`, else by `screen` and `state`, in `lang`. */
        fun find(
            context: Context,
            lang: String?,
            line: String?,
            screen: String?,
            state: String?,
        ): Found {
            val l = ScreenTargets.lang(lang) ?: return Found.Unknown("lang ${lang ?: "(none)"}")
            if (line != null) {
                return readLines(context, ScreenTargets.linesAsset(l)) {
                    ScreenTargets.fromLines(it, line, l)
                }
            }
            if (screen == null || state == null) {
                return Found.Unknown("request: give screen and state, or line")
            }
            val states = readText(context, ScreenTargets.STATES)
            return ScreenTargets.fromStates(states, screen, state, l)
        }

        /**
         * Writes [ui] over every stored record through `ConfigStore.edit`, and the Debug page's
         * switch to remember the first run.
         */
        fun write(context: Context, ui: UiState) {
            DebugTools(context).setRememberFirstRun(true)
            (context.applicationContext as DoppioApp).graph.config.edit {
                ScreenTargets.write(this, ui)
            }
        }

        /**
         * Starts `MainActivity` in a new task on [target]'s route and picker view; [more] adds
         * extras of the caller's.
         */
        fun start(context: Context, target: OpenTarget, more: (Intent) -> Unit = {}) {
            val intent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(MainActivity.EXTRA_ROUTE, target.route.toString())
            target.view?.let { intent.putExtra(MainActivity.EXTRA_VIEW, it.toString()) }
            more(intent)
            context.startActivity(intent)
        }

        /** The one log line of a request that cannot be served. */
        fun unknown(what: String) {
            Timber.tag(TAG).w("opener.unknown %s", what)
        }

        /** The text of the asset [name]; `null` when the build holds none. */
        fun readText(context: Context, name: String): String? =
            asset(context, name)?.bufferedReader()?.use { it.readText() }

        /** [read] over the text lines of the asset [name]; `null` lines when there is none. */
        fun <T> readLines(context: Context, name: String, read: (Sequence<String>?) -> T): T {
            val stream = asset(context, name) ?: return read(null)
            return stream.bufferedReader().useLines(read)
        }

        private fun asset(context: Context, name: String): InputStream? = try {
            context.assets.open(name)
        } catch (e: IOException) {
            null
        }
    }
}
