package com.alex.karoo.doppio.app.debug.fieldapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.gen.IconIds
import com.alex.karoo.doppio.app.debug.fieldapp.Look.Companion.MATCH
import com.alex.karoo.doppio.app.debug.fieldapp.Look.Companion.WRAP
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.IconAnatomies
import com.alex.karoo.doppio.app.field.IconAnatomy
import com.alex.karoo.doppio.app.field.IconOutline
import com.alex.karoo.doppio.app.field.MarkBox
import com.alex.karoo.doppio.app.field.ModifierPlace
import com.alex.karoo.doppio.app.field.OverlapGroup
import com.alex.karoo.doppio.app.field.OverlapIcon
import com.alex.karoo.doppio.app.field.PlexFamily
import com.alex.karoo.doppio.app.field.gen.IconAnatomyGen
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import com.alex.karoo.doppio.app.field.paint.IconMark
import java.util.EnumMap

/**
 * What the Icons page keeps from one build to the next: the icons' drawer over the app's own
 * paths, their outlines, the sheets' paints and the small pictures, each made once, and the
 * tables the page reads. Main thread only, as what it holds.
 */
class IconsKit(val fonts: FontBook) {
    val marks = IconMark(IconPathsGen)

    /** The marks with the average bar's legend icons ([HeaderLegend]), a proof of concept. */
    val legendMarks = IconMark(ProbeIcons.paths)
    val outline = IconOutline(IconPathsGen)
    val art = SheetArt(fonts)
    val rasters = IconRasters(marks)
    val anatomies: IconAnatomies = IconAnatomyGen
    val uses = IconUses()
    val alignment = MarkAlignment.page(anatomies)
    val modifiers: List<ModifierLine> =
        ModifierAlign.lines(anatomies.modifiers, anatomies, uses)
}

/**
 * The field app's Icons page: every value icon large with its guides, family by family, drawn as
 * the app draws it ([IconMark] over the app's own paths), after a section on how the modifiers
 * align. It takes the whole width and has no title: its [header] is the top bar, which carries
 * the page tabs ([tabs]), and the key; its [body] goes in the page's scroller.
 *
 * - The top bar: Collapse all, the layers ([SheetLayer]) with Hide all guides, See-through,
 *   Size, Light or Dark, Key, and the tabs.
 * - How all modifier icons align: each modifier once on its example icon, against the corner it
 *   shares with the others of its place, the top ones then the bottom ones: a table and the
 *   corner close up ([OverlayView]), then a card each in the families' grid, so a modifier's
 *   card is as wide as an icon's at every size.
 * - The families ([IconFamily]): a card per icon with its running number, the values that draw
 *   it ([IconUses]), its sheet ([IconSheetView]), its small copies and its pixels at the Karoo's
 *   sizes, and the gaps between its parts. A family whose icons share their parts also has All
 *   on one box ([IconFamily.overlap]), with the table of where each part's edges are.
 *
 * It is built in steps, so the screen answers at once:
 * - The top bar, the key and every heading come with the page.
 * - What a heading folds ([Part]: a family's cards with its All on one box, a corner's table,
 *   close-up and cards) is built once it is open, not before: one part per main-thread message,
 *   posted on [body], so a frame can come between two parts and nothing is built while the page
 *   is off the screen. A part opened by a tap comes before the rest.
 * - The small pictures are made when they are first drawn ([PixelView], [SmallCopiesView]).
 *
 * A switch draws again or lays out again in place and hands the new view to [onChange] to keep.
 * Light or Dark goes to [onDark]; the new look comes back through [restyle], which colours the
 * views already built again in place: nothing is built anew. Main thread only.
 */
