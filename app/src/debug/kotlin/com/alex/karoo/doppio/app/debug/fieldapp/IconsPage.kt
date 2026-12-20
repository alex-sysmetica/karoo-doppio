package com.alex.karoo.doppio.app.debug.fieldapp

import android.content.Context
import android.graphics.Bitmap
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
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.debug.fieldapp.Look.Companion.MATCH
import com.alex.karoo.doppio.app.debug.fieldapp.Look.Companion.WRAP
import com.alex.karoo.doppio.app.field.FieldIconPaths
import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.IconOutline
import com.alex.karoo.doppio.app.field.PlexFamily
import com.alex.karoo.doppio.app.field.paint.IconMark
import java.util.EnumMap

/**
 * What the Icons page keeps from one build to the next: the icons' drawer over the paths a field
 * is painted with, their outlines, the sheets' paints and the small pictures, each made once, and
 * what each style's icons are called. Main thread only, as what it holds.
 */
class IconsKit(val fonts: FontBook) {
    val marks = IconMark(FieldIconPaths)
    val outline = IconOutline(FieldIconPaths)
    val art = SheetArt(fonts)

    /** Only a Header drawing with a legend is wider than its box. */
    private val widths = HeaderIconsGen.all.associate { it.id to it.width }
    val rasters = IconRasters(marks) { widths[it] }
    private val uses = EnumMap<IconSet, IconUses>(IconSet::class.java)

    fun uses(set: IconSet): IconUses = uses.getOrPut(set) { IconUses(set) }
}

/**
 * The field app's Icons page: every icon a field can draw, style by style. Its two sub-pages
 * ([IconSet]), Header icons and Baseline icons, each show the drawing the engine gives each value
 * in that style, painted from the paths a field is painted with. It takes the whole width and has
 * no title: its [header] is the top bar, which carries the page tabs ([tabs]), and the key; its
 * [body] goes in the page's scroller.
 *
 * - The top bar: the sub-pages, Collapse all, the layers ([SheetLayer]) with Hide all guides,
 *   See-through, Size, Light or Dark, Key, and the tabs.
 * - The marks: each mark of the style once, on the lines they share ([MarkStripView]).
 * - The families ([IconFamily]): a card per icon with its running number, the values that draw
 *   it ([IconUses]), its sheet ([IconSheetView]), its small copies and its pixels at the Karoo's
 *   sizes, and a field that draws it ([FieldPicture]).
 *
 * It is built in steps, so the screen answers at once:
 * - The top bar, the key and every heading come with the page.
 * - What a heading folds ([Part]: a family's cards, the strip of the marks) is built once it is
 *   open on the sub-page shown, not before: one part per main-thread message, posted on [body],
 *   so a frame can come between two parts and nothing is built while the page is off the screen.
 *   A part opened by a tap comes before the rest.
 * - The small pictures are made when they are first drawn ([PixelView], [SmallCopiesView]).
 * - The fields are planned and painted off the main thread ([fields]), once for a sub-page and a
 *   theme, the first time they are to show, and each fills its frame when it comes.
 *
 * A switch draws again or lays out again in place and hands the new view to [onChange] to keep.
 * Light or Dark goes to [onDark]; the new look comes back through [restyle], which colours the
 * views already built again in place: nothing is built anew. Main thread only.
 *
 * [fields] gives the fields of a sub-page's icons in the dark or the light theme, each on the main
 * thread as it is ready, in the icons' order, and none once the screen is gone.
 */
