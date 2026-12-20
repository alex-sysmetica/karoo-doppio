package com.alex.karoo.doppio.app.debug.fieldapp

import android.content.Context
import android.graphics.Color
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
 * The field app's Icons page: every value icon of the base set large with its guides, family by
 * family ([IconMark] over the generated paths), after a section on how the modifiers align. A
 * field draws an icon with a mark from its style's own legend instead (KE-141, KE-145); the page
 * moves to those with KE-142. It takes the whole width and has no title: its [header] is the top
 * bar, which carries the page tabs ([tabs]), and the key; its [body] goes in the page's scroller.
 *
 * - The top bar: Collapse all, the layers ([SheetLayer]) with Hide all guides, See-through,
 *   Size, Light or Dark, Key, and the tabs.
 * - How all modifier icons align: each modifier once on its example icon, against the corner it
 *   shares with the others of its place, the top ones then the bottom ones: a table, the corner
 *   close up ([OverlayView]) and a card each.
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
    private val modifierSheets = mutableListOf<IconSheetView>()
    private val overlays = mutableListOf<OverlayView>()
    private val smalls = mutableListOf<SmallCopiesView>()
    private val pixels = mutableListOf<PixelView>()
    private val grids = mutableListOf<ColumnGrid>()
    private val modifierGrids = mutableListOf<ColumnGrid>()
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
        layerChips.forEach { (layer, chip) -> press(chip, layer in layers) }
        guides.text = if (layers.anyGuide) HIDE_GUIDES else SHOW_GUIDES
    }

    private fun size(size: IconSize) {
        grids.forEach { it.columns = size.columns }
        modifierGrids.forEach { it.columns = size.modifiers }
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
        addView(modifierSection(), LinearLayout.LayoutParams(MATCH, WRAP))
        IconFamily.entries.forEach { addView(familySection(it), spaced(SECTION_GAP)) }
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
        parts += object : Part() {
            override fun openIn(v: IconsView): Boolean =
                !v.modifiersClosed && place !in v.cornersClosed

            override fun make() {
                val table = modifierTable(place, lines)
                val close = closeUp(place, lines)
                val grid = ColumnGrid(context, look.dp(MODIFIER_GAP), look.dp(MODIFIER_GAP))
                grid.columns = shows.size.modifiers
                modifierGrids += grid
                lines.forEach { grid.addView(modifierCard(it)) }
                fold.add(table, close, grid)
                left.addView(table)
                row.addView(close, LinearLayout.LayoutParams(look.dp(CORNER_W), WRAP).apply {
                    leftMargin = look.dp(COLUMN_GAP)
                })
                row.addView(grid, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                    leftMargin = look.dp(COLUMN_GAP)
                })
            }
        }
        return look.column().apply {
            addView(line { look.c.line }, hairlineParams().apply { topMargin = look.dp(KEY_TOP) })
            addView(row, spaced(KEY_TOP))
        }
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
        private const val MODIFIER_GAP = 14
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
