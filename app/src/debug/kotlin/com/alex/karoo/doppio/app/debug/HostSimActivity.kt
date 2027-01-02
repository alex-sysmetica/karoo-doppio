package com.alex.karoo.doppio.app.debug

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RemoteViews
import androidx.core.os.BundleCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.model.FieldPlace
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.ride.typeIdOf
import io.hammerhead.karooext.KAROO_EXTENSION_INTENT_FILTER
import io.hammerhead.karooext.aidl.IHandler
import io.hammerhead.karooext.aidl.IKarooExtension
import io.hammerhead.karooext.internal.bundleWithSerializable
import io.hammerhead.karooext.models.ViewConfig

/**
 * A stand-in for the Karoo's ride app, on the emulator. It binds the extension service by its
 * action inside this process, starts and stops views through the real AIDL with a local handler,
 * and applies each frame it gets twice: into a box of the view's size, and into one of 0.87 × its
 * height, the short row. It logs the parcel size of each frame (tag `HostSim`).
 *
 * ```
 * APP=com.alex.karoo.doppio.dev
 * adb shell am start -S -n $APP/com.alex.karoo.doppio.app.debug.HostSimActivity --es script ride
 * ```
 *
 * A script names the views and when each starts and stops ([SCRIPTS]); without `script` it is
 * `ride`. The fields come from `SeedReceiver` before the run:
 *
 * | Slot | Main, second | Shows on the demo trace |
 * |---|---|---|
 * | 1 | SPEED, AVERAGE_SPEED | live, a GPS drop (held, stopped), a kept value |
 * | 2 | HEART_RATE, HR_ZONE | a zone second, a strap drop |
 * | 3 | CADENCE | no number for 20 s, then live |
 * | 4 | none | the unset Blend |
 * | 5 | POWER, AVERAGE_POWER | no sensor for 30 s, then live, a stop, a sensor drop |
 * | 6 | DISTANCE_TO_DESTINATION | no route |
 * | 7 | AVERAGE_SPEED_LAST_LAP | before lap 2 |
 * | 8 | WORKOUT_POWER_TARGET | a workout value with no workout |
 * | 9 | SUNSET | no GPS fix |
 * | 10 | ELEVATION_GRADE, VERTICAL_SPEED | a point without the key, then live |
 *
 * `zones` shows two specialty fields (KE-206), place 1 of the kind `heart_rate` and place 2 of
 * `power` with `--es main POWER`: a number that moves through the zones, its average, one over
 * 1000 W, which the averages of 3 and 10 seconds do not reach, and none.
 *
 * `trio` shows specialty field 1, a Trio, in the row of a page with three fields and in that of one
 * with four, and `high` in the first row of a page with two.
 *
 * The run lives in the process, not in the activity: a configuration change (`cmd uimode night`)
 * recreates the activity, which shows the latest frames again and goes on.
 */