class IconsPage(
    private val context: Context,
    look: Look,
    private val kit: IconsKit,
    start: IconsView,
    tabs: View,
    private val fields: (IconSet, List<IconId>, Boolean, (IconId, Bitmap) -> Unit) -> Unit,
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
    private val smalls = mutableListOf<SmallCopiesView>()
    private val pixels = mutableListOf<PixelView>()
    private val pictures = mutableListOf<Framed>()
    private val fieldRows = mutableListOf<View>()
    private val grids = mutableListOf<ColumnGrid>()
    private val sections = EnumMap<IconSet, Section>(IconSet::class.java)
    private val layerChips = EnumMap<SheetLayer, TextView>(SheetLayer::class.java)
    private val setHolder = FrameLayout(context)
    private val sizeHolder = FrameLayout(context)
    private val themeHolder = FrameLayout(context)
    private val tabsHolder = FrameLayout(context)
    private lateinit var collapse: TextView
    private lateinit var guides: TextView
    private lateinit var see: TextView
    private lateinit var keyChip: TextView
    private lateinit var key: View

    /** The fields that have come, by sub-page and theme; a set is here once it was asked for. */
    private val fieldSets = HashMap<Pair<IconSet, Boolean>, MutableMap<IconId, Bitmap>>()

    /** What a new look colours again: a step for each view built so far, in building order. */
    private val painters = mutableListOf<() -> Unit>()

    /** What the headings fold, built late, in page order: the marks, then the families. */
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

    /** The sub-pages, the one shown visible, for the page's scroller. */
    val body: View = look.column().apply {
        IconSet.entries.forEach { set ->
            val section = Section(set)
            sections[set] = section
            addView(section.view, LinearLayout.LayoutParams(MATCH, WRAP))
        }
    }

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
        fill()
        // The chips of the switches and the switches of the sub-page and the size.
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
        if (before?.set != now.set) set(now.set)
        if (before?.hidden != now.hidden) layers(now.layers)
        if (before?.seeThrough != now.seeThrough) {
            sheets.forEach { it.seeThrough = now.seeThrough }
            press(see, now.seeThrough)
        }
        if (before?.size != now.size) size(now.size)
        if (before?.keyFolded != now.keyFolded) {
            key.visibility = if (now.keyFolded) View.GONE else View.VISIBLE
            press(keyChip, !now.keyFolded)
        }
        sections.values.forEach { section ->
            section.families.forEach { (family, fold) -> fold.open(family !in now.closed) }
            section.marks.open(!now.marksClosed)
        }
        collapse.text = if (now.allClosed) EXPAND_ALL else COLLAPSE_ALL
        if (before != null) {
            tapped.addAll(0, parts.filter { !it.built && it.openIn(now) && !it.openIn(before) })
        }
        askFields()
        schedule()
    }

    private fun set(set: IconSet) {
        sections.forEach { (of, section) ->
            section.view.visibility = if (of == set) View.VISIBLE else View.GONE
        }
        setHolder.removeAllViews()
        setHolder.addView(
            look.seg(IconSet.entries.map { it.label }, set.ordinal, enabled = true) {
                update(shows.copy(set = IconSet.entries[it]))
            },
        )
    }

    private fun layers(layers: SheetLayers) {
        sheets.forEach { it.layers = layers }
        smalls.forEach { it.visibility = shownIf(SheetLayer.SMALL, layers) }
        pixels.forEach { it.visibility = shownIf(SheetLayer.PIXELS, layers) }
        fieldRows.forEach { it.visibility = shownIf(SheetLayer.FIELD, layers) }
        layerChips.forEach { (layer, chip) -> press(chip, layer in layers) }
        guides.text = if (layers.anyGuide) HIDE_GUIDES else SHOW_GUIDES
    }

    private fun size(size: IconSize) {
        grids.forEach { it.columns = size.columns }
        pixels.forEach { it.zoom = size.zoom }
        pictures.forEach { it.view.zoom = size.field }
        sizeHolder.removeAllViews()
        sizeHolder.addView(
            look.seg(IconSize.entries.map { it.label }, size.ordinal, enabled = true) {
                update(shows.copy(size = IconSize.entries[it]))
            },
        )
    }

    private fun shownIf(layer: SheetLayer, layers: SheetLayers = shows.layers): Int =
        if (layer in layers) View.VISIBLE else View.GONE

    private fun <T> Set<T>.flip(item: T): Set<T> = if (item in this) this - item else this + item

    // The fields under the icons.

    /** The frame of the field that shows [icon] on [set]'s sub-page. */
    private class Framed(val set: IconSet, val icon: IconId, val view: FieldPicture)

    /** Asks for the fields of the sub-page shown in its theme, once, while the fields show. */
    private fun askFields() {
        val asked = shows.set to look.dark
        if (SheetLayer.FIELD !in shows.layers || asked in fieldSets) return
        val come = HashMap<IconId, Bitmap>()
        fieldSets[asked] = come
        fields(asked.first, IconFamilies.icons(asked.first), asked.second) { icon, field ->
            come[icon] = field
            fill(pictures.filter { it.icon == icon })
        }
    }

    /** Puts the fields that have come into their frames, in the page's theme. */
    private fun fill(frames: List<Framed> = pictures) {
        frames.forEach { it.view.picture = fieldSets[it.set to look.dark]?.get(it.icon) }
    }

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
            addView(setHolder)
            addView(look.gap(GROUP_GAP, 0))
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
     * A heading's chevron, the rule under it and the views it folds, each [add]ed as it is built.
     */
    private inner class Fold(private val chevron: ImageView, private val rule: View) {
        private val content = mutableListOf<View>()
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
            rule.layoutParams.height = look.dp(if (open) RULE_OPEN else RULE_CLOSED)
            rule.requestLayout()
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
            rule.setBackgroundColor(if (shown == false) look.c.line else look.c.ink)
        }

        private fun visibility(): Int = if (shown == false) View.GONE else View.VISIBLE
    }

    /**
     * A heading that folds: its chevron and [title] take the tap ([onTap]), [chip] follows. Gives
     * the row and its chevron.
     */
    private fun heading(title: String, chip: View, onTap: () -> Unit): Pair<View, ImageView> {
        val chevron = look.glyph(Glyph.DOWN, look.c.ink, CHEVRON)
        val words = inkText(title, Type.H2) { look.c.ink }.apply {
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

    /**
     * A row whose weighted child gets the width left: measured once, as no child is aligned on
     * its baseline.
     */
    private fun row(vararg views: View): LinearLayout =
        look.row(*views).apply { isBaselineAligned = false }

    // The sections.

    /** A sub-page: the marks of [set], then its families. */
    private inner class Section(private val set: IconSet) {
        lateinit var marks: Fold
            private set
        val families = EnumMap<IconFamily, Fold>(IconFamily::class.java)
        val view: LinearLayout = look.column()

        init {
            view.addView(marksSection(), LinearLayout.LayoutParams(MATCH, WRAP))
            IconFamily.entries.forEach { view.addView(familySection(it), spaced(SECTION_GAP)) }
        }

        /** The marks of the style once each, with what they are and where they stand. */
        private fun marksSection(): View {
            val groups = LegendMarks.groups(set)
            val chip = pill("${groups.size} marks", { look.c.muted }, { look.c.line })
            val (head, chevron) = heading(MARKS, chip) {
                update(shows.copy(marksClosed = !shows.marksClosed))
            }
            val rule = rule()
            marks = Fold(chevron, rule)
            val section = look.column().apply {
                addView(head)
                addView(rule)
            }
            parts += object : Part() {
                override fun openIn(v: IconsView): Boolean = v.set == set && !v.marksClosed

                override fun make() {
                    val lede = inkText(lede(set), Type.LEDE) { look.c.muted }
                        .apply { maxWidth = look.dp(LEDE_W) }
                    val strip = MarkStripView(context, kit.art, groups).painted {
                        colours = this@IconsPage.colours
                    }
                    val card = card().apply { addView(strip) }
                    marks.add(lede, card)
                    section.addView(lede, spaced(KEY_TOP))
                    section.addView(card, spaced(KEY_TOP))
                }
            }
            return section
        }

        /** A family: its heading, then, built once it is open, a card per icon. */
        private fun familySection(family: IconFamily): View {
            val ids = family.ids(set)
            val chip = pill("${ids.size} icons", { look.c.muted }, { look.c.line })
            val (head, chevron) = heading(family.title, chip) {
                update(shows.copy(closed = shows.closed.flip(family)))
            }
            val rule = rule()
            val fold = Fold(chevron, rule)
            families[family] = fold
            val section = look.column().apply {
                addView(head)
                addView(rule)
            }
            parts += object : Part() {
                override fun openIn(v: IconsView): Boolean = v.set == set && family !in v.closed

                override fun make() {
                    val grid = ColumnGrid(context, look.dp(CARD_GAP), look.dp(CARD_GAP))
                    grid.columns = shows.size.columns
                    grids += grid
                    ids.forEach { grid.addView(card(set, it)) }
                    fold.add(grid)
                    section.addView(grid, spaced(KEY_TOP))
                }
            }
            return section
        }
    }

    /**
     * The card of [icon] on [set]'s sub-page: its number and the values that draw it, its sheet,
     * its small copies, its pixels, and a field that draws it.
     */
    private fun card(set: IconSet, icon: IconId): View {
        val number = IconFamilies.number(icon)
        val uses = kit.uses(set)
        val drawing = set.drawing(icon)
        val anatomy = LegendMarks.anatomy(set, icon)
        val frame = SheetFrame.of(set)
        val sheet = IconSheetView(context, kit.art, kit.marks, kit.outline, frame).painted {
            colours = this@IconsPage.colours
        }.apply {
            layers = shows.layers
            seeThrough = shows.seeThrough
            val lines = LegendMarks.lines(set, icon, anatomy.marks)
            bind(drawing, anatomy, lines, PlainTwin.of(icon))
        }
        sheets += sheet
        val small = SmallCopiesView(context, kit.rasters).painted { dark = look.dark }.apply {
            visibility = shownIf(SheetLayer.SMALL)
            bind(drawing)
        }
        smalls += small
        val pixel = PixelView(context, kit.rasters).painted { dark = look.dark }.apply {
            zoom = shows.size.zoom
            visibility = shownIf(SheetLayer.PIXELS)
            bind(drawing)
        }
        pixels += pixel
        val caption = look.text("", Type.BODY).painted {
            setTextColor(look.c.ink)
            text = captionText(uses.of(icon), number)
        }
        val field = field(set, icon, uses.example(icon) != null).apply {
            visibility = shownIf(SheetLayer.FIELD)
        }
        fieldRows += field
        return card().apply {
            contentDescription = "$number ${uses.text(icon)}"
            addView(caption)
            addView(sheet, spaced(CARD_ROW))
            addView(small, spaced(CARD_ROW))
            addView(pixel, spaced(CARD_ROW))
            addView(field, spaced(CARD_ROW))
        }
    }

    /** The frame of the field that shows [icon], or the words that none does. */
    private fun field(set: IconSet, icon: IconId, drawn: Boolean): View {
        if (!drawn) {
            return inkText(NO_FIELD, Type.MONO) { look.c.muted }
                .apply { gravity = Gravity.CENTER_HORIZONTAL }
        }
        val view = FieldPicture(context, FieldPlanner.ICON_W, FieldPlanner.ICON_H).painted {
            line = look.c.line
        }.apply { zoom = shows.size.field }
        val framed = Framed(set, icon, view)
        pictures += framed
        fill(listOf(framed))
        return view
    }

    private fun card(): LinearLayout = look.column().painted {
        background = look.round(look.c.surface, Look.CARD_RADIUS, look.c.line, CARD_EDGE)
    }.apply {
        setPadding(look.dp(CARD_X), look.dp(CARD_TOP), look.dp(CARD_X), look.dp(CARD_X))
    }

    /**
     * The running [number], then each of [uses], the values that draw the icon, with its tag; one
     * of no catalogue entry in muted ink. Each name and each tag wraps whole.
     */
    private fun captionText(uses: List<IconUse>, number: Int): CharSequence {
        val text = SpannableStringBuilder()
        text.add(number.toString(), monoBold, CAPTION_NUMBER, look.c.muted)
        uses.forEach { use ->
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

    private fun hairlineParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(MATCH, look.dp(1))

    companion object {
        const val COLLAPSE_ALL = "Collapse all"
        const val EXPAND_ALL = "Expand all"
        const val HIDE_GUIDES = "Hide all guides"
        const val SHOW_GUIDES = "Show all guides"
        const val MARKS = "The marks"
        const val NO_FIELD = "no value draws it yet"

        /** What the strip of [set]'s marks shows. */
        private fun lede(set: IconSet): String = when (set) {
            IconSet.HEADER -> "Each mark once, as high as it stands in its icon. The blue lines " +
                "are the top and the bottom of the 38-unit box, the green ones the lines the " +
                "marks share, a violet one a mark’s own. Across, all marks of an icon start on " +
                "one line right of its shape. Beside a wind dial or a gear ladder, Header draws " +
                "Baseline’s icons."
            IconSet.BASELINE -> "Each mark once, as high as it stands in its icon. The blue " +
                "lines are the top and the bottom of the 38-unit box, the green ones the lines " +
                "the marks share, a violet one a mark’s own. Across, the average bar lies over " +
                "the shape and every other mark ends on one line, 3.12 units right of the box."
        }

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
        private const val CHEVRON = 16
        private const val RULE_OPEN = 2
        private const val RULE_CLOSED = 1
        private const val PILL_X = 9
        private const val PILL_Y = 5
        private const val PILL_RADIUS = 99
        private const val LEDE_W = 760
        private const val CARD_GAP = 18
        private const val CARD_ROW = 10
        private const val CARD_X = 12
        private const val CARD_TOP = 10
        private const val CARD_EDGE = 2f
    }
}
