package com.alex.karoo.doppio.app.debug.fieldapp

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.alex.karoo.doppio.app.core.field.DrawOp
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.PlanJson
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.debug.fieldapp.Look.Companion.MATCH
import com.alex.karoo.doppio.app.debug.fieldapp.Look.Companion.WRAP
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.GuideBox
import com.alex.karoo.doppio.app.field.GuideKind
import com.alex.karoo.doppio.app.field.GuideSet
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
 * in two columns beside them (Preview: how the board is seen; Doppio settings: the app's own)
 * and the states control. Every plan runs on the app's own lane; the bitmaps are made on the main
 * thread, through `FieldView`, at 1:1 Karoo pixels, and shown at the zoom without filtering.
 * The screen takes the look of the design rounds' review pages, dark when the board is.
 *
 * The Icons page ([IconsPage]) takes the whole width instead: no settings beside it, no title,
 * its own top bar in the header. It is built once, in steps, and its fields are planned on the
 * app's own lane; it keeps its views from then on, takes a new look in place, and keeps its
 * switches without drawing the screen again.
 *
 * Extras: `--es page fields|sizes|icons|save` opens a page, `--es icons header|baseline` picks the
 * sub-page of the Icons page; `--ez save true` saves once the page is drawn.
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
    private val fieldView = FieldView(activity, fonts, ProbeIcons.paths)
    private val guides = GuideArt(fonts)
    private val picker = PickerPanel(activity, planner.context, ::onPicked, ::closePicker, ::onTab)

    private var state = codec.load()
    private var job: Job? = null
    private var generation = 0
    private var saveWhenDrawn = false

    /** The picker's open tab, `null` while the settings show. */
    private var pickerTab: PickerPanel.Tab? = null

    /** The icon guides' verdict on each House blend, while House blends status is on. */
    private var blendChecks: Map<SlotPick, BlendCheck> = emptyMap()

    /** What the left side showed last: a picker tab, or [SETTINGS]. */
    private var leftShows: Any? = null
    private var statusText = ""

    /** The page in [pageHost], and how far its sideways scrollers were panned. */
    private var shownPage: Page? = null
    private var panX: List<Int> = emptyList()

    /** What the Icons page keeps across its builds, made on its first showing. */
    private val iconsKit by lazy(LazyThreadSafetyMode.NONE) { IconsKit(fonts) }

    /** The Icons page, kept from its first showing; a new look colours it again in place. */
    private var iconsPage: IconsPage? = null

    private lateinit var look: Look
    private lateinit var root: LinearLayout
    private val leftHost = FrameLayout(activity)
    private lateinit var gutter: View
    private val header = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private val pageHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private val body = ScrollView(activity).apply { isVerticalScrollBarEnabled = false }
    private var status: TextView? = null

    init {
        extras?.getString(EXTRA_PAGE)?.let { name ->
            Page.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?.let { state = state.copy(page = it) }
        }
        extras?.getString(EXTRA_ICONS)?.let { name ->
            IconSet.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?.let { state = state.copy(icons = state.icons.copy(set = it)) }
        }
        saveWhenDrawn = fresh && extras?.getBoolean(EXTRA_SAVE, false) == true
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        refresh()
    }

    fun close() {
        job?.cancel()
        iconsPage?.close()
    }

    // The screen: the two settings columns, then the header and the page.

    private fun dark(s: FieldAppState) = s.view.darkScreen || s.view.theme == Theme.DARK

    /** The rider's colour in the screen's theme: group headings and the focus ring. */
    private fun riderColour(s: FieldAppState): Int {
        val row = ColourTableGen.rows.firstOrNull { it.id == s.style.colour }
            ?: ColourTableGen.rows.first()
        return Color.parseColor(if (dark(s)) row.dark else row.light)
    }

    /** Builds the frame of the screen, once: the left side, the header and the page. */
    private fun frame() {
        body.addView(pageHost)
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            addView(header)
            addView(body, LinearLayout.LayoutParams(MATCH, 0, 1f))
        }
        root = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            // The content takes the width left: measured once, as nothing aligns on a baseline.
            isBaselineAligned = false
            val pad = look.dp(OUTER)
            setPadding(pad, pad, pad, 0)
            val left = LinearLayout.LayoutParams(leftWidth(), MATCH).apply { bottomMargin = pad }
            addView(leftHost, left)
            gutter = look.gap(GUTTER, 0)
            addView(gutter)
            addView(content, LinearLayout.LayoutParams(0, MATCH, 1f))
        }
        activity.setContentView(root)
        hideBars(root)
    }

    /** The look of [s]: a new one when the theme or the rider's colour changed. */
    private fun restyle(s: FieldAppState) {
        val first = !::look.isInitialized
        if (!first && look.dark == dark(s) && look.heading == riderColour(s)) return
        look = Look(activity, fonts, dark(s), riderColour(s))
        if (first) frame()
        // The Icons page stays up, its scroll kept: it takes the new look in place, in icons().
        // Any other page was built in the old look: it comes back once the new one is planned.
        if (s.page != Page.ICONS || !iconsUp()) {
            keepPans()
            pageHost.removeAllViews()
        }
        root.setBackgroundColor(look.c.bg)
        activity.window.decorView.setBackgroundColor(look.c.bg)
    }

    private fun leftWidth() =
        look.dp(PREVIEW_W) + look.dp(COLUMN_GAP) + look.dp(DOPPIO_W)

    /** True while the Icons page's body is the page shown. */
    private fun iconsUp(): Boolean = iconsPage?.body?.parent === pageHost

    /** The Icons page takes the whole width: the left side and the gutter go while it shows. */
    private fun fitFrame(page: Page) {
        val shown = if (page == Page.ICONS) View.GONE else View.VISIBLE
        leftHost.visibility = shown
        gutter.visibility = shown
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

    /** A new state: kept, the frame, the panel and the page drawn again. */
    private fun change(next: FieldAppState) {
        state = next
        refresh()
    }

    private fun refresh() {
        codec.save(state)
        restyle(state)
        fitFrame(state.page)
        headerRow()
        // The Icons page hides the left side: it is built again when another page shows.
        if (state.page != Page.ICONS) left()
        val now = state
        val gen = ++generation
        // The House blends stripes: worked out only while that picker shows them.
        val stripes = now.view.blendStatus && pickerTab == PickerPanel.Tab.BLENDS
        job?.cancel()
        if (now.page == Page.ICONS) {
            // It plans its own fields, after it is up: nothing to wait for.
            show(now, PageShots())
            saveIfAsked(now)
            return
        }
        setStatus("Planning…")
        job = scope.launch {
            val (shots, checks) = try {
                withContext(lane) {
                    val page = planner.page(now)
                    val checks = if (stripes) {
                        runCatching { planner.blendChecks(now, picker.blendPicks()) }
                            .onFailure { Timber.e(it, "field app: blend checks failed") }
                            .getOrDefault(emptyMap())
                    } else {
                        emptyMap()
                    }
                    page to checks
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "field app: planning failed")
                setStatus("Planning failed: $e")
                return@launch
            }
            if (gen != generation) return@launch
            show(now, shots)
            if (checks != blendChecks) {
                blendChecks = checks
                if (pickerTab == PickerPanel.Tab.BLENDS) left()
            }
            setStatus(statusLine(now))
            saveIfAsked(now)
        }
    }

    /** The save asked for with the start ([EXTRA_SAVE]), once the first page is drawn. */
    private fun saveIfAsked(s: FieldAppState) {
        if (!saveWhenDrawn) return
        saveWhenDrawn = false
        save(s)
    }

    private fun setStatus(text: String) {
        statusText = text
        status?.text = text
    }

    private fun statusLine(s: FieldAppState): String {
        val layout = s.style.layout.name.lowercase().replaceFirstChar { it.uppercaseChar() }
        val theme = s.view.theme.name.lowercase().replaceFirstChar { it.uppercaseChar() }
        val ground = if (s.view.boundaries) "cards on the Karoo page grey" else "no cards"
        return "Cell ${s.boardCell} · $layout · $theme · ${s.view.zoom}× · $ground"
    }

    // The header: where we are, the page tabs and Reset. On the Icons page, its own top bar.

    private fun headerRow() {
        header.removeAllViews()
        if (state.page == Page.ICONS) {
            // No title, no Reset and no status line: the bar carries the tabs.
            status = null
            header.addView(icons().header)
            return
        }
        val titles = look.column(
            look.text("Karoo Doppio · Field app", Type.EYEBROW),
            look.text(pageTitle(state.page), Type.H1).apply { setPadding(0, look.dp(6), 0, 0) },
        )
        val top = look.row().apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(titles, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(tabs())
            addView(look.gap(10, 0))
            addView(look.button("Reset", Glyph.RESET) { change(Panel.reset(state)) })
        }
        header.addView(top)
        status = look.text(statusText, Type.LEDE).apply {
            setPadding(0, look.dp(6), 0, look.dp(14))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        header.addView(status)
    }

    /**
     * The page tabs, [selected] picked. Entering the Icons page closes the picker: its left side is
     * gone there.
     */
    private fun tabs(selected: Page = state.page): View = look.seg(
        Page.entries.map(::pageTitle),
        selected.ordinal,
        enabled = true,
        glyphs = Page.entries.map(::pageGlyph),
    ) {
        val page = Page.entries[it]
        if (page == Page.ICONS) pickerTab = null
        change(state.copy(page = page))
    }

    private fun pageTitle(page: Page) = when (page) {
        Page.FIELDS -> "Fields"
        Page.SIZES -> "Sizes"
        Page.ICONS -> "Icons"
        Page.SAVE -> "Save"
    }

    private fun pageGlyph(page: Page) = when (page) {
        Page.FIELDS -> Glyph.FIELDS
        Page.SIZES -> Glyph.SIZES
        Page.ICONS -> Glyph.ICONS
        Page.SAVE -> Glyph.SAVE
    }

    /**
     * The Icons page: the one kept, in the current look (a new look colours it again in place), or
     * a new one. Its switches are kept in the state and the prefs here, without [change]: that
     * would build the screen again.
     */
    private fun icons(): IconsPage {
        iconsPage?.let { page ->
            page.restyle(look) { tabs(Page.ICONS) }
            return page
        }
        return IconsPage(
            context = activity,
            look = look,
            kit = iconsKit,
            start = state.icons,
            tabs = tabs(Page.ICONS),
            fields = ::iconFields,
            onChange = { next ->
                state = state.copy(icons = next)
                codec.save(state)
            },
            onDark = ::iconsDark,
        ).also { iconsPage = it }
    }

    /**
     * Plans and paints the fields of the Icons page's [icons] in [set], and gives each as it is
     * ready: one at a time on the lane, so another page's plans come in between. One that fails is
     * logged, and its frame stays empty.
     */
    private fun iconFields(
        set: IconSet,
        icons: List<IconId>,
        dark: Boolean,
        give: (IconId, Bitmap) -> Unit,
    ) {
        val theme = if (dark) Theme.DARK else Theme.LIGHT
        scope.launch {
            for (icon in icons) {
                try {
                    withContext(lane) { planner.icon(set, icon, theme) }?.let { give(icon, it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "field app: no field for ${icon.value} in ${set.label}")
                }
            }
        }
    }

    /**
     * Light or Dark from the Icons page, whose left side is gone: Dark turns Dark screen on; Light
     * turns it off and puts the board in Light, as a dark board would keep the page dark.
     */
    private fun iconsDark(dark: Boolean) {
        val view = if (dark) {
            state.view.copy(darkScreen = true)
        } else {
            state.view.copy(darkScreen = false, theme = Theme.LIGHT)
        }
        change(state.copy(view = view))
    }

    // The left side: the two settings columns, or the picker in their place.

    /**
     * Builds the left side anew. When it shows what it showed before (the settings, or the same
     * picker tab), its scrolled lists keep where they were.
     */
    private fun left() {
        val tab = pickerTab
        val shows: Any = tab ?: SETTINGS
        val kept = if (shows == leftShows) scrolls(leftHost).map { it.scrollY } else emptyList()
        leftShows = shows
        leftHost.removeAllViews()
        if (tab != null) {
            leftHost.addView(picker.view(state, tab, look, leftWidth(), blendChecks))
        } else {
            leftHost.addView(columns())
        }
        scrolls(leftHost).zip(kept).forEach { (scroll, y) -> scroll.post { scroll.scrollTo(0, y) } }
    }

    private fun scrolls(view: View): List<ScrollView> = when (view) {
        is ScrollView -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { scrolls(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun columns(): View {
        val columns = look.row()
        PanelColumn.entries.forEachIndexed { i, column ->
            val width = look.dp(if (column == PanelColumn.PREVIEW) PREVIEW_W else DOPPIO_W)
            val card = panelColumn(column, width - 2 * look.dp(Look.CARD_PAD))
            val scroll = ScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                isFillViewport = true
                addView(card)
            }
            if (i > 0) columns.addView(look.gap(COLUMN_GAP, 0))
            columns.addView(scroll, LinearLayout.LayoutParams(width, MATCH))
        }
        return columns
    }

    private fun panelColumn(column: PanelColumn, inner: Int): LinearLayout {
        val card = look.card()
        card.setPadding(card.paddingLeft, look.dp(10), card.paddingRight, look.dp(OUTER))
        card.addView(look.text(column.title, Type.H3))
        card.addView(look.text(column.note, Type.NOTE).apply { setPadding(0, look.dp(2), 0, 0) })
        Panel.groups.filter { it.column == column }.forEach { group ->
            val rows = Panel.rows.filter { it.group == group.name && it.shown(state) }
            if (rows.isEmpty()) return@forEach
            card.addView(look.group(group.glyph, group.name))
            rows.forEach { card.addView(panelRow(it, inner)) }
            if (group.name == GUIDES_GROUP && state.view.guides) card.addView(legend(inner))
        }
        return card
    }

    private fun panelRow(row: PanelRow, width: Int): View {
        val greyed = row.greyed(state)
        val selected = row.selected(state).coerceIn(0, row.options.size - 1)
        val on = !greyed
        val pick: (Int) -> Unit = { at ->
            if (at != row.selected(state)) change(row.apply(state, at))
        }
        val control = when {
            row.label == COLOUR_ROW -> look.dropdown(row.options, selected, on, swatches(), pick)
            row.options.size > SWITCH_MAX -> look.dropdown(row.options, selected, on, null, pick)
            else -> look.seg(row.short ?: row.options, selected, on, width, onPick = pick)
        }
        val label = row.label + if (greyed) " (overridden)" else ""
        return look.settingRow(label, control, row.note, greyed, width)
    }

    /** The offered colours as dots: dark tone, light tone. */
    private fun swatches(): List<Pair<Int, Int>> = Panel.COLOURS.map { id ->
        val row = ColourTableGen.rows.first { it.id == id }
        Color.parseColor(row.dark) to Color.parseColor(row.light)
    }

    /** What each guide colour marks. */
    private fun legend(width: Int): View {
        val flow = Flow(activity, look.dp(12), look.dp(6), width)
        val kinds = GuideKind.entries.filter { it.icons == state.view.iconGuides && it.legend }
        kinds.forEach { kind ->
            // The two line styles are drawn in the page's ink; the colours mean the status.
            val styleOnly = kind == GuideKind.CENTRE_LINE || kind == GuideKind.ICON_EDGES
            val colour = if (styleOnly) look.c.ink else GuideArt.COLOURS.getValue(kind)
            val sample = View(activity).apply {
                background = GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    val dash = if (GuideArt.dashed(kind)) look.dp(3).toFloat() else 0f
                    setStroke(look.dp(2), colour, dash, dash)
                }
                layoutParams = LinearLayout.LayoutParams(look.dp(LEGEND_W), look.dp(LEGEND_H))
            }
            flow.addView(
                look.row(sample, look.text(kind.label, Type.NOTE).apply {
                    setPadding(look.dp(6), 0, 0, 0)
                }).apply { gravity = Gravity.CENTER_VERTICAL },
            )
        }
        return flow.apply { setPadding(0, look.dp(6), 0, look.dp(2)) }
    }

    /**
     * Header's second icon in its one place per cell (the Fixed place probe): not judged, drawn
     * green, or yellow where the rows come within 3 px ([close]); `null` elsewhere.
     */
    private fun fixedSecond(s: FieldAppState, close: Boolean): GuideKind? =
        if (s.style.layout == Layout.HEADER && s.secondIcon == SecondIconProbe.FIXED) {
            if (close) GuideKind.ICON_CLOSE else GuideKind.ALIGNED
        } else {
            null
        }

    /** All the guides of [shot], or only its icons' when Guides show is Icons. */
    private fun guideSet(s: FieldAppState, shot: Shot): GuideSet = if (s.view.iconGuides) {
        guides.icons(
            shot.plan,
            shot.cell,
            baseline = s.style.layout == Layout.BASELINE,
            fixedSecond = fixedSecond(s, shot.check == BlendCheck.CLOSE),
        )
    } else {
        guides.of(shot.plan, shot.cell)
    }

    private fun openPicker(tab: PickerPanel.Tab) {
        pickerTab = tab
        // House blends with its status on: plan again for its stripes.
        if (tab == PickerPanel.Tab.BLENDS && state.view.blendStatus) refresh() else left()
    }

    private fun onTab(tab: PickerPanel.Tab) = openPicker(tab)

    private fun closePicker() {
        pickerTab = null
        left()
    }

    /**
     * A pick in Main or Second goes back to the settings. House blends stays open, so one blend
     * after another can be tried on the focused field; its Settings button goes back.
     */
    private fun onPicked(edit: (FieldAppState) -> FieldAppState) {
        if (pickerTab != PickerPanel.Tab.BLENDS) pickerTab = null
        change(edit(state))
    }

    // The pages.

    /**
     * Builds the page anew. When it is the page shown before, its sideways scrollers keep where
     * they were panned to, in order; the page's own vertical scroll is never rebuilt. The Icons
     * page is not built anew: the one kept shows again, and while it is up it stays as it is.
     */
    private fun show(s: FieldAppState, shots: PageShots) {
        if (s.page == Page.ICONS && iconsUp()) return
        keepPans()
        val kept = if (s.page == shownPage) panX else emptyList()
        shownPage = s.page
        pageHost.removeAllViews()
        when (s.page) {
            Page.FIELDS -> fieldsPage(s, shots)
            Page.SIZES -> sizesPage(s, shots)
            Page.ICONS -> pageHost.addView(icons().body, LinearLayout.LayoutParams(MATCH, WRAP))
            Page.SAVE -> savePage()
        }
        pageHost.addView(look.gap(0, OUTER * 2))
        pans(pageHost).zip(kept).forEach { (pan, x) -> pan.post { pan.scrollTo(x, 0) } }
    }

    /** Notes how far the page's sideways scrollers are panned, while the page is up. */
    private fun keepPans() {
        if (pageHost.childCount > 0) panX = pans(pageHost).map { it.scrollX }
    }

    private fun pans(view: View): List<HorizontalScrollView> = when (view) {
        is HorizontalScrollView -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { pans(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun section(title: String, lede: String?) {
        pageHost.addView(look.text(title, Type.H2).apply { setPadding(0, look.dp(10), 0, 0) })
        lede?.let {
            pageHost.addView(look.text(it, Type.LEDE).apply { setPadding(0, look.dp(4), 0, 0) })
        }
    }

    /**
     * [flow] in a sideways scroller: it wraps at the page's width as before, and a field wider
     * than the page at a big zoom pans instead of being cut.
     */
    private fun pan(flow: Flow): View = HorizontalScrollView(activity).apply {
        isHorizontalScrollBarEnabled = false
        addView(flow, FrameLayout.LayoutParams(WRAP, WRAP))
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
    }

    private fun actions(vararg views: View): View {
        val flow = Flow(activity, look.dp(8), look.dp(8))
        views.forEach { flow.addView(it) }
        return flow.apply { setPadding(0, look.dp(10), 0, look.dp(12)) }
    }

    private fun fieldsPage(s: FieldAppState, shots: PageShots) {
        val n = s.focus + 1
        section("The board", "Tap a field to focus it; the picker and the states change Blend $n.")
        // The page's taps read the live state: a page stays up while the next one is planned.
        val add = look.button("Add", Glyph.PLUS) {
            val now = state
            if (now.slots.size < FieldAppState.MAX_SLOTS) {
                val slots = now.slots + FieldAppState.FIRST_SLOT
                change(now.copy(slots = slots, focus = now.slots.size))
            }
        }.apply { alpha = if (s.slots.size < FieldAppState.MAX_SLOTS) 1f else Look.GREYED }
        val remove = look.button("Remove", Glyph.MINUS) {
            val now = state
            if (now.slots.size > 1) {
                val slots = now.slots.filterIndexed { i, _ -> i != now.focus }
                change(now.copy(slots = slots, focus = (now.focus - 1).coerceAtLeast(0)))
            }
        }.apply { alpha = if (s.slots.size > 1) 1f else Look.GREYED }
        val buttons = listOfNotNull(
            add,
            remove,
            look.button("House blends", Glyph.BLENDS) { openPicker(PickerPanel.Tab.BLENDS) },
            look.button("Pick main", Glyph.MAIN) { openPicker(PickerPanel.Tab.MAIN) },
            look.button("Pick second", Glyph.SECOND) { openPicker(PickerPanel.Tab.SECOND) },
            guidesSwitch(s),
        )
        pageHost.addView(actions(*buttons.toTypedArray()))
        val board = look.board(ground(s))
        shots.board.forEachIndexed { i, shot ->
            board.addView(
                tile(s, shot, focused = i == s.focus) {
                    change(state.copy(focus = i.coerceAtMost(state.slots.size - 1)))
                },
            )
        }
        pageHost.addView(pan(board))

        section("One value, every state", shots.fillCaption.ifEmpty { null })
        pageHost.addView(
            actions(
                look.button("Prev", Glyph.PREV) { step(-1) },
                look.button("Next", Glyph.NEXT) { step(1) },
                look.button("Focused main", Glyph.MAIN, primary = s.fill == null) {
                    change(state.copy(fill = null))
                },
            ),
        )
        val fill = look.board(ground(s))
        shots.fill.forEach { fill.addView(tile(s, it, focused = false, onTap = null)) }
        pageHost.addView(pan(fill))
    }

    /** The fill's value [by] steps along the catalogue from the one shown now. */
    private fun step(by: Int) {
        val values = planner.context.catalogue.values.map { it.id }
        val at = values.indexOf(state.fill ?: state.focused.main).coerceAtLeast(0)
        change(state.copy(fill = values[Math.floorMod(at + by, values.size)]))
    }

    /**
     * The panel's Zoom and Guides switches, also on the pages while Guides on board is on: a
     * picker takes the panel's place.
     */
    private fun guidesSwitch(s: FieldAppState): View? = if (s.view.guidesOnBoard) {
        val zooms = ViewSettings.ZOOMS
        look.row(
            look.seg(zooms.map { "$it×" }, zooms.indexOf(s.view.zoom).coerceAtLeast(0), true) {
                val now = state
                change(now.copy(view = now.view.copy(zoom = zooms[it])))
            },
            look.gap(8, 0),
            look.seg(listOf("Guides off", "Guides on"), if (s.view.guides) 1 else 0, true) {
                val now = state
                change(now.copy(view = now.view.copy(guides = it == 1)))
            },
        )
    } else {
        null
    }

    private fun sizesPage(s: FieldAppState, shots: PageShots) {
        val n = s.focus + 1
        section("Every cell size", "Blend $n at each cell; under each, what the fit took.")
        // The pickers, as on the board, so a field can change here too.
        val buttons = listOfNotNull(
            look.button("House blends", Glyph.BLENDS) { openPicker(PickerPanel.Tab.BLENDS) },
            look.button("Pick main", Glyph.MAIN) { openPicker(PickerPanel.Tab.MAIN) },
            look.button("Pick second", Glyph.SECOND) { openPicker(PickerPanel.Tab.SECOND) },
            guidesSwitch(s),
        )
        pageHost.addView(actions(*buttons.toTypedArray()))
        val board = look.board(ground(s))
        // Smallest first, so a switch of field shows the same small cell at the top.
        shots.sizes.sortedWith(compareBy({ it.plan.w * it.plan.h }, { it.plan.h })).forEach {
            board.addView(tile(s, it, focused = false, onTap = null, captionLines = 2))
        }
        pageHost.addView(look.gap(0, 12))
        pageHost.addView(pan(board))
        section("Map pages", "480 × 800, the board's next fields after the focused one.")
        pageHost.addView(look.gap(0, 12))
        val maps = Flow(activity, look.dp(14), look.dp(14))
        shots.maps.forEach { map ->
            val bitmap = page(s, map, s.view.guides)
            val edge = look.dp(1)
            val framed = FrameLayout(activity).apply {
                background = look.round(Color.TRANSPARENT, 2f, look.c.line)
                setPadding(edge, edge, edge, edge)
                addView(image(bitmap))
            }
            // As wide as its page, so a page wider than the screen at a big zoom pans whole.
            maps.addView(
                look.column(
                    look.text(map.name, Type.CAPTION).apply { setPadding(0, 0, 0, look.dp(6)) },
                    framed,
                ),
                ViewGroup.LayoutParams(bitmap.width + 2 * edge, WRAP),
            )
        }
        pageHost.addView(pan(maps))
    }

    private fun savePage() {
        val card = look.card()
        card.addView(look.text("Save the board", Type.H2))
        card.addView(
            look.text(
                "Writes files/fieldapp/<stamp>/: each board field plain on its theme's cell " +
                    "colour, light and dark, as the gallery names cells, and the four map pages " +
                    "at 480 × 800 in the theme shown. Guides are never saved.",
                Type.LEDE,
            ).apply { setPadding(0, look.dp(6), 0, look.dp(14)) },
        )
        card.addView(look.row(look.button("Save now", Glyph.SAVE, primary = true) { save(state) }))
        pageHost.addView(look.gap(0, 10))
        pageHost.addView(card, LinearLayout.LayoutParams(look.dp(SAVE_W), WRAP))
    }

    // Bitmaps: the field through FieldView, at 1:1, on the board's ground; then the zoom and
    // guides.

    private fun ground(s: FieldAppState): Int {
        val dark = s.view.theme == Theme.DARK
        if (s.view.boundaries) return if (dark) KAROO_PAGE_DARK else KAROO_PAGE_LIGHT
        val all = FieldTokensGen.colors
        return Color.parseColor((if (dark) all.dark else all.light).pageNoBoundaries)
    }

    /**
     * One field at 1:1, clear where it draws nothing: outside a card's round corners the board's
     * own ground shows, the same colour, so the focus ring can follow the card's corners. A map
     * page draws its ground first.
     */
    private fun cell(s: FieldAppState, shot: Shot): Bitmap {
        val bitmap = Bitmap.createBitmap(shot.plan.w, shot.plan.h, Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap), s, shot)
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

    /**
     * A map page: at 1:1 for a save, or [zoomed] to show at the zoom, with the guides if
     * [withGuides].
     */
    private fun page(
        s: FieldAppState,
        map: MapShot,
        withGuides: Boolean,
        zoomed: Boolean = true,
    ): Bitmap {
        val bitmap =
            Bitmap.createBitmap(PageTable.PAGE_W, PageTable.PAGE_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(ground(s))
        map.cells.forEach { (at, shot) ->
            canvas.drawBitmap(cell(s, shot), at.x.toFloat(), at.y.toFloat(), null)
        }
        if (!zoomed) return bitmap
        val zoom = s.view.zoom
        val shown = zoom(bitmap, zoom)
        if (withGuides) {
            val over = Canvas(shown)
            map.cells.forEach { (at, shot) ->
                val set = guideSet(s, shot)
                guides.draw(
                    over, set, shot.plan.w, shot.plan.h, zoom,
                    (at.x * zoom).toFloat(), (at.y * zoom).toFloat(),
                )
            }
        }
        return shown
    }

    /** [bitmap] at [zoom], each pixel a square, never filtered. */
    private fun zoom(bitmap: Bitmap, zoom: Int): Bitmap {
        if (zoom == 1) return bitmap
        val config = bitmap.config ?: Bitmap.Config.ARGB_8888
        val out = Bitmap.createBitmap(bitmap.width * zoom, bitmap.height * zoom, config)
        val matrix = Matrix().apply { setScale(zoom.toFloat(), zoom.toFloat()) }
        Canvas(out).drawBitmap(bitmap, matrix, Paint().apply { isFilterBitmap = false })
        return out
    }

    // Save.

    private fun save(s: FieldAppState) {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
        val dir = File(activity.filesDir, "$SAVE_DIR/$stamp")
        setStatus("Saving…")
        scope.launch {
            try {
                val maps = withContext(lane) { planner.page(s.copy(page = Page.SIZES)).maps }
                val pages = maps.map { it.name to page(s, it, withGuides = false, zoomed = false) }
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
                setStatus(if (failed == null) "Saved to ${dir.path}" else "Save failed: $failed")
                Timber.i("field app: saved to ${dir.path}, failed: $failed")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "field app: save failed")
                setStatus("Save failed: $e")
            }
        }
    }

    // Tiles: a title kept to two lines, the picture in its focus ring, a caption.

    private fun tile(
        s: FieldAppState,
        shot: Shot,
        focused: Boolean,
        captionLines: Int = 0,
        onTap: (() -> Unit)?,
    ): View {
        val zoom = s.view.zoom
        val picture = cell(s, shot).let { bitmap ->
            val shown = zoom(bitmap, zoom)
            if (s.view.guides) {
                val set = guideSet(s, shot)
                guides.draw(Canvas(shown), set, shot.plan.w, shot.plan.h, zoom)
            }
            // The second icon's box in grey while it is drawn as a mark alone (a probe).
            if (s.secondIcon == SecondIconProbe.MODIFIER && s.style.layout == Layout.HEADER) {
                val marks = shot.plan.ops.filterIsInstance<DrawOp.Icon>()
                    .filter { ProbeMark.byId(it.id) != null }
                    .map { GuideBox(GuideKind.IDEAL, it.x, it.y, it.x + it.box, it.y + it.box) }
                val set = GuideSet(marks, emptyList())
                guides.draw(Canvas(shown), set, shot.plan.w, shot.plan.h, zoom)
            }
            image(shown)
        }
        val pad = look.dp(RING_PAD)
        val ring = if (focused) {
            val stroke = look.dp(RING)
            GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                setStroke(stroke, look.heading)
                // The stroke's middle runs [pad] - stroke / 2 outside the card's edge, so its
                // radius is the card's plus that: the gap stays even round the corners.
                cornerRadius = FieldTokensGen.page.cornerRadius * zoom + pad - stroke / 2f
            }
        } else {
            null
        }
        // Over the picture, not under it: at a big zoom the card's soft corner pixels become
        // blocks that reach past its curve, and they pass under the ring.
        val framed = FrameLayout(activity).apply {
            setPadding(pad, pad, pad, pad)
            foreground = ring
            addView(picture)
        }
        val width = shot.plan.w * zoom + 2 * pad
        val ink = captionInk(ground(s))
        val title = look.text(shot.title, Type.CAPTION, ink).apply {
            setLines(TITLE_LINES)
            gravity = Gravity.BOTTOM
            ellipsize = TextUtils.TruncateAt.END
            setPadding(pad, 0, pad, look.dp(2))
        }
        val box = look.column(title, framed)
        if (captionLines > 0) {
            box.addView(
                look.text(shot.caption, Type.NOTE, ink).apply {
                    minLines = captionLines
                    setPadding(pad, look.dp(2), pad, 0)
                },
            )
        }
        shot.error?.let {
            box.addView(look.text(it, Type.NOTE, look.c.warn).apply { setPadding(pad, 0, pad, 0) })
        }
        box.layoutParams = LinearLayout.LayoutParams(width, WRAP)
        onTap?.let { tap ->
            box.isClickable = true
            box.setOnClickListener { tap() }
        }
        return box
    }

    /** Words on a Karoo page: dark on a light ground, light on a dark one. */
    private fun captionInk(ground: Int): Int {
        val light = Color.luminance(ground) > LIGHT_GROUND
        return if (light) CAPTION_ON_LIGHT else CAPTION_ON_DARK
    }

    private fun image(bitmap: Bitmap): ImageView {
        bitmap.density = Bitmap.DENSITY_NONE
        return ImageView(activity).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.CENTER
            layoutParams = FrameLayout.LayoutParams(bitmap.width, bitmap.height)
        }
    }

    companion object {
        const val EXTRA_PAGE = "page"
        const val EXTRA_ICONS = "icons"
        const val EXTRA_SAVE = "save"

        /** The folder of the saves, under the app's files. */
        const val SAVE_DIR = "fieldapp"

        /** The file the harness writes when a case fails. */
        private const val FAILED = "FAILED"

        // Sizes in dp, after the review pages: two panel columns, their gaps, the page's edge.
        private const val PREVIEW_W = 262
        private const val DOPPIO_W = 318
        private const val COLUMN_GAP = 12
        private const val GUTTER = 22
        private const val OUTER = 16
        private const val SAVE_W = 560
        private const val RING = 3
        private const val RING_PAD = 4
        private const val LEGEND_W = 18
        private const val LEGEND_H = 11
        private const val TITLE_LINES = 2
        private const val PNG_QUALITY = 100

        /** Rows with more options than this take a drop-down, not a switch. */
        private const val SWITCH_MAX = 6
        private const val COLOUR_ROW = "Colour"

        /** The left side shows the settings columns. */
        private val SETTINGS = Any()
        private const val GUIDES_GROUP = "Preview"

        /**
         * The Karoo's page ground with Data boundaries On, measured on the device for the design
         * kit (the field tokens hold only the ground with them Off). The cards sit on it.
         */
        private const val KAROO_PAGE_LIGHT = 0xFFDDDDDD.toInt()
        private const val KAROO_PAGE_DARK = 0xFF484848.toInt()

        private const val LIGHT_GROUND = 0.4f
        private const val CAPTION_ON_LIGHT = 0xFF3A3F3D.toInt()
        private const val CAPTION_ON_DARK = 0xFFE3E7E5.toInt()
    }
}