class HostSimActivity : Activity() {
    private val full = HashMap<Int, FrameLayout>()
    private val short = HashMap<Int, FrameLayout>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val name = intent.getStringExtra(EXTRA_SCRIPT) ?: DEFAULT_SCRIPT
        val script = SCRIPTS[name] ?: run {
            Log.w(TAG, "no script $name: ${SCRIPTS.keys}")
            finish()
            return
        }
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        val colours = if (night) FieldTokensGen.colors.dark else FieldTokensGen.colors.light
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(colours.pageNoBoundaries))
        }
        script.views.forEach { page.addView(row(it, Color.parseColor(colours.cell))) }
        setContentView(page)
        // The whole 800 px for the cells, as on the ride page.
        WindowCompat.getInsetsController(window, window.decorView)
            .hide(WindowInsetsCompat.Type.statusBars())
        Run.attach(this)
        if (savedInstanceState == null) Run.start(applicationContext, name, script)
    }

    override fun onDestroy() {
        Run.detach(this)
        super.onDestroy()
    }

    /** A half cell: its two boxes side by side. A full-width cell: one above the other. */
    private fun row(view: ViewSpec, cell: Int): ViewGroup {
        val beside = view.w * 2 + GAP <= FRAME_WIDTH
        return LinearLayout(this).apply {
            orientation = if (beside) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setPadding(0, 0, 0, GAP)
            val boxes = listOf(view.h, shortHeight(view.h)).map { h ->
                FrameLayout(this@HostSimActivity).apply {
                    setBackgroundColor(cell)
                    layoutParams = LinearLayout.LayoutParams(view.w, h).apply {
                        if (beside) marginEnd = GAP else bottomMargin = GAP
                    }
                }
            }
            boxes.forEach(::addView)
            full[view.row] = boxes[0]
            short[view.row] = boxes[1]
        }
    }

    /** On the main thread. */
    fun show(row: Int, views: RemoteViews) {
        for (box in listOfNotNull(full[row], short[row])) {
            try {
                box.removeAllViews()
                box.addView(views.apply(this, box))
            } catch (e: RuntimeException) {
                Log.w(TAG, "apply row=$row failed: $e")
            }
        }
    }

    /** One placed view of a script: its row on the screen, its field and its cell. */
    data class ViewSpec(
        val row: Int,
        val place: FieldPlace,
        val w: Int,
        val h: Int,
        val textSizeSp: Int,
        val grid: Pair<Int, Int>,
    ) {
        /** As a ride page with boundaries on, aligned right, not a preview. */
        val config: ViewConfig
            get() = ViewConfig(
                gridSize = grid,
                viewSize = w to h,
                textSize = textSizeSp,
                boundariesEnabled = true,
            )
    }

    /** At [atMs] after the run starts, the view of [row] stops, or starts again with a new id. */
    sealed interface Step {
        val atMs: Long
        val row: Int

        data class Stop(override val atMs: Long, override val row: Int) : Step

        data class Start(override val atMs: Long, override val row: Int) : Step
    }

    /** Every view starts at 0; [steps] follow; at [endMs] every view stops and the run ends. */
    data class Script(val views: List<ViewSpec>, val steps: List<Step>, val endMs: Long)

    /** The one run of the process, bound with the application's context. */
    private object Run {
        private val main = Handler(Looper.getMainLooper())
        private var worker: Handler? = null
        private var activity: HostSimActivity? = null
        private val latest = HashMap<Int, RemoteViews>()

        fun attach(a: HostSimActivity) {
            activity = a
            latest.forEach { (row, views) -> a.show(row, views) }
        }

        fun detach(a: HostSimActivity) {
            if (activity === a) activity = null
        }

        fun start(context: Context, name: String, script: Script) {
            if (worker != null) {
                Log.w(TAG, "a run is going: $name not started")
                return
            }
            val thread = HandlerThread("hostsim").apply { start() }
            val handler = Handler(thread.looper)
            worker = handler
            latest.clear()
            val connection = object : ServiceConnection {
                override fun onServiceConnected(component: ComponentName, binder: IBinder) {
                    val ext = IKarooExtension.Stub.asInterface(binder)
                    Log.i(TAG, "script $name: bound, ${script.views.size} views")
                    handler.post { Session(context, ext, script, handler, this, thread).begin() }
                }

                override fun onServiceDisconnected(component: ComponentName) {
                    Log.w(TAG, "script $name: the service went away")
                }
            }
            val intent = Intent(KAROO_EXTENSION_INTENT_FILTER).setPackage(context.packageName)
            if (!context.bindService(intent, connection, Context.BIND_AUTO_CREATE)) {
                Log.w(TAG, "script $name: no extension service to bind")
                thread.quitSafely()
                worker = null
            }
        }

        /** On the worker thread: the views of one script and their steps. */
        private class Session(
            val context: Context,
            val ext: IKarooExtension,
            val script: Script,
            val handler: Handler,
            val connection: ServiceConnection,
            val thread: HandlerThread,
        ) {
            private val ids = HashMap<Int, String>()
            private var count = 0
            private var frames = 0
            private var largest = 0
            private val startedAt = System.currentTimeMillis()

            fun begin() {
                script.views.forEach(::startView)
                script.steps.forEach { step ->
                    handler.postDelayed({ run(step) }, step.atMs)
                }
                handler.postDelayed(::end, script.endMs)
            }

            private fun run(step: Step) {
                val view = script.views.first { it.row == step.row }
                when (step) {
                    is Step.Stop -> stopView(view.row)
                    is Step.Start -> startView(view)
                }
            }

            private fun startView(view: ViewSpec) {
                val id = "hostsim-${view.row}-${++count}"
                ids[view.row] = id
                val typeId = typeIdOf(view.place)
                Log.i(TAG, "startView $id $typeId ${view.w}x${view.h} at ${elapsed()} ms")
                val config = view.config.bundleWithSerializable(context.packageName)
                ext.startView(id, typeId, config, ViewHandler(view.row, id))
            }

            private fun stopView(row: Int) {
                val id = ids.remove(row) ?: return
                Log.i(TAG, "stopView $id at ${elapsed()} ms")
                ext.stopView(id)
            }

            private fun end() {
                ids.keys.toList().forEach(::stopView)
                Log.i(TAG, "done: $frames frames, the largest parcel $largest bytes")
                context.unbindService(connection)
                thread.quitSafely()
                main.post { worker = null }
            }

            private fun elapsed(): Long = System.currentTimeMillis() - startedAt

            /** One view's handler. In this process the extension calls it on its send lane. */
            private inner class ViewHandler(val row: Int, val id: String) : IHandler.Stub() {
                override fun onNext(bundle: Bundle) {
                    val views =
                        BundleCompat.getParcelable(bundle, VIEW_KEY, RemoteViews::class.java)
                    if (views == null) {
                        Log.i(TAG, "event $id ${bundle.keySet().sorted()}")
                        return
                    }
                    val bytes = parcelSize(bundle)
                    handler.post {
                        frames++
                        largest = maxOf(largest, bytes)
                    }
                    Log.i(TAG, "frame $id row=$row bytes=$bytes at ${elapsed()} ms")
                    main.post {
                        latest[row] = views
                        activity?.show(row, views)
                    }
                }

                override fun onError(msg: String?) {
                    Log.w(TAG, "error $id $msg")
                }

                override fun onComplete() {
                    Log.i(TAG, "complete $id")
                }
            }
        }

        /** In this process nothing is parcelled: the bundle is written to a parcel here. */
        private fun parcelSize(bundle: Bundle): Int {
            val parcel = Parcel.obtain()
            return try {
                parcel.writeBundle(bundle)
                parcel.dataSize()
            } finally {
                parcel.recycle()
            }
        }
    }

    private companion object {
        const val TAG = "HostSim"
        const val EXTRA_SCRIPT = "script"
        const val DEFAULT_SCRIPT = "ride"

        /** The key of the frame in the bundle the view emitter sends. */
        const val VIEW_KEY = "view"

        const val FRAME_WIDTH = 480
        const val GAP = 2

        fun shortHeight(h: Int): Int = (h * 0.87).toInt()

        /** A half cell of a data page, Label Size Small: 238 × 126, text 46 sp. */
        fun half(row: Int, place: FieldPlace) = ViewSpec(row, place, 238, 126, 46, 30 to 15)

        /** As high in full width: 478 × 126, text 55 sp. */
        fun wide(row: Int, place: FieldPlace) = ViewSpec(row, place, 478, 126, 55, 60 to 15)

        /** Specialty field 1 in a row of the page, [h] px high, text [sp]. */
        fun row(row: Int, h: Int, sp: Int) =
            ViewSpec(row, SpecialSlot(1), 478, h, sp, 60 to h * 60 / 642)

        /** The largest cell: 478 × 228, text 96 sp. */
        fun largest(row: Int, place: FieldPlace) = ViewSpec(row, place, 478, 228, 96, 60 to 26)

        /**
         * - `ride`, 190 s, the whole demo trace: slots 1 to 6 in half cells. Slot 3's view stops
         *   at 50 s and a new one starts at 52 s.
         * - `causes`, 160 s: slots 7 to 10 in half cells, until lap 2 at 150 s.
         * - `large`, 40 s: slot 1 in the largest cell, slot 2 in a half cell.
         * - `zones`, 190 s, the whole demo trace: specialty fields 1 and 2, each in a half cell and
         *   in full width.
         * - `trio` and `high`, 190 s: specialty field 1 in rows of 202 and 148 px, and of 237 px.
         */
        val SCRIPTS = mapOf(
            "ride" to Script(
                views = (1..6).map { half(row = it - 1, Slot(it)) },
                steps = listOf(Step.Stop(50_000, row = 2), Step.Start(52_000, row = 2)),
                endMs = 190_000,
            ),
            "causes" to Script(
                views = (7..10).map { half(row = it - 7, Slot(it)) },
                steps = emptyList(),
                endMs = 160_000,
            ),
            "large" to Script(
                views = listOf(largest(row = 0, Slot(1)), half(row = 1, Slot(2))),
                steps = emptyList(),
                endMs = 40_000,
            ),
            "zones" to Script(
                views = listOf(1, 2).map(::SpecialSlot).flatMap { place ->
                    val row = 2 * (place.n - 1)
                    listOf(half(row, place), wide(row + 1, place))
                },
                steps = emptyList(),
                endMs = 190_000,
            ),
            "trio" to Script(
                views = listOf(row(row = 0, h = 202, sp = 90), row(row = 1, h = 148, sp = 68)),
                steps = emptyList(),
                endMs = 190_000,
            ),
            "high" to Script(
                views = listOf(row(row = 0, h = 237, sp = 96)),
                steps = emptyList(),
                endMs = 190_000,
            ),
        )
    }
}