class IconsPage(
    private val context: Context,
    look: Look,
    private val kit: IconsKit,
    start: IconsView,
    tabs: View,
    private val onChange: (IconsView) -> Unit,
    private val onDark: (Boolean) -> Unit,
) {
    /** The look the page wears; [restyle] gives it another. */
    var look: Look = look
        private set

    private var shows = start
    private var colours = SheetColours.of(look)
    private val sans = kit.fonts.plex(PlexFamily.SANS, REGULAR)
    private val sansBold = kit.fonts.plex(PlexFamily.SANS, SEMIBOLD)
    private val monoBold = kit.fonts.plex(PlexFamily.MONO, SEMIBOLD)

    // What a switch reaches, kept as it is built.
    private val sheets = mutableListOf<IconSheetView>()
    private val legendViews = HashMap<IconId, LegendPocView>()
    private val soloViews = HashMap<IconId, MutableList<SoloIconView>>()

    /** Each solo row's fold and Collapse chip, and its views, Decided chip and icons. */
    private val soloFolds = HashMap<String, kotlin.Pair<Fold, TextView>>()
    private val soloRowViews = mutableListOf<PreviewViews>()

    /** Each legend card and its Decided chip; each preview row's views, chip and icons. */
    private val legendCards = HashMap<IconId, kotlin.Pair<View, TextView>>()
    private val previewViews = mutableListOf<PreviewViews>()

    /** Each family's fold in the legend section, and its Collapse chip. */
    private val legendFolds =
        EnumMap<IconFamily, kotlin.Pair<Fold, TextView>>(IconFamily::class.java)

    /** The icons settled before any is toggled by hand ([IconsView.decided]). */
    private val startDecided: Set<IconId> = HeaderLegend.startDecided()
    private val modifierSheets = mutableListOf<IconSheetView>()
    private val overlays = mutableListOf<OverlayView>()
    private val smalls = mutableListOf<SmallCopiesView>()
    private val pixels = mutableListOf<PixelView>()
    private val grids = mutableListOf<ColumnGrid>()
    private val panels = mutableListOf<OverlapPanel>()
    private val families = EnumMap<IconFamily, Fold>(IconFamily::class.java)
    private val corners = EnumMap<ModifierPlace, Fold>(ModifierPlace::class.java)
    private val layerChips = EnumMap<SheetLayer, TextView>(SheetLayer::class.java)
    private val sizeHolder = FrameLayout(context)
    private val themeHolder = FrameLayout(context)
    private val tabsHolder = FrameLayout(context)
    private lateinit var modifiers: Fold
    private lateinit var collapse: TextView
    private lateinit var guides: TextView
    private lateinit var see: TextView
    private lateinit var keyChip: TextView
    private lateinit var greyChip: TextView
    private lateinit var key: View

    /** What a new look colours again: a step for each view built so far, in building order. */
    private val painters = mutableListOf<() -> Unit>()

    /** What the headings fold, built late, in page order: the two corners, then the families. */
    private val parts = mutableListOf<Part>()

    /** The parts a tap opened and not yet built, in the order they go first. */
    private val tapped = mutableListOf<Part>()

    /** A step is posted and has not run yet. */
    private var posted = false

    /** The screen is gone: no step runs any more. */
    private var closed = false

    /** One step of the build: the next part, then the next step posted. */
    private val step = Runnable {
        posted = false
        next()?.build()
        schedule()
    }

    /**
     * Whether the legend section is open: the page's own, not kept. Set before [body] is built,
     * which reads it.
     */
    private var legendOpen = true

    /** The legend preview's pairs, 1:1, and their cell: shown at the Size's scale. */
    private lateinit var previewBody: LinearLayout
    private val legendGrids = mutableListOf<ColumnGrid>()
    private var previewCell = ""
    private var previewRows: List<PreviewRow> = emptyList()

    /** The top bar and the key, fixed above the page. */
    val header: View = top(tabs)

    /** The modifier section and the families, for the page's scroller. */
    val body: View = sections()

    init {
        sync(null, shows)
    }

    /**
     * Gives the page [next], a new look, in place: every view built so far keeps its place, the
     * scroll and the switches stay, and only the colours change. [tabs] makes the page tabs in
     * that look. Nothing happens for the look the page already wears.
     */
    fun restyle(next: Look, tabs: () -> View) {
        if (next === look) return
        look = next
        colours = SheetColours.of(next)
        tabsHolder.removeAllViews()
        tabsHolder.addView(tabs())
        themeHolder.removeAllViews()
        themeHolder.addView(theme())
        painters.forEach { it() }
        // The chips of the switches, the Size switch and the tables of All on one box.
        sync(null, shows)
    }

    /** Stops the build for good, as the screen goes: a step posted is taken back. */
    fun close() {
        closed = true
        body.removeCallbacks(step)
    }

    // Switches: each one shows the new view in place, then hands it on.

    private fun update(next: IconsView) {
        if (next == shows) return
        val before = shows
        shows = next
        sync(before, next)
        onChange(next)
    }

    /**
     * Brings the views from [before], `null` when they were just built or took a new look, to
     * [now], and has the parts [now] opens built.
     */
    private fun sync(before: IconsView?, now: IconsView) {
        if (before?.hidden != now.hidden) layers(now.layers)
        if (before?.seeThrough != now.seeThrough) {
            sheets.forEach { it.seeThrough = now.seeThrough }
            modifierSheets.forEach { it.seeThrough = now.seeThrough }
            press(see, now.seeThrough)
        }
        if (before?.size != now.size) size(now.size)
        if (before?.keyFolded != now.keyFolded) {
            key.visibility = if (now.keyFolded) View.GONE else View.VISIBLE
            press(keyChip, !now.keyFolded)
        }
        if (before != null && before.previewClosed != now.previewClosed) drawPreview()
        if (before?.soloClosed != now.soloClosed) {
            soloFolds.forEach { (name, fold) ->
                val open = name !in now.soloClosed
                fold.first.open(open)
                fold.second.text = if (open) COLLAPSE else EXPAND
            }
        }
        if (before?.legendClosed != now.legendClosed) {
            legendFolds.forEach { (family, fold) ->
                val open = family !in now.legendClosed
                fold.first.open(open)
                fold.second.text = if (open) COLLAPSE else EXPAND
            }
        }
        if (before?.decided != now.decided || before?.greyDecided != now.greyDecided) {
            press(greyChip, now.greyDecided)
            showDecided()
        }
        families.forEach { (family, fold) -> fold.open(family !in now.closed) }
        modifiers.open(!now.modifiersClosed)
        corners.forEach { (place, fold) -> fold.open(place !in now.cornersClosed) }
        val overlay = before == null || before.overlaysClosed != now.overlaysClosed ||
            before.overlayHidden != now.overlayHidden
        if (overlay) panels.forEach { it.show(now) }
        collapse.text = if (now.allClosed) EXPAND_ALL else COLLAPSE_ALL
        if (before != null) {
            tapped.addAll(0, parts.filter { !it.built && it.openIn(now) && !it.openIn(before) })
        }
        schedule()
    }

    private fun layers(layers: SheetLayers) {
        sheets.forEach { it.layers = layers }
        val alone = alone(layers)
        modifierSheets.forEach { it.layers = alone }
        overlays.forEach { it.layers = layers }
        val small = shownIf(SheetLayer.SMALL, layers)
        smalls.forEach { it.visibility = small }
        val pixel = shownIf(SheetLayer.PIXELS, layers)
        pixels.forEach { it.visibility = pixel }
        soloViews.values.forEach { views -> views.forEach { it.layers = layers } }
        layerChips.forEach { (layer, chip) -> press(chip, layer in layers) }
        guides.text = if (layers.anyGuide) HIDE_GUIDES else SHOW_GUIDES
    }

    private fun size(size: IconSize) {
        grids.forEach { it.columns = size.columns }
        legendGrids.forEach { it.columns = legendColumns(size) }
        legendViews.values.forEach { it.scale = size.poc }
        soloViews.values.flatten().forEach { it.scale = size.poc }
        drawPreview()
        pixels.forEach { it.zoom = size.zoom }
        panels.forEach { it.size(size) }
        sizeHolder.removeAllViews()
        sizeHolder.addView(
            look.seg(IconSize.entries.map { it.label }, size.ordinal, enabled = true) {
                update(shows.copy(size = IconSize.entries[it]))
            },
        )
    }

    /** The layers a modifier's card draws of [layers]: its squares, its mark's edges, numbers. */
    private fun alone(layers: SheetLayers) = SheetLayers(layers.bits and MODIFIER_LAYERS.bits)

    private fun shownIf(layer: SheetLayer, layers: SheetLayers = shows.layers): Int =
        if (layer in layers) View.VISIBLE else View.GONE

    private fun <T> Set<T>.flip(item: T): Set<T> = if (item in this) this - item else this + item

    // Building in steps.

    /** What a heading folds, built the first time it is open. */
    private abstract inner class Part {
        var built = false
            private set

        /** Whether [v] shows this part open. */
        abstract fun openIn(v: IconsView): Boolean

        /** Builds the part's views in the page's switches and look, and puts them in place. */
        protected abstract fun make()

        fun build() {
            if (built) return
            built = true
            make()
        }
    }

    /** The part to build next: the first one a tap opened, else the first one open; or none. */
    private fun next(): Part? {
        tapped.removeAll { it.built || !it.openIn(shows) }
        return tapped.firstOrNull() ?: parts.firstOrNull { !it.built && it.openIn(shows) }
    }

    /**
     * Posts the next step, unless one is posted already, nothing open is left to build or the
     * screen is gone.
     */
    private fun schedule() {
        if (closed || posted || next() == null) return
        posted = true
        body.post(step)
    }

    // Colours.

    /** Runs [paint] on this view now and again in each new look; gives the view. */
    private fun <V : View> V.painted(paint: V.() -> Unit): V {
        val view = this
        view.paint()
        painters += { view.paint() }
        return view
    }

    /** [value] as text of [type], in the ink [ink] gives in each look. */
    private fun inkText(value: CharSequence, type: Type, ink: () -> Int): TextView =
        look.text(value, type).painted { setTextColor(ink()) }

    /** A rule of the page's chrome, in the colour [ink] gives in each look. */
    private fun line(ink: () -> Int): View = View(context).painted { setBackgroundColor(ink()) }

    // The top bar and the key.

    private fun top(tabs: View): View {
        collapse = action(COLLAPSE_ALL) { update(shows.withAll(!shows.allClosed)) }
        guides = action(HIDE_GUIDES) {
            val layers = shows.layers
            update(shows.withLayers(layers.withGuides(!layers.anyGuide)))
        }
        see = action("See-through") { update(shows.copy(seeThrough = !shows.seeThrough)) }
        keyChip = action("Key") { update(shows.copy(keyFolded = !shows.keyFolded)) }
        greyChip = action(GREY_DECIDED) { update(shows.copy(greyDecided = !shows.greyDecided)) }
        themeHolder.addView(theme())
        tabsHolder.addView(tabs)
        // One flow, so the buttons wrap one by one; a gap sets the groups apart.
        val tools = Flow(context, look.dp(CHIP_GAP), look.dp(CHIP_GAP)).apply {
            addView(collapse)
            addView(look.gap(GROUP_GAP, 0))
            addView(label("Show"))
            addView(guides)
            SheetLayer.entries.forEach { layer ->
                val chip = action(layer.label) {
                    update(shows.withLayers(shows.layers.toggled(layer)))
                }
                layerChips[layer] = chip
                addView(chip)
            }
            addView(see)
            addView(look.gap(GROUP_GAP, 0))
            addView(label("Size"))
            addView(sizeHolder)
            addView(themeHolder)
            addView(keyChip)
            addView(look.gap(GROUP_GAP, 0))
            addView(greyChip)
        }
        val bar = row().apply {
            addView(tools, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(tabsHolder, LinearLayout.LayoutParams(WRAP, WRAP).apply {
                leftMargin = look.dp(GROUP_GAP)
            })
        }
        key = keyRow()
        return look.column().apply {
            addView(bar)
            addView(key, spaced(KEY_TOP))
            addView(line { look.c.line }, hairlineParams().apply {
                topMargin = look.dp(KEY_TOP)
                bottomMargin = look.dp(CHIP_GAP)
            })
        }
    }

    /** Light or Dark, the one of the page's look picked. */
    private fun theme(): View =
        look.seg(listOf("Light", "Dark"), if (look.dark) 1 else 0, enabled = true) {
            onDark(it == 1)
        }

    /** What each line and colour of the sheets marks. */
    private fun keyRow(): View = Flow(context, look.dp(KEY_GAP_X), look.dp(KEY_GAP_Y)).apply {
        KeyItem.entries.forEach { item ->
            val swatch = KeySwatch(context, item).painted {
                colours = this@IconsPage.colours
            }.apply {
                layoutParams = LinearLayout.LayoutParams(look.dp(SWATCH), look.dp(SWATCH))
            }
            val text = inkText(item.text, Type.LEDE) { look.c.muted }.apply {
                setPadding(look.dp(CHIP_GAP), 0, 0, 0)
            }
            addView(look.row(swatch, text).apply { gravity = Gravity.CENTER_VERTICAL })
        }
    }

    /** A button of the top bar; a switch shows whether it is on through [press]. */
    private fun action(words: String, onTap: () -> Unit): TextView =
        look.text(words, Type.CHIP).apply {
            maxLines = 1
            setPadding(look.dp(CHIP_X), look.dp(CHIP_Y), look.dp(CHIP_X), look.dp(CHIP_Y))
            isClickable = true
            setOnClickListener { onTap() }
        }.painted { press(this, false) }

    private fun press(chip: TextView, on: Boolean) {
        chip.background = look.round(if (on) look.c.sel else look.c.chip, Look.CHIP_RADIUS)
        chip.setTextColor(if (on) look.c.selInk else look.c.ink)
    }

    /** A group's name in the top bar, level with its buttons' words. */
    private fun label(words: String): TextView = inkText(words, Type.MONO) { look.c.muted }.apply {
        setPadding(0, look.dp(CHIP_Y + 1), look.dp(CHIP_GAP), look.dp(CHIP_Y + 1))
    }

    // Headings that fold.

    /**
     * A heading's chevron, the rule under it where it has one, and the views it folds; [add]
     * folds the views built after it too.
     */
    private inner class Fold(
        private val chevron: ImageView,
        private val rule: View?,
        content: List<View>,
    ) {
        private val content = content.toMutableList()
        private var shown: Boolean? = null

        init {
            painters += ::paint
        }

        fun open(open: Boolean) {
            if (shown == open) return
            shown = open
            chevron.rotation = if (open) 0f else CLOSED_TURN
            val visibility = visibility()
            content.forEach { it.visibility = visibility }
            rule?.apply {
                layoutParams.height = look.dp(if (open) RULE_OPEN else RULE_CLOSED)
                requestLayout()
            }
            paintRule()
        }

        /** Folds [views] too, built after the heading: they take its state. */
        fun add(vararg views: View) {
            val visibility = visibility()
            views.forEach { it.visibility = visibility }
            content.addAll(views)
        }

        /** The chevron and the rule in the page's look. */
        fun paint() {
            chevron.setImageDrawable(GlyphDrawable(Glyph.DOWN, look.c.ink))
            paintRule()
        }

        /** The rule: heavy and inked while open, a hairline while folded. */
        private fun paintRule() {
            rule?.setBackgroundColor(if (shown == false) look.c.line else look.c.ink)
        }

        private fun visibility(): Int = if (shown == false) View.GONE else View.VISIBLE
    }

    /**
     * A heading that folds: its chevron and [title] take the tap ([onTap]), [chip] follows, [end]
     * stands at the right end. Gives the row and its chevron.
     */
    private fun heading(
        title: String,
        type: Type,
        chip: View,
        end: View?,
        onTap: () -> Unit,
    ): Pair<View, ImageView> {
        val size = if (type == Type.H2) CHEVRON_BIG else CHEVRON_SMALL
        val chevron = look.glyph(Glyph.DOWN, look.c.ink, size)
        val words = inkText(title, type) { look.c.ink }.apply {
            setPadding(look.dp(8), 0, look.dp(4), 0)
        }
        val tap = look.row(chevron, words).apply {
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            setOnClickListener { onTap() }
        }
        val row = row().apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, look.dp(HEAD_PAD), 0, look.dp(HEAD_PAD))
            addView(tap)
            addView(chip, LinearLayout.LayoutParams(WRAP, WRAP).apply {
                leftMargin = look.dp(CHIP_X)
            })
            if (end != null) {
                addView(View(context), LinearLayout.LayoutParams(0, 0, 1f))
                addView(end)
            }
        }
        return row to chevron
    }

    /** The rule under a section's heading: heavy while it is open. */
    private fun rule(): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(MATCH, look.dp(RULE_OPEN))
    }

    /** A round chip of [words] in the ink [ink] gives, edged in the colour [edge] gives. */
    private fun pill(words: String, ink: () -> Int, edge: () -> Int): TextView =
        look.text(words, Type.MONO).apply {
            maxLines = 1
            setPadding(look.dp(PILL_X), look.dp(PILL_Y), look.dp(PILL_X), look.dp(PILL_Y))
        }.painted {
            setTextColor(ink())
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = look.dp(PILL_RADIUS).toFloat()
                setStroke(look.dp(1), edge())
            }
        }

    /** A chip that says whether the modifiers of a part are aligned. */
    private fun verdict(lines: List<ModifierLine>): TextView {
        val off = lines.any { it.off }
        val ink = { if (off) colours.off else colours.ok }
        return pill(ModifierAlign.summary(lines), ink, ink)
    }

    /**
     * A row whose weighted child gets the width left: measured once, as no child is aligned on
     * its baseline.
     */
    private fun row(vararg views: View): LinearLayout =
        look.row(*views).apply { isBaselineAligned = false }

    // The sections.

    private fun sections(): View = look.column().apply {
        // The solo rows are settled: hidden, the examples show each icon in a field instead.
        if (SHOW_SOLO) addView(soloSection(), LinearLayout.LayoutParams(MATCH, WRAP))
        addView(previewSection(), spaced(SECTION_GAP))
        addView(legendSection(), spaced(SECTION_GAP))
        addView(modifierSection(), spaced(SECTION_GAP))
        IconFamily.entries.forEach { addView(familySection(it), spaced(SECTION_GAP)) }
    }

    /**
     * The lap icons alone, side by side across the families, in their legend look: a row of lap
     * max and min, one of lap average (the badge alone, then with the bar), one of last lap.
     */
    private fun soloSection(): View {
        val title = inkText(SOLO_TITLE, Type.H2) { look.c.ink }
        val column = look.column().apply {
            addView(title)
            addView(rule())
        }
        SOLO_ROWS.forEach { (name, lines) ->
            val shownLines = lines.map { line -> line.filter { it.id in HeaderLegend.IDS } }
                .filter { it.isNotEmpty() }
            val shown = shownLines.flatten()
            if (shown.isEmpty()) return@forEach
            // The row's heading: its chevron and name fold it, as its Collapse chip does; its
            // Decided chip marks all its icons.
            val icons = shown.map { it.id }.distinct()
            val decided = decidedChip(icons)
            val toggle = { update(shows.copy(soloClosed = shows.soloClosed.toggle(name))) }
            val fold = pill(COLLAPSE, { look.c.ink }, { look.c.line }).apply {
                isClickable = true
                setOnClickListener { toggle() }
            }
            val chips = row(decided, look.gap(STATUS_GAP, 0), fold)
            val (head, chevron) = heading(name, Type.H3, chips, null) { toggle() }
            column.addView(head, spaced(SECTION_GAP))
            // Each line of the row on lines of its own, room between them.
            val flows = shownLines.mapIndexed { i, line ->
                val flow = Flow(context, look.dp(CARD_GAP), look.dp(CARD_ROW))
                line.forEach { entry ->
                    val id = entry.id
                    val value = kit.uses.of(id).firstOrNull()?.name ?: id.value
                    // The lap average with the bar shares its value's name: say which it is.
                    val bar = if (id.value.startsWith("ls_badge_avg_")) " · bar" else ""
                    val view = SoloIconView(context, kit.legendMarks).painted {
                        colours = this@IconsPage.colours
                        dark = look.dark
                    }.apply {
                        scale = shows.size.poc
                        layers = shows.layers
                        bind(id, value + bar + entry.suffix, entry.variant)
                    }
                    soloViews.getOrPut(id) { mutableListOf() } += view
                    flow.addView(view)
                }
                // A row of more than one line names each: top position, bottom position.
                val caption = SOLO_LINES.getOrNull(i)?.takeIf { shownLines.size > 1 }
                val block = if (caption == null) {
                    flow
                } else {
                    look.column(inkText(caption, Type.MONO) { look.c.muted }, flow)
                }
                column.addView(block, spaced(if (i == 0) KEY_TOP else SECTION_GAP))
                block
            }
            soloFolds[name] = Fold(chevron, null, flows) to fold
            soloRowViews += PreviewViews(listOf(head) + flows, decided, icons)
        }
        return column
    }

    /**
     * The legend preview ([LegendPreview]): pairs in Header in a small cell, planned by the field
     * app ([preview]) and shown at the Size's scale.
     */
    private fun previewSection(): View {
        val title = inkText(PREVIEW_TITLE, Type.H2) { look.c.ink }
        val lede = inkText(PREVIEW_LEDE, Type.LEDE) { look.c.muted }.apply {
            maxWidth = look.dp(LEDE_W)
            setPadding(0, look.dp(KEY_TOP), 0, 0)
        }
        previewBody = look.column()
        drawPreview()
        return look.column().apply {
            addView(title)
            addView(rule())
            addView(lede)
            addView(previewBody, LinearLayout.LayoutParams(MATCH, WRAP))
        }
    }

    /** The legend preview's pairs, each column 1:1, planned in [cell]. Main thread. */
    fun preview(cell: String, rows: List<PreviewRow>) {
        previewCell = cell
        previewRows = rows
        drawPreview()
    }

    /** The preview anew: per pair, its title, then each column at 1:1 and zoomed. */
    private fun drawPreview() {
        if (!::previewBody.isInitialized) return
        previewBody.removeAllViews()
        previewViews.clear()
        if (previewRows.isEmpty()) {
            previewBody.addView(look.text("Planning…", Type.LEDE), spaced(KEY_TOP))
            return
        }
        val zoom = shows.size.poc + 1
        previewBody.addView(
            look.text("Cell $previewCell · 1:1 and $zoom×", Type.MONO),
            spaced(KEY_TOP),
        )
        var group: String? = null
        var open = true
        previewRows.forEach { row ->
            // Each section opens with its heading, a chevron and a Collapse chip that fold it.
            if (row.group != group) {
                group = row.group
                val name = row.group
                open = name !in shows.previewClosed
                val toggle = {
                    update(shows.copy(previewClosed = shows.previewClosed.toggle(name)))
                }
                val chip = pill(if (open) COLLAPSE else EXPAND, { look.c.ink }, { look.c.line })
                    .apply {
                        isClickable = true
                        setOnClickListener { toggle() }
                    }
                val (head, chevron) = heading(name, Type.H2, chip, null) { toggle() }
                chevron.rotation = if (open) 0f else CLOSED_TURN
                previewBody.addView(head, spaced(SECTION_GAP))
            }
            if (!open) return@forEach
            val title = look.text(row.title, Type.H3)
            val chip = decidedChip(row.icons)
            val head = row(title, look.gap(STATUS_GAP, 0), chip)
            previewBody.addView(head, spaced(SECTION_GAP))
            val views = mutableListOf<View>(head)
            // 1:1 on a line of its own, then the zoomed copies, wrapped if they do not fit.
            listOf(1, zoom).forEach { z ->
                val flow = Flow(context, look.dp(CARD_GAP), look.dp(CARD_ROW))
                row.cells.forEach { (label, bitmap) ->
                    // 1:1 is said once above; a 1:1 cell is too narrow for more.
                    val name = if (z == 1) label else "$label · $z×"
                    val words = look.text(name, Type.MONO)
                    val gap = look.gap(0, PREVIEW_LABEL_GAP)
                    flow.addView(look.column(words, gap, shown(bitmap, z)))
                }
                previewBody.addView(flow, spaced(KEY_TOP))
                views += flow
            }
            previewViews += PreviewViews(views, chip, row.icons)
        }
        showDecided()
    }

    /** [bitmap] [zoom] times bigger, its pixels kept sharp, at its own px. */
    private fun shown(bitmap: Bitmap, zoom: Int): ImageView {
        val out = if (zoom == 1) {
            bitmap
        } else {
            val config = bitmap.config ?: Bitmap.Config.ARGB_8888
            val big = Bitmap.createBitmap(bitmap.width * zoom, bitmap.height * zoom, config)
            val matrix = Matrix().apply { setScale(zoom.toFloat(), zoom.toFloat()) }
            Canvas(big).drawBitmap(bitmap, matrix, Paint().apply { isFilterBitmap = false })
            big
        }
        out.density = Bitmap.DENSITY_NONE
        return ImageView(context).apply {
            setImageBitmap(out)
            scaleType = ImageView.ScaleType.CENTER
            layoutParams = LinearLayout.LayoutParams(out.width, out.height)
        }
    }

    /** A preview row's views, its Decided chip and its icons with a mark. */
    private class PreviewViews(val views: List<View>, val chip: TextView, val icons: List<IconId>)

    /** Whether [id] is marked as settled, by hand or by the POC's start. */
    private fun isDecided(id: IconId): Boolean = id in (shows.decided ?: startDecided)

    /** Whether every one of [icons] is settled; none is never. */
    private fun allDecided(icons: List<IconId>): Boolean =
        icons.isNotEmpty() && icons.all(::isDecided)

    /** [icons] marked settled, or open again where all of them were. */
    private fun toggleDecided(icons: List<IconId>) {
        if (icons.isEmpty()) return
        val now = shows.decided ?: startDecided
        val next = if (icons.all { it in now }) now - icons.toSet() else now + icons
        update(shows.copy(decided = next))
    }

    /** A chip that says whether [icons] are settled; a tap toggles them all. */
    private fun decidedChip(icons: List<IconId>): TextView =
        look.text("", Type.MONO).apply {
            maxLines = 1
            setPadding(look.dp(PILL_X), look.dp(PILL_Y), look.dp(PILL_X), look.dp(PILL_Y))
            isClickable = icons.isNotEmpty()
            setOnClickListener { toggleDecided(icons) }
            paintDecided(this, allDecided(icons))
        }

    /** [chip] as Decided, green, or Open, muted. */
    private fun paintDecided(chip: TextView, decided: Boolean) {
        val ink = if (decided) colours.ok else look.c.muted
        chip.text = if (decided) "✓ Decided" else "Open"
        chip.setTextColor(ink)
        chip.background = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            cornerRadius = look.dp(PILL_RADIUS).toFloat()
            setStroke(look.dp(1), ink)
        }
    }

    /** Every Decided chip as the marks say, and the settled cards and rows dimmed if asked. */
    private fun showDecided() {
        val grey = shows.greyDecided
        legendCards.forEach { (id, card) ->
            val decided = isDecided(id)
            paintDecided(card.second, decided)
            card.first.alpha = if (grey && decided) GREYED else 1f
        }
        (previewViews + soloRowViews).forEach { row ->
            val decided = allDecided(row.icons)
            paintDecided(row.chip, decided)
            row.views.forEach { it.alpha = if (grey && decided) GREYED else 1f }
        }
    }

    /** This set with [item] taken out, or put in where it is not. */
    private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item

    /** How many legend cards stand side by side at [size]. */
    private fun legendColumns(size: IconSize): Int = if (size.poc == 1) LEGEND_COLUMNS else 1

    /**
     * A proof of concept for Header ([HeaderLegend]): every icon with a mark, today and with its
     * marks in a legend column, family by family. Its heading folds it.
     */
    private fun legendSection(): View {
        val rule = rule()
        val lede = inkText(LEGEND_LEDE, Type.LEDE) { look.c.muted }.apply {
            maxWidth = look.dp(LEDE_W)
            setPadding(0, look.dp(KEY_TOP), 0, 0)
        }
        val body = look.column()
        val chip = pill("${HeaderLegend.IDS.size} icons", { look.c.muted }, { look.c.line })
        lateinit var fold: Fold
        val (head, chevron) = heading(LEGEND_TITLE, Type.H2, chip, null) {
            legendOpen = !legendOpen
            fold.open(legendOpen)
        }
        fold = Fold(chevron, rule, listOf(lede, body))
        fold.open(legendOpen)
        // Each card draws its legend icons once they are built, off the main thread.
        val shown = HeaderLegend.IDS.toSet()
        val families = LEGEND_FIRST + (IconFamily.entries - LEGEND_FIRST.toSet())
        val order = families.flatMap { family -> family.ids.filter { it in shown } }
        HeaderLegend.exportTo = java.io.File(context.filesDir, EXPORT_FILE)
        HeaderLegend.warm(order) { id ->
            body.post {
                if (!closed) {
                    legendViews[id]?.invalidate()
                    soloViews[id]?.forEach { it.requestLayout() }
                    // Every solo icon: a family line or the groups' edges may be new.
                    soloViews.values.forEach { views -> views.forEach { it.invalidate() } }
                }
            }
        }
        families.forEach { family ->
            val ids = family.ids.filter { it in shown }
            if (ids.isEmpty()) return@forEach
            // A Collapse chip after the family's name folds it, as its chevron does.
            val toggle = { update(shows.copy(legendClosed = shows.legendClosed.toggle(family))) }
            val chip = pill(COLLAPSE, { look.c.ink }, { look.c.line }).apply {
                isClickable = true
                setOnClickListener { toggle() }
            }
            val (head, chevron) = heading(family.title, Type.H3, chip, null) { toggle() }
            val grid = ColumnGrid(context, look.dp(CARD_GAP), look.dp(CARD_GAP))
            grid.columns = legendColumns(shows.size)
            legendGrids.add(grid)
            ids.forEach { grid.addView(legendCard(it)) }
            // The POC's own heart-rate zone icon, which today's tables do not have.
            if (family == IconFamily.HEART_RATE) grid.addView(zoneCard())
            legendFolds[family] = Fold(chevron, null, listOf(grid)) to chip
            body.addView(head, spaced(SECTION_GAP))
            body.addView(grid, spaced(KEY_TOP))
        }
        return look.column().apply {
            addView(head)
            addView(rule)
            addView(lede)
            addView(body)
        }
    }

    private fun legendCard(id: IconId): View {
        val number = IconFamilies.number(id)
        // Every value that draws the icon: one drawing can stand for more than one value.
        val names = kit.uses.of(id).joinToString(" / ") { it.name }.ifEmpty { id.value }
        val name = inkText("$number $names", Type.LABEL) { look.c.ink }.apply {
            typeface = sansBold
        }
        val chip = decidedChip(listOf(id)).painted { paintDecided(this, isDecided(id)) }
        val view = LegendPocView(context, kit.legendMarks).painted {
            colours = this@IconsPage.colours
            dark = look.dark
        }.apply {
            scale = shows.size.poc
            bind(id)
        }
        legendViews[id] = view
        return card().apply {
            contentDescription = "$number $names: the modifiers as a legend column"
            addView(row(name, look.gap(STATUS_GAP, 0), chip))
            addView(view, spaced(CARD_ROW))
            legendCards[id] = this to chip
        }
    }

    /**
     * The heart-rate zone's own icon ([ZoneProbe]): today's plain heart beside the heart with
     * the zone bars, with its Decided chip.
     */
    private fun zoneCard(): View {
        val name = inkText(ZONE_TITLE, Type.LABEL) { look.c.ink }.apply { typeface = sansBold }
        val id = ZoneProbe.HEART
        val chip = decidedChip(listOf(id)).painted { paintDecided(this, isDecided(id)) }
        val view = LegendPocView(context, kit.legendMarks).painted {
            colours = this@IconsPage.colours
            dark = look.dark
        }.apply {
            scale = shows.size.poc
            bindFixed(IconIds.HR_HEART, listOf(ZONE_LABEL to id))
        }
        legendViews[id] = view
        return card().apply {
            contentDescription = "$ZONE_TITLE: the heart with the zone bars"
            addView(row(name, look.gap(STATUS_GAP, 0), chip))
            addView(view, spaced(CARD_ROW))
            legendCards[id] = this to chip
        }
    }

    /** How all modifier icons align: the top corner, then the bottom one. */
    private fun modifierSection(): View {
        val lines = kit.modifiers
        val (head, chevron) = heading(ModifierAlign.TITLE, Type.H2, verdict(lines), null) {
            update(shows.copy(modifiersClosed = !shows.modifiersClosed))
        }
        val rule = rule()
        val lede = inkText(modifierLede(), Type.LEDE) { look.c.muted }.apply {
            maxWidth = look.dp(LEDE_W)
            setPadding(0, look.dp(KEY_TOP), 0, 0)
        }
        val places = ModifierPlace.entries.map { place ->
            corner(place, lines.filter { it.row.place == place })
        }
        modifiers = Fold(chevron, rule, listOf(lede) + places)
        return look.column().apply {
            addView(head)
            addView(rule)
            addView(lede)
            places.forEach { addView(it, LinearLayout.LayoutParams(MATCH, WRAP)) }
        }
    }

    private fun modifierLede(): String {
        val right = IconNumbers.fmt(ModifierAlign.CORNER_RIGHT)
        val top = IconNumbers.fmt(ModifierAlign.corner(ModifierPlace.TOP))
        val bottom = IconNumbers.fmt(ModifierAlign.corner(ModifierPlace.BOTTOM))
        return "Every modifier once, against the one outer corner: $right across, $top at the " +
            "top and $bottom at the bottom, 1 past the box, on the grey border. Green edges are " +
            "on it, orange ones are not, violet ones keep a place of their own on purpose."
    }

    /**
     * The modifiers of [place]: its heading, then, built once it is open, its table, the corner
     * close up, and a card per modifier.
     */
    private fun corner(place: ModifierPlace, lines: List<ModifierLine>): View {
        val (head, chevron) = heading(ModifierAlign.title(place), Type.H3, verdict(lines), null) {
            update(shows.copy(cornersClosed = shows.cornersClosed.flip(place)))
        }
        val fold = Fold(chevron, null, emptyList())
        corners[place] = fold
        val left = look.column(head)
        val row = row().apply {
            addView(left, LinearLayout.LayoutParams(look.dp(TABLE_W), WRAP))
        }
        val section = look.column().apply {
            addView(line { look.c.line }, hairlineParams().apply { topMargin = look.dp(KEY_TOP) })
            addView(row, spaced(KEY_TOP))
        }
        parts += object : Part() {
            override fun openIn(v: IconsView): Boolean =
                !v.modifiersClosed && place !in v.cornersClosed

            override fun make() {
                val table = modifierTable(place, lines)
                val close = closeUp(place, lines)
                // The cards in the families' grid: as many columns, as wide, as far apart.
                val grid = ColumnGrid(context, look.dp(CARD_GAP), look.dp(CARD_GAP))
                grid.columns = shows.size.columns
                grids += grid
                lines.forEach { grid.addView(modifierCard(it)) }
                fold.add(table, close, grid)
                left.addView(table)
                row.addView(close, LinearLayout.LayoutParams(look.dp(CORNER_W), WRAP).apply {
                    leftMargin = look.dp(COLUMN_GAP)
                })
                section.addView(grid, spaced(KEY_TOP))
            }
        }
        return section
    }

    /** Each modifier's width, right edge and outer edge, the edges in their verdict's colour. */
    private fun modifierTable(place: ModifierPlace, lines: List<ModifierLine>): View {
        val table = look.column().apply { setPadding(0, look.dp(4), 0, 0) }
        val muted = { look.c.muted }
        table.addView(
            row(
                tableCell("", 0, Gravity.START, ink = muted),
                tableCell(ModifierAlign.WIDE_HEADING, WIDE_W, Gravity.END, ink = muted),
                tableCell(ModifierAlign.RIGHT_HEADING, WIDE_W, Gravity.END, ink = muted),
                tableCell(ModifierAlign.edgeHeading(place), EDGE_W, Gravity.END, ink = muted),
            ),
        )
        lines.forEach { line ->
            table.addView(
                row(
                    tableCell(line.label, 0, Gravity.START, monoBold) { look.c.ink },
                    tableCell(IconNumbers.fmt(line.wide), WIDE_W, Gravity.END, ink = muted),
                    tableCell(IconNumbers.fmt(line.right), WIDE_W, Gravity.END) {
                        ink(line.rightAlign)
                    },
                    tableCell(IconNumbers.fmt(line.edge), EDGE_W, Gravity.END) {
                        ink(line.edgeAlign)
                    },
                ),
            )
        }
        return table
    }

    /**
     * A cell of the modifier table, [width] dp wide, or the rest of the row for 0, in [face] where
     * one is given and in the ink [ink] gives.
     */
    private fun tableCell(
        words: String,
        width: Int,
        gravity: Int,
        face: Typeface? = null,
        ink: () -> Int,
    ): TextView = inkText(words, Type.MONO, ink).apply {
        this.gravity = gravity
        face?.let { typeface = it }
        setPadding(0, look.dp(TABLE_Y), 0, look.dp(TABLE_Y))
        layoutParams = if (width == 0) {
            LinearLayout.LayoutParams(0, WRAP, 1f)
        } else {
            LinearLayout.LayoutParams(look.dp(width), WRAP)
        }
    }

    private fun ink(align: EdgeAlign): Int = when (align) {
        EdgeAlign.OK -> colours.ok
        EdgeAlign.OFF -> colours.off
        EdgeAlign.OWN -> colours.own
    }

    /** The marks of [place]'s modifiers on one box, the corner close up, and their tones. */
    private fun closeUp(place: ModifierPlace, lines: List<ModifierLine>): View {
        val drawn = lines.mapNotNull { line -> line.mark?.let { line to it } }
        val overlay = OverlayView(context, kit.art, kit.outline).painted {
            colours = this@IconsPage.colours
        }.apply {
            layers = shows.layers
            showCorner(place, drawn.map { it.second })
        }
        overlays += overlay
        val legend = Flow(context, look.dp(LEGEND_GAP_X), look.dp(LEGEND_GAP_Y))
        drawn.forEachIndexed { i, (line, _) -> legend.addView(toned(i, line.label)) }
        val title = inkText(OVERLAY, Type.LABEL) { look.c.ink }.apply { typeface = sansBold }
        return look.column().painted {
            background = look.round(look.c.surface, Look.CARD_RADIUS)
        }.apply {
            val pad = look.dp(CLOSE_PAD)
            setPadding(pad, pad, pad, pad)
            addView(overlay, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(title, spaced(CHIP_GAP))
            addView(inkText(CORNER_NOTE, Type.MONO) { look.c.muted }, spaced(2))
            addView(legend, spaced(CHIP_GAP))
        }
    }

    /** A square in the [index]th tone and its [words]. */
    private fun toned(index: Int, words: String): View = look.row(
        View(context).painted { background = look.round(colours.tone(index), 2f) }.apply {
            layoutParams = LinearLayout.LayoutParams(look.dp(TONE), look.dp(TONE))
        },
        inkText(words, Type.MONO) { look.c.muted }.apply { setPadding(look.dp(4), 0, 0, 0) },
    ).apply { gravity = Gravity.CENTER_VERTICAL }

    /**
     * A modifier on its example icon: the sheet with that mark alone and the squares, its small
     * copies, the modifier's name and the example's number and value.
     */
    private fun modifierCard(line: ModifierLine): View {
        val id = line.row.example
        val anatomy = kit.anatomies.of(id)?.let {
            it.copy(marks = listOfNotNull(line.mark), gaps = emptyList())
        }
        val sheet = sheet(alone(shows.layers)).apply {
            bind(id, anatomy, plain = null) { mark, edge -> modifierFit(line, mark, edge) }
        }
        modifierSheets += sheet
        val name = inkText(line.label, Type.LABEL) { look.c.ink }.apply { typeface = sansBold }
        val number = IconFamilies.number(id)
        val value = inkText("$number ${line.value}", Type.MONO) { look.c.muted }
        return card().apply {
            contentDescription = "${line.label}: $number ${line.value}"
            addView(sheet, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(smallCopies(id), spaced(CARD_ROW))
            addView(name, spaced(CARD_ROW))
            addView(value, spaced(2))
        }
    }

    /** A sheet in the page's colours and switches, drawing the layers [drawn]. */
    private fun sheet(drawn: SheetLayers): IconSheetView =
        IconSheetView(context, kit.art, kit.marks, kit.outline).painted {
            colours = this@IconsPage.colours
        }.apply {
            layers = drawn
            seeThrough = shows.seeThrough
        }

    /**
     * A modifier's edges: the right one and the outer one against the corner, the other two
     * against the same mark on every icon.
     */
    private fun modifierFit(
        line: ModifierLine,
        mark: MarkBox,
        edge: IconSheetView.Edge,
    ): IconSheetView.Fit {
        val outer = when (line.row.place) {
            ModifierPlace.TOP -> IconSheetView.Edge.TOP
            ModifierPlace.BOTTOM -> IconSheetView.Edge.BOTTOM
        }
        return when (edge) {
            IconSheetView.Edge.RIGHT -> fitOf(line.rightAlign)
            outer -> fitOf(line.edgeAlign)
            else -> fit(mark, edge)
        }
    }

    /** How an edge of a mark stands against the same edge of its kind on every icon. */
    private fun fit(mark: MarkBox, edge: IconSheetView.Edge): IconSheetView.Fit {
        val side = when (edge) {
            IconSheetView.Edge.LEFT -> UnitEdge.LEFT
            IconSheetView.Edge.TOP -> UnitEdge.TOP
            IconSheetView.Edge.RIGHT -> UnitEdge.RIGHT
            IconSheetView.Edge.BOTTOM -> UnitEdge.BOTTOM
        }
        return fitOf(kit.alignment.of(mark, side))
    }

    private fun fitOf(align: EdgeAlign): IconSheetView.Fit = when (align) {
        EdgeAlign.OK -> IconSheetView.Fit.ALIGNED
        EdgeAlign.OFF -> IconSheetView.Fit.OFF
        EdgeAlign.OWN -> IconSheetView.Fit.OWN
    }

    /**
     * A family: its heading, then, built once it is open, All on one box where it has one and a
     * card per icon.
     */
    private fun familySection(family: IconFamily): View {
        val group = kit.anatomies.overlaps.firstOrNull { it.family == family.overlap }
        val panel = group?.let { OverlapPanel(it) }?.also { panels += it }
        val chip = pill("${family.ids.size} icons", { look.c.muted }, { look.c.line })
        val (head, chevron) = heading(family.title, Type.H2, chip, panel?.toggle) {
            update(shows.copy(closed = shows.closed.flip(family)))
        }
        val rule = rule()
        val fold = Fold(chevron, rule, emptyList())
        families[family] = fold
        val section = look.column().apply {
            addView(head)
            addView(rule)
        }
        parts += object : Part() {
            override fun openIn(v: IconsView): Boolean = family !in v.closed

            override fun make() {
                // The panel stands in a frame of its own, so a closed panel leaves no gap.
                val host = FrameLayout(context)
                panel?.let {
                    host.addView(it.build(), FrameLayout.LayoutParams(MATCH, WRAP).apply {
                        topMargin = look.dp(KEY_TOP)
                    })
                }
                val grid = ColumnGrid(context, look.dp(CARD_GAP), look.dp(CARD_GAP))
                grid.columns = shows.size.columns
                grids += grid
                family.ids.forEach { grid.addView(card(it)) }
                fold.add(host, grid)
                section.addView(host, LinearLayout.LayoutParams(MATCH, WRAP))
                section.addView(grid, spaced(KEY_TOP))
            }
        }
        return section
    }

    /**
     * An icon's card: its number and the values that draw it, its sheet, its small copies, its
     * pixels, and the gaps between its parts.
     */
    private fun card(id: IconId): View {
        val number = IconFamilies.number(id)
        val anatomy = kit.anatomies.of(id)
        val sheet = sheet(shows.layers).apply {
            bind(id, anatomy, PlainTwin.of(id), this@IconsPage::fit)
        }
        sheets += sheet
        val pixel = PixelView(context, kit.rasters).painted { dark = look.dark }.apply {
            zoom = shows.size.zoom
            visibility = shownIf(SheetLayer.PIXELS)
            bind(id)
        }
        pixels += pixel
        val caption = look.text("", Type.BODY).painted {
            setTextColor(look.c.ink)
            text = captionText(id, number)
        }
        return card().apply {
            contentDescription = "$number ${kit.uses.text(id)}"
            addView(caption)
            addView(sheet, spaced(CARD_ROW))
            addView(smallCopies(id), spaced(CARD_ROW))
            addView(pixel, spaced(CARD_ROW))
            gaps(anatomy)?.let { addView(it, spaced(CARD_ROW)) }
        }
    }

    private fun card(): LinearLayout = look.column().painted {
        background = look.round(look.c.surface, Look.CARD_RADIUS, look.c.line, CARD_EDGE)
    }.apply {
        setPadding(look.dp(CARD_X), look.dp(CARD_TOP), look.dp(CARD_X), look.dp(CARD_X))
    }

    private fun smallCopies(id: IconId): View =
        SmallCopiesView(context, kit.rasters).painted { dark = look.dark }.also {
            it.visibility = shownIf(SheetLayer.SMALL)
            it.bind(id)
            smalls += it
        }

    /**
     * The running number, then each value that draws the icon with the places it is drawn in;
     * a value of no catalogue entry in muted ink. Each name and each tag wraps whole.
     */
    private fun captionText(id: IconId, number: Int): CharSequence {
        val text = SpannableStringBuilder()
        text.add(number.toString(), monoBold, CAPTION_NUMBER, look.c.muted)
        kit.uses.of(id).forEach { use ->
            text.append(CAPTION_GAP)
            val ink = if (use.inCatalogue) look.c.ink else look.c.muted
            text.add(whole(use.name), sansBold, CAPTION_NAME, ink)
            if (use.tag.isNotEmpty()) {
                text.append(CAPTION_GAP)
                text.add(whole(use.tag), sans, CAPTION_TAG, look.c.muted)
            }
        }
        return text
    }

    /** The gaps between the icon's parts, each value set apart; `null` for an icon without. */
    private fun gaps(anatomy: IconAnatomy?): TextView? {
        val lines = IconNumbers.gapLines(anatomy?.gaps.orEmpty())
        if (lines.isEmpty()) return null
        return look.text("", Type.MONO).painted {
            setTextColor(look.c.muted)
            text = gapText(lines)
        }
    }

    private fun gapText(lines: List<GapLine>): CharSequence {
        val text = SpannableStringBuilder()
        lines.forEachIndexed { i, line ->
            if (i > 0) text.append('\n')
            text.append(line.name).append(' ')
            text.add(line.value, monoBold, null, look.c.ink)
            text.append(line.rest)
        }
        return text
    }

    private fun SpannableStringBuilder.add(words: String, face: Typeface, size: Float?, ink: Int) {
        val start = length
        append(words)
        val end = length
        setSpan(FaceSpan(face), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        setSpan(ForegroundColorSpan(ink), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        size?.let {
            setSpan(AbsoluteSizeSpan(look.dp(it)), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun whole(words: String): String = words.replace(' ', NO_BREAK)

    private fun spaced(top: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = look.dp(top) }

    /** A rule of the edges table, which is built anew in each look. */
    private fun hairline(argb: Int): View = View(context).apply { setBackgroundColor(argb) }

    private fun hairlineParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(MATCH, look.dp(1))

    // All on one box.

    /**
     * All on one box for a family: its icons drawn over each other, a chip each to leave one out,
     * and the table of where each part's edges are. [toggle] opens and closes it; [build] makes
     * the panel, with the family's cards.
     */
    private inner class OverlapPanel(private val group: OverlapGroup) {
        val toggle: TextView = action(OVERLAY) {
            update(shows.copy(overlaysClosed = shows.overlaysClosed.flip(group.family)))
        }
        private val table = FrameLayout(context)
        private val side = look.column()
        private var overlay: OverlayView? = null
        private var chips: List<OverlapChip> = emptyList()
        private var view: View? = null

        /** Makes the panel in the page's switches and gives it. */
        fun build(): View {
            val overlay = OverlayView(context, kit.art, kit.outline).painted {
                colours = this@IconsPage.colours
            }.apply {
                layers = shows.layers
                showFamily(group.icons.map { it.id })
            }
            overlays += overlay
            this.overlay = overlay
            chips = group.icons.mapIndexed { i, icon -> OverlapChip(i, icon.id) }
            val legend = Flow(context, look.dp(CHIP_GAP), look.dp(CHIP_GAP))
            chips.forEach { legend.addView(it.view) }
            side.addView(overlay, LinearLayout.LayoutParams(MATCH, WRAP))
            side.addView(legend, spaced(CARD_ROW))
            val view = row().painted {
                background = look.round(look.c.surface, Look.CARD_RADIUS, look.c.line, CARD_EDGE)
            }.apply {
                setPadding(look.dp(CARD_X), look.dp(CARD_X), look.dp(CARD_X), look.dp(CARD_X))
                addView(side, LinearLayout.LayoutParams(look.dp(shows.size.overlay), WRAP))
                addView(table, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                    leftMargin = look.dp(COLUMN_GAP)
                })
            }
            this.view = view
            show(shows)
            return view
        }

        /** Shows [v]: the toggle always; the panel, its chips and its table once it is made. */
        fun show(v: IconsView) {
            val open = group.family !in v.overlaysClosed
            press(toggle, open)
            val view = view ?: return
            val overlay = overlay ?: return
            view.visibility = if (open) View.VISIBLE else View.GONE
            val hidden = group.icons.indices.filterTo(HashSet()) {
                group.icons[it].id in v.overlayHidden
            }
            overlay.hidden = hidden
            chips.forEachIndexed { i, chip -> chip.press(i !in hidden) }
            table.removeAllViews()
            table.addView(edges(group.icons.withIndex().filter { it.index !in hidden }))
        }

        fun size(size: IconSize) {
            if (view == null) return
            side.layoutParams.width = look.dp(size.overlay)
            side.requestLayout()
        }
    }

    /** The chip of the [index]th icon of All on one box: its tone, number and name. */
    private inner class OverlapChip(index: Int, private val icon: IconId) {
        private val tone = View(context).painted {
            background = look.round(colours.tone(index), 3f)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(look.dp(TONE_CHIP), look.dp(TONE_CHIP))
        }
        private val words = look.text(
            "${IconFamilies.number(icon)} ${kit.uses.name(icon)}",
            Type.MONO,
        ).apply { setPadding(look.dp(7), 0, 0, 0) }
        val view: View = look.row(tone, words).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(look.dp(PILL_X), look.dp(PILL_Y + 1), look.dp(PILL_X), look.dp(PILL_Y + 1))
            isClickable = true
            setOnClickListener {
                update(shows.copy(overlayHidden = shows.overlayHidden.flip(icon)))
            }
        }

        fun press(on: Boolean) {
            val edge = if (on) look.c.ink else look.c.line
            view.background = look.round(look.c.surface, Look.CHIP_RADIUS, edge)
            words.setTextColor(if (on) look.c.ink else look.c.muted)
            tone.alpha = if (on) 1f else LEFT_OUT
        }
    }

    /**
     * Where each part's edges are on the icons [shown], by their index in the family. Built anew
     * with each switch of the panel and each look, so it takes the look's colours as they are.
     */
    private fun edges(shown: List<IndexedValue<OverlapIcon>>): View {
        val table = look.column()
        table.addView(look.text(OverlapEdges.CAPTION, Type.LABEL).apply {
            setPadding(0, 0, 0, look.dp(6))
        })
        val heading = look.row().apply {
            addView(edgeCell(OverlapEdges.PART_HEADING, PART_W, Gravity.START, look.c.ink, true))
            shown.forEach { (index, icon) ->
                val number = edgeCell(
                    IconFamilies.number(icon.id).toString(), 0, Gravity.END, look.c.ink, true,
                ).apply { setPadding(look.dp(4), look.dp(TABLE_Y), 0, look.dp(TABLE_Y)) }
                val tone = View(context).apply {
                    background = look.round(colours.tone(index), 2f)
                    layoutParams = LinearLayout.LayoutParams(look.dp(TONE), look.dp(TONE))
                }
                addView(
                    look.row(tone, number).apply {
                        gravity = Gravity.CENTER_VERTICAL or Gravity.END
                        setPadding(0, 0, look.dp(CELL_X), 0)
                    },
                    LinearLayout.LayoutParams(look.dp(VALUE_W), WRAP),
                )
            }
            addView(edgeCell(OverlapEdges.AGREE_HEADING, AGREE_W, Gravity.END, look.c.ink, true))
        }
        table.addView(heading)
        OverlapEdges.rows(shown.map { it.value }).forEach { row ->
            table.addView(hairline(if (row.first) look.c.line else look.c.chip), hairlineParams())
            table.addView(edgeRow(row))
        }
        return table
    }

    private fun edgeRow(row: EdgeRow): View {
        val name = SpannableStringBuilder()
        if (row.first) {
            name.add(row.part.title, monoBold, null, look.c.ink)
            name.append(' ')
        }
        name.append(row.edge)
        val agree = when (row.agree) {
            Agree.NONE -> look.c.muted
            Agree.SAME -> colours.ok
            Agree.PLACES -> colours.off
        }
        return look.row().apply {
            addView(edgeCell(name, PART_W, Gravity.START, look.c.muted))
            row.values.forEachIndexed { i, v ->
                val ink = if (row.strays[i]) colours.off else look.c.ink
                addView(edgeCell(v?.let(IconNumbers::fmt).orEmpty(), VALUE_W, Gravity.END, ink))
            }
            addView(edgeCell(row.agreeText, AGREE_W, Gravity.END, agree, row.agree == Agree.PLACES))
        }
    }

    /** A cell of the edges table, [width] dp wide (as wide as its words for 0). */
    private fun edgeCell(
        words: CharSequence,
        width: Int,
        gravity: Int,
        ink: Int,
        heavy: Boolean = false,
    ): TextView = look.text(words, Type.MONO, ink).apply {
        this.gravity = gravity
        maxLines = 1
        if (heavy) typeface = monoBold
        setPadding(look.dp(CELL_X), look.dp(TABLE_Y), look.dp(CELL_X), look.dp(TABLE_Y))
        layoutParams = LinearLayout.LayoutParams(if (width == 0) WRAP else look.dp(width), WRAP)
    }

    companion object {
        const val COLLAPSE_ALL = "Collapse all"
        const val EXPAND_ALL = "Expand all"
        const val HIDE_GUIDES = "Hide all guides"
        const val SHOW_GUIDES = "Show all guides"
        const val OVERLAY = "All on one box"
        const val CORNER_NOTE = "the corner close up\ngreen: the shared edges"
        const val LEGEND_TITLE = "Modifiers as a legend column · Header POC"
        const val LEGEND_LEDE = "A proof of concept, nothing in the engine changed: every " +
            "modifier stands on one line just past the box, in the order it stood from top to " +
            "bottom: the average bar standing, 15 tall with a tip at both ends, max, min, " +
            "sunrise and sunset as one arrow with one tip, 13 tall, the last lap's check, the " +
            "target, the lap badge and the number. Where a mark comes " +
            "within 2.5 units of the shape, one straight upright cut takes that side of the " +
            "shape away. The icon takes a wider box, not a bigger square. A starts the column " +
            "on the box's top line, B centres it on the shape. Speed's lap icons have B alone, " +
            "the gauge whole: the column moves right until no mark cuts it; lap average speed " +
            "(the badge alone) and last lap speed put the badge where lap max speed has it, the " +
            "check keeping its own place. " +
            "Some icons' column follows their own shape, 2.5 units clear of it, not the shared " +
            "line: Sun, Speed and Power max and min, target power and lap power (A starts on " +
            "the shape's top, B ends on its bottom; lap power keeps one line for both), the " +
            "average bar alone in Speed, Power, Heart rate and Cadence (B, centred, whole), " +
            "and Heart rate's max and min (on the shape's top or bottom, as the mark stands " +
            "today). Cadence max and min: A on the crank's top, B on its bottom, on the shared " +
            "line, the ring cut straight only beside the arrow. On the Fields page: Header, " +
            "Style › Modifiers (POC)."
        private const val LEGEND_COLUMNS = 2
        /** Where the legend icons are written once built ([HeaderLegend.exportTo]). */
        private const val EXPORT_FILE = "header-legend-icons.json"

        /** The solo rows of each legend icon alone: settled, so hidden. */
        private const val SHOW_SOLO = false
        const val PREVIEW_TITLE = "Every legend icon in a field · Header (POC)"
        const val PREVIEW_LEDE = "Every value that draws a legend icon, as the second value " +
            "after Speed (Heart rate after a Speed value), under the name and above it; a lap " +
            "average twice, the lap average bar off and on. Grouped as the icons were settled. " +
            "The pair in " +
            "today's Baseline first (today's Header leaves with the POC), then in Header in the " +
            "smallest half-width cell, each legend variant that draws something of its own, as " +
            "the engine places them. Tap a row's chip to mark its icons Decided; Grey decided " +
            "dims what is settled. Each at 1:1 (Karoo pixels) and zoomed; Size zooms it."
        private const val PREVIEW_LABEL_GAP = 4
        private const val STATUS_GAP = 10
        private const val GREY_DECIDED = "Grey decided"
        private const val COLLAPSE = "Collapse"
        const val SOLO_TITLE = "Lap icons alone · legend POC"

        /** One icon of a solo row, in [variant] or its own, [suffix] after its value's name. */
        private class SoloEntry(
            val id: IconId,
            val variant: HeaderLegend.Variant? = null,
            val suffix: String = "",
        )

        private fun solo(ids: List<IconId>) = listOf(ids.map { SoloEntry(it) })

        /** The names of a solo row's lines, where it has two. */
        private val SOLO_LINES = listOf("Top position", "Bottom position")

        /** Max and min and the time to sunrise and sunset: top position only, as in Header. */
        private val MAX_MIN_TIME: List<List<SoloEntry>> = listOf(
            listOf(
                IconIds.SP_TR_MAX_SPEED, IconIds.SP_TR_MIN_SPEED, IconIds.SP_TR_MAX_HEART,
                IconIds.SP_TR_MIN_HEART, IconIds.SP_TRC_MAX_BOLT, IconIds.SP_TRC_MIN_BOLT,
                IconIds.SP_TRK_MAX_CADENCE, IconIds.SP_TRK_MIN_CADENCE, IconIds.NV_TSR_ARR_TR,
                IconIds.NV_TSUN_ARR_TR,
            ).map { SoloEntry(it, HeaderLegend.Variant.TOP) },
        )

        /**
         * The solo rows, each by family: max and min and the time to sunrise and sunset, top
         * position; lap max and min; lap average with the bar; the
         * average bar alone; lap average without the bar; last lap; the other lap icons.
         */
        private val SOLO_ROWS: List<kotlin.Pair<String, List<List<SoloEntry>>>> = listOf(
            "Max and min, time" to MAX_MIN_TIME,
            "Lap max and min" to solo(
                listOf(
                    IconIds.LS_BADGE_MAX_SPEED, IconIds.LS_TOP_MAX_HEART,
                    IconIds.LS_BADGE_MAX_BOLT, IconIds.LS_TOP_MAX_CADENCE,
                    IconIds.LS_BADGE_MAX_ELEV, IconIds.LS_BADGE_MIN_ELEV,
                ),
            ),
            "Lap average, with the bar" to solo(
                listOf(
                    IconIds.LS_BADGE_AVG_SPEED, IconIds.LS_BADGE_AVG_HEART,
                    IconIds.LS_BADGE_AVG_BOLT, IconIds.LS_BADGE_AVG_CADENCE,
                    IconIds.LS_BADGE_AVG_ELEV,
                ),
            ),
            "Average" to solo(
                listOf(
                    IconIds.AC_AVG_TIPS_SPEED, IconIds.AC_AVG_TIPS_HEART, IconIds.AC_AVG_TIPS_BOLT,
                    IconIds.AC_AVG_TIPS_CADENCE,
                ),
            ),
            "Lap average, no bar" to solo(
                listOf(
                    IconIds.LS_BADGE_SPEED, IconIds.LS_BADGE_HEART, IconIds.LS_BADGE_BOLT,
                    IconIds.LS_BADGE_CADENCE, IconIds.LS_BADGE_ELEV, IconIds.LS_BADGE_VAM,
                ),
            ),
            "Last lap" to solo(
                listOf(
                    IconIds.LS_PAST_CHECK_SPEED, IconIds.LS_PAST_CHECK_HEART,
                    IconIds.LS_PAST_CHECK_BOLT, IconIds.LS_LAST_CADENCE,
                    IconIds.LS_PAST_CHECK_TIMER,
                    IconIds.LS_LAST_ASCENT, IconIds.LS_LAST_DESCENT, IconIds.LS_LAST_DISTANCE,
                    IconIds.LS_LAST_WKG_WEIGHT,
                ),
            ),
            "Other lap icons" to solo(
                listOf(
                    IconIds.LS_NOTCH_TIMER, IconIds.LS_BADGE_DISTANCE, IconIds.LS_BADGE_ASCENT,
                    IconIds.LS_BADGE_DESCENT, IconIds.LS_NO_HASH, IconIds.LS_WKG_WEIGHT,
                ),
            ),
        )
        private const val ZONE_TITLE = "HR ZONE · POC icon"
        private const val ZONE_LABEL = "B · zone bars"
        private const val EXPAND = "Expand"

        /** How much of a settled card or row shows while Grey decided is on. */
        private const val GREYED = 0.3f

        /** The legend section's first families, the rest after them in their usual order. */
        private val LEGEND_FIRST = listOf(IconFamily.SPEED, IconFamily.SUN, IconFamily.HEART_RATE)

        /** The layers a modifier's card draws: its squares, its mark's edges and numbers. */
        val MODIFIER_LAYERS: SheetLayers = SheetLayers.of(
            listOf(
                SheetLayer.GRID,
                SheetLayer.BOX,
                SheetLayer.ROOM,
                SheetLayer.CENTRE,
                SheetLayer.MARK_EDGES,
                SheetLayer.NUMBERS,
            ),
        )

        private const val REGULAR = 400
        private const val SEMIBOLD = 600
        private const val NO_BREAK = ' '
        private const val CAPTION_GAP = "  "

        // Text sizes of a card's caption, in dp: its number, a value's name, its tag.
        private const val CAPTION_NUMBER = 14f
        private const val CAPTION_NAME = 16f
        private const val CAPTION_TAG = 14f

        /** A folded heading's chevron, turned to point at its words. */
        private const val CLOSED_TURN = -90f

        /** An icon left out of All on one box: its tone faint. */
        private const val LEFT_OUT = 0.3f

        // Sizes in dp.
        private const val CHIP_GAP = 6
        private const val GROUP_GAP = 18
        private const val CHIP_X = 12
        private const val CHIP_Y = 7
        private const val KEY_GAP_X = 20
        private const val KEY_GAP_Y = 8
        private const val KEY_TOP = 12
        private const val SWATCH = 22
        private const val SECTION_GAP = 20
        private const val HEAD_PAD = 8
        private const val CHEVRON_BIG = 16
        private const val CHEVRON_SMALL = 14
        private const val RULE_OPEN = 2
        private const val RULE_CLOSED = 1
        private const val PILL_X = 9
        private const val PILL_Y = 5
        private const val PILL_RADIUS = 99
        private const val LEDE_W = 760
        private const val TABLE_W = 224
        private const val CORNER_W = 240
        private const val COLUMN_GAP = 22
        private const val WIDE_W = 40
        private const val EDGE_W = 54
        private const val TABLE_Y = 2
        private const val CLOSE_PAD = 8
        private const val LEGEND_GAP_X = 9
        private const val LEGEND_GAP_Y = 3
        private const val TONE = 9
        private const val TONE_CHIP = 11
        private const val CARD_GAP = 18
        private const val CARD_ROW = 10
        private const val CARD_X = 12
        private const val CARD_TOP = 10
        private const val CARD_EDGE = 2f
        private const val PART_W = 184
        private const val VALUE_W = 58
        private const val AGREE_W = 96
        private const val CELL_X = 9
    }
}
