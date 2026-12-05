package com.alex.karoo.doppio.app.debug.fieldapp

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import com.alex.karoo.doppio.app.core.field.PlanJson
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.field.view.FieldView
import com.alex.karoo.doppio.app.field.view.PreviewFrame
import com.alex.karoo.doppio.kit.GalleryHarness
import com.alex.karoo.doppio.kit.GalleryShot
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * The field app: fields picked from every value, seen as the code draws them, with the settings
 * panel and the states control. Every plan runs on the app's own lane; the bitmaps are made on
 * the main thread, through `FieldView`, at 1:1 Karoo pixels, and shown at the zoom without
 * filtering.
 *
 * Extras: `--es page fields|sizes|save` opens a page; `--ez save true` saves once the page is
 * drawn.
 */
class FieldApp(
    private val activity: Activity,
    private val scope: CoroutineScope,
    extras: Bundle?,
    fresh: Boolean,
) {
    private val fonts = FontBook(activity)
    private val lane = Dispatchers.Default.limitedParallelism(1)
    private val planner = FieldPlanner(fonts, FieldAppContext(Locale.getDefault().toLanguageTag()))
    private val codec = StateCodec(activity)
    private val fieldView = FieldView(activity, fonts, IconPathsGen)
    private val picker = PickerPanel(activity, planner.context, ::onPicked, ::closePicker)

    private var state = codec.load()
    private var job: Job? = null
    private var generation = 0
    private var saveWhenDrawn = false

    private val tabs = LinearLayout(activity)
    private val status = text("", SMALL)
    private val pageHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private val panelHost = FrameLayout(activity)
    private val panel = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(PAD, PAD, PAD, PAD)
    }
    private val panelScroll = ScrollView(activity).apply { addView(panel) }

    init {
        extras?.getString(EXTRA_PAGE)?.let { name ->
            Page.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?.let { state = state.copy(page = it) }
        }
        saveWhenDrawn = fresh && extras?.getBoolean(EXTRA_SAVE, false) == true
        screen()
        refresh()
    }

    fun close() {
        job?.cancel()
    }

    // The screen.

    private fun screen() {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            addView(tabs)
            addView(status)
            val vertical = ScrollView(activity).apply {
                addView(HorizontalScrollView(activity).apply { addView(pageHost) })
            }
            addView(vertical, LinearLayout.LayoutParams(MATCH, 0, 1f))
        }
        panelHost.setBackgroundColor(PANEL_GROUND)
        panelHost.addView(panelScroll)
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.WHITE)
            addView(content, LinearLayout.LayoutParams(0, MATCH, 1f))
            addView(panelHost, LinearLayout.LayoutParams(PANEL_W, MATCH))
        }
        activity.setContentView(root)
        hideBars(root)
    }

    @Suppress("DEPRECATION")
    private fun hideBars(root: View) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            root.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }
    }

    private fun tabsRow() {
        tabs.removeAllViews()
        Page.entries.forEach { page ->
            val label = page.name.lowercase().replaceFirstChar { it.uppercaseChar() }
            val shown = if (page == state.page) "[$label]" else label
            tabs.addView(button(shown) { change(state.copy(page = page)) })
        }
    }

    /** A new state: kept, the panel and the page drawn again. */
    private fun change(next: FieldAppState) {
        state = next
        refresh()
    }

    private fun refresh() {
        codec.save(state)
        tabsRow()
        panel()
        val now = state
        val gen = ++generation
        status.text = "Planning…"
        job?.cancel()
        job = scope.launch {
            val shots = try {
                withContext(lane) { planner.page(now) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "field app: planning failed")
                status.text = "Planning failed: $e"
                return@launch
            }
            if (gen != generation) return@launch
            show(now, shots)
            status.text = statusLine(now)
            if (saveWhenDrawn) {
                saveWhenDrawn = false
                save(now)
            }
        }
    }

    private fun statusLine(s: FieldAppState): String =
        "Cell ${s.boardCell} · ${s.style.layout} · ${s.view.theme} · zoom ${s.view.zoom}× · " +
            if (s.view.boundaries) "cards on a grey stand-in ground" else "no cards"

    // The pages.

    private fun show(s: FieldAppState, shots: PageShots) {
        pageHost.removeAllViews()
        when (s.page) {
            Page.FIELDS -> fieldsPage(s, shots)
            Page.SIZES -> sizesPage(s, shots)
            Page.SAVE -> savePage(s)
        }
    }

    private fun fieldsPage(s: FieldAppState, shots: PageShots) {
        pageHost.addView(text("Fields: the board (tap a field to focus it)", LARGE))
        val actions = row(
            button("+") {
                if (s.slots.size < FieldAppState.MAX_SLOTS) {
                    change(s.copy(slots = s.slots + FieldAppState.FIRST_SLOT, focus = s.slots.size))
                }
            },
            button("−") {
                if (s.slots.size > 1) {
                    val slots = s.slots.filterIndexed { i, _ -> i != s.focus }
                    change(s.copy(slots = slots, focus = (s.focus - 1).coerceAtLeast(0)))
                }
            },
            button("Pick main") { openPicker(PickerPanel.Tab.MAIN) },
            button("Pick second") { openPicker(PickerPanel.Tab.SECOND) },
            button("House blends") { openPicker(PickerPanel.Tab.BLENDS) },
            button("Reset") { change(Panel.reset(s)) },
        )
        pageHost.addView(actions)
        val board = shots.board.mapIndexed { i, shot ->
            tile(s, shot, i == s.focus) { change(s.copy(focus = i)) }
        }
        pageHost.addView(flow(board))

        pageHost.addView(text("One value, every state", LARGE))
        val values = planner.context.catalogue.values.map { it.id }
        val value = s.fill ?: s.focused.main
        val at = values.indexOf(value).coerceAtLeast(0)
        pageHost.addView(
            row(
                button("Prev") {
                    change(s.copy(fill = values[Math.floorMod(at - 1, values.size)]))
                },
                button("Next") { change(s.copy(fill = values[(at + 1) % values.size])) },
                button("Focused main") { change(s.copy(fill = null)) },
            ),
        )
        pageHost.addView(text(shots.fillCaption, SMALL))
        pageHost.addView(flow(shots.fill.map { tile(s, it, false, null) }))
    }

    private fun sizesPage(s: FieldAppState, shots: PageShots) {
        pageHost.addView(text("Sizes: the focused field at every cell", LARGE))
        val (full, half) = shots.sizes.partition { it.plan.w > HALF_LIMIT }
        pageHost.addView(row(*full.map { tile(s, it, false, null) }.toTypedArray()))
        pageHost.addView(row(*half.map { tile(s, it, false, null) }.toTypedArray()))
        pageHost.addView(text("Map pages, 480 × 800", LARGE))
        pageHost.addView(
            row(
                *shots.maps.map { map ->
                    column(text(map.name, SMALL), image(page(s, map), s.view.zoom)).apply {
                        setPadding(0, 0, PAD, 0)
                    }
                }.toTypedArray(),
            ),
        )
    }

    private fun savePage(s: FieldAppState) {
        pageHost.addView(text("Save", LARGE))
        pageHost.addView(
            text(
                "Writes files/fieldapp/<stamp>/: each board field plain on its theme's cell " +
                    "colour, light and dark, as the gallery names cells, and the four map pages " +
                    "at 480 × 800 in the theme shown.",
                SMALL,
            ),
        )
        pageHost.addView(button("Save now") { save(s) })
    }

    // Bitmaps: the ground, then the field through FieldView, at 1:1.

    private fun ground(s: FieldAppState): Int {
        if (s.view.boundaries) return STAND_IN_GROUND
        val all = FieldTokensGen.colors
        val colours = if (s.view.theme == Theme.DARK) all.dark else all.light
        return Color.parseColor(colours.pageNoBoundaries)
    }

    private fun cell(s: FieldAppState, shot: Shot): Bitmap {
        val w = shot.plan.w
        val h = shot.plan.h
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(ground(s))
        draw(canvas, s, shot)
        return bitmap
    }

    private fun draw(canvas: Canvas, s: FieldAppState, shot: Shot) {
        val look = if (s.view.boundaries) CardLook.CARD else CardLook.BARE
        fieldView.show(PreviewFrame(shot.plan, shot.palette), look, 1f)
        fieldView.measure(
            View.MeasureSpec.makeMeasureSpec(shot.plan.w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(shot.plan.h, View.MeasureSpec.EXACTLY),
        )
        fieldView.layout(0, 0, shot.plan.w, shot.plan.h)
        fieldView.draw(canvas)
    }

    private fun page(s: FieldAppState, map: MapShot): Bitmap {
        val bitmap =
            Bitmap.createBitmap(PageTable.PAGE_W, PageTable.PAGE_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(ground(s))
        map.cells.forEach { (at, shot) ->
            canvas.drawBitmap(cell(s, shot), at.x.toFloat(), at.y.toFloat(), null)
        }
        return bitmap
    }

    // Save.

    private fun save(s: FieldAppState) {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
        val dir = File(activity.filesDir, "$SAVE_DIR/$stamp")
        status.text = "Saving…"
        scope.launch {
            try {
                val maps = withContext(lane) { planner.page(s.copy(page = Page.SIZES)).maps }
                val pages = maps.map { it.name to page(s, it) }
                val board = s.slots.indices.map { "blend${it + 1}-${s.boardCell}" }
                withContext(lane) {
                    val light = planner.board(s.copy(view = s.view.copy(theme = Theme.LIGHT)))
                    val dark = planner.board(s.copy(view = s.view.copy(theme = Theme.DARK)))
                    GalleryHarness.run(activity, dir, board) { case, night ->
                        val shot = (if (night) dark else light)[board.indexOf(case)]
                        val plain = planner.plain(shot.plan, shot.palette)
                        GalleryShot(plain, PlanJson.encode(shot.plan))
                    }
                    val theme = s.view.theme.name.lowercase()
                    pages.forEach { (name, bitmap) ->
                        FileOutputStream(File(dir, "page-$name-$theme.png")).use {
                            bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
                        }
                    }
                }
                val failed = File(dir, FAILED).takeIf { it.isFile }?.readText()
                status.text = if (failed == null) "Saved to ${dir.path}" else "Save failed: $failed"
                Timber.i("field app: saved to ${dir.path}, failed: $failed")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "field app: save failed")
                status.text = "Save failed: $e"
            }
        }
    }

    // The panel and the picker.

    private fun panel() {
        panel.removeAllViews()
        panel.addView(button("Reset") { change(Panel.reset(state)) })
        var group = ""
        Panel.rows.filter { it.shown(state) }.forEach { row ->
            if (row.group != group) {
                group = row.group
                panel.addView(text(group, LARGE).apply { setPadding(0, PAD, 0, 0) })
            }
            panel.addView(panelRow(row))
        }
    }

    private fun panelRow(row: PanelRow): View {
        val greyed = row.greyed(state)
        val spinner = Spinner(activity)
        val item = android.R.layout.simple_spinner_dropdown_item
        spinner.adapter = ArrayAdapter(activity, item, row.options)
        val selected = row.selected(state).coerceIn(0, row.options.size - 1)
        spinner.setSelection(selected, false)
        spinner.isEnabled = !greyed
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, at: Int, id: Long) {
                if (at != row.selected(state)) change(row.apply(state, at))
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        val label = text(row.label + if (greyed) " (overridden)" else "", SMALL)
        val box = column(label, spinner)
        row.note?.let { box.addView(text(it, TINY)) }
        box.alpha = if (greyed) GREYED else 1f
        return box
    }

    private fun openPicker(tab: PickerPanel.Tab) {
        panelHost.removeAllViews()
        panelHost.addView(picker.view(state, tab))
    }

    private fun closePicker() {
        panelHost.removeAllViews()
        panelHost.addView(panelScroll)
    }

    private fun onPicked(edit: (FieldAppState) -> FieldAppState) {
        closePicker()
        change(edit(state))
    }

    // Views.

    private fun tile(s: FieldAppState, shot: Shot, focused: Boolean, onTap: (() -> Unit)?): View {
        val box = column(
            text(shot.title, SMALL),
            image(cell(s, shot), s.view.zoom),
        )
        if (shot.caption.isNotEmpty()) box.addView(text(shot.caption, TINY))
        shot.error?.let { box.addView(text(it, TINY).apply { setTextColor(Color.RED) }) }
        box.setPadding(FRAME, FRAME, FRAME, FRAME)
        // As wide as the field, so a long title wraps under it.
        box.layoutParams = LinearLayout.LayoutParams(shot.plan.w * s.view.zoom + 2 * FRAME, WRAP)
        box.setBackgroundColor(if (focused) FOCUS else Color.TRANSPARENT)
        onTap?.let { tap -> box.setOnClickListener { tap() } }
        return box
    }

    private fun image(bitmap: Bitmap, zoom: Int): ImageView {
        val shown = if (zoom == 1) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, bitmap.width * zoom, bitmap.height * zoom, false)
        }
        shown.density = Bitmap.DENSITY_NONE
        return ImageView(activity).apply {
            setImageBitmap(shown)
            scaleType = ImageView.ScaleType.CENTER
            layoutParams = LinearLayout.LayoutParams(shown.width, shown.height)
        }
    }

    private fun text(value: String, size: Float): TextView = TextView(activity).apply {
        text = value
        setTextColor(Color.BLACK)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
        paintFlags = paintFlags or Paint.ANTI_ALIAS_FLAG
    }

    private fun button(label: String, onTap: () -> Unit): Button = Button(activity).apply {
        text = label
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_PX, SMALL)
        setOnClickListener { onTap() }
    }

    private fun row(vararg views: View): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.TOP
        views.forEach { addView(it) }
    }

    private fun column(vararg views: View): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        views.forEach { addView(it) }
    }

    /** Tiles in rows that fit the page's width at the zoom. */
    private fun flow(views: List<View>): View {
        val out = column()
        var line = row()
        var used = 0
        val width = activity.resources.displayMetrics.widthPixels - PANEL_W - PAD
        views.forEach { view ->
            val any = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            view.measure(any, any)
            val w = view.layoutParams?.width?.takeIf { it > 0 } ?: view.measuredWidth
            if (used > 0 && used + w > width) {
                out.addView(line)
                line = row()
                used = 0
            }
            line.addView(view)
            used += w
        }
        if (line.childCount > 0) out.addView(line)
        return out
    }

    companion object {
        const val EXTRA_PAGE = "page"
        const val EXTRA_SAVE = "save"

        /** The folder of the saves, under the app's files. */
        const val SAVE_DIR = "fieldapp"

        /** The file the harness writes when a case fails. */
        private const val FAILED = "FAILED"

        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        private const val PANEL_W = 560
        private const val PAD = 16
        private const val FRAME = 6
        private const val LARGE = 30f
        private const val SMALL = 24f
        private const val TINY = 20f
        private const val GREYED = 0.4f
        private const val PNG_QUALITY = 100

        /** Wider than this is a full-width cell. */
        private const val HALF_LIMIT = 300

        /** The neutral grey under the cards: a stand-in, not the Karoo's page ground. */
        private const val STAND_IN_GROUND = 0xFF808080.toInt()
        private const val PANEL_GROUND = 0xFFF2F2F2.toInt()
        private const val FOCUS = 0xFF2F80ED.toInt()
    }
}
