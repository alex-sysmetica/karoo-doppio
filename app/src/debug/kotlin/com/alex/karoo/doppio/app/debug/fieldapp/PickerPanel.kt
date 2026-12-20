package com.alex.karoo.doppio.app.debug.fieldapp

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.gen.BaselineIconsGen
import com.alex.karoo.doppio.app.core.field.gen.HeaderIconsGen
import com.alex.karoo.doppio.app.core.field.gen.IconChoicesGen
import com.alex.karoo.doppio.app.core.field.place
import com.alex.karoo.doppio.app.core.field.placeZone
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.debug.fieldapp.Look.Companion.MATCH
import com.alex.karoo.doppio.app.debug.fieldapp.Look.Companion.WRAP
import com.alex.karoo.doppio.app.field.GuideKind
import com.alex.karoo.doppio.app.field.paint.IconMark

/**
 * The picker, in the place of the settings columns: the values grouped as the app's value picker
 * groups them, in three tabs. A group's heading carries its first value's icon; each value its
 * icon, its name in the field-names language and its sample, as many to a line as fit. The
 * focused field's own choice is filled. A pick changes the focused field.
 */
class PickerPanel(
    private val activity: Activity,
    private val context: FieldAppContext,
    private val onPick: ((FieldAppState) -> FieldAppState) -> Unit,
    private val onBack: () -> Unit,
    private val onTab: (Tab) -> Unit,
) {
    enum class Tab(val title: String, val glyph: Glyph) {
        BLENDS("House blends", Glyph.BLENDS),
        MAIN("Main", Glyph.MAIN),
        SECOND("Second", Glyph.SECOND),
    }

    private val model = PickerModel(context.catalogue)
    private val marks = IconMark(ProbeIcons.paths)

    /**
     * One value of the list: its name, its sample (or, for a blend, its line: [prose]), its icon,
     * whether it is the field's own.
     */
    private class Item(
        val name: String,
        val sample: String,
        val icon: IconId?,
        val chosen: Boolean,
        val prose: Boolean = false,
        val check: BlendCheck? = null,
        val pick: (FieldAppState) -> FieldAppState,
    )

    /** Every pair the House blends tab offers: the app's blends, then the lap values group. */
    fun blendPicks(): List<SlotPick> =
        model.blends.flatMap { c -> c.blends.map { SlotPick(it.main, it.second) } } +
            model.lapPairs.map { (main, second) -> SlotPick(main.id, second.id) }

    private class Group(val title: String, val icon: IconId?, val items: List<Item>)

    /**
     * The picker. [checks]: whether each House blend keeps its icons in place, as the icon guides
     * judge it; shown as a stripe at each tile's end while House blends status is on.
     */
    fun view(
        state: FieldAppState,
        tab: Tab,
        look: Look,
        width: Int,
        checks: Map<SlotPick, BlendCheck> = emptyMap(),
    ): View {
        val card = look.card()
        val inner = width - 2 * look.dp(Look.CARD_PAD)
        val blend = state.focus.coerceIn(0, state.slots.size - 1) + 1
        card.addView(
            look.row(
                look.button("Settings", Glyph.BACK) { onBack() },
                look.text("Blend $blend · pick ${tab.title.lowercase()}", Type.H3).apply {
                    setPadding(look.dp(12), 0, 0, 0)
                },
            ).apply { gravity = Gravity.CENTER_VERTICAL },
        )
        card.addView(
            look.seg(
                Tab.entries.map { it.title },
                tab.ordinal,
                enabled = true,
                glyphs = Tab.entries.map { it.glyph },
            ) { onTab(Tab.entries[it]) },
            LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = look.dp(12) },
        )
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val gap = look.dp(ITEM_GAP)
        groups(state, tab, checks.takeIf { state.view.blendStatus }.orEmpty()).forEach { group ->
            list.addView(heading(group, look))
            val flow = Flow(activity, gap, gap, inner)
            group.items.forEach { flow.addView(item(it, look)) }
            list.addView(flow)
        }
        list.setPadding(0, 0, 0, look.dp(ITEM_GAP * 2))
        val scroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            addView(list)
        }
        card.addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))
        return card.apply { layoutParams = LinearLayout.LayoutParams(width, MATCH) }
    }

    private fun heading(group: Group, look: Look): View = look.row().apply {
        gravity = Gravity.CENTER_VERTICAL
        group.icon?.let { addView(icon(it, look.heading, look.dp(HEAD_ICON))) }
        addView(look.text(group.title, Type.GROUP).apply { setPadding(look.dp(8), 0, 0, 0) })
        setPadding(0, look.dp(16), 0, look.dp(8))
    }

    private fun item(item: Item, look: Look): View {
        val c = look.c
        val ink = if (item.chosen) c.selInk else c.ink
        val soft = if (item.chosen) c.selInk else c.muted
        val words = look.column(
            look.text(item.name, Type.CHIP, ink).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            },
            look.text(item.sample, if (item.prose) Type.NOTE else Type.MONO, soft).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, look.dp(2), 0, 0)
            },
        ).apply { setPadding(look.dp(10), 0, 0, 0) }
        return look.row().apply {
            gravity = Gravity.CENTER_VERTICAL
            val box = look.dp(ITEM_ICON)
            addView(item.icon?.let { icon(it, ink, box) } ?: look.gap(ITEM_ICON, ITEM_ICON))
            addView(words)
            // The icon guides' verdict on this blend: a stripe at the tile's end.
            item.check?.let { check ->
                val kind = when (check) {
                    BlendCheck.OK -> GuideKind.ICON_KEPT
                    BlendCheck.CLOSE -> GuideKind.ICON_CLOSE
                    BlendCheck.OFF -> GuideKind.MAIN_OFF
                }
                val stripe = View(context).apply {
                    background = look.round(GuideArt.COLOURS.getValue(kind), STRIPE_W / 2)
                }
                addView(
                    stripe,
                    LinearLayout.LayoutParams(look.dp(STRIPE_W), MATCH).apply {
                        marginStart = look.dp(10)
                    },
                )
            }
            setPadding(look.dp(10), look.dp(8), look.dp(14), look.dp(8))
            background = look.round(if (item.chosen) c.sel else c.chip, Look.CHIP_RADIUS)
            isClickable = true
            setOnClickListener { onPick(item.pick) }
        }
    }

    private fun groups(
        state: FieldAppState,
        tab: Tab,
        checks: Map<SlotPick, BlendCheck>,
    ): List<Group> {
        val ctx = context.assemble(state)
        val app = context.appStrings(state)
        val focused = state.focused
        fun name(def: ValueDef) = ctx.names.name(def.fieldName).full
        fun item(def: ValueDef, chosen: Boolean, pick: (FieldAppState) -> FieldAppState) =
            Item(name(def), sample(def.sample), drawing(def, state), chosen, pick = pick)
        return when (tab) {
            Tab.MAIN -> model.main.map { group ->
                Group(
                    app[group.def.name],
                    drawing(group.values.firstOrNull(), state),
                    group.values.map { def ->
                        item(def, def.id == focused.main) { s ->
                            s.withFocused { slot ->
                                val second = slot.second?.takeIf { it != def.id }
                                slot.copy(main = def.id, second = second)
                            }
                        }
                    },
                )
            }
            Tab.SECOND -> model.second(focused.main).map { group ->
                Group(
                    app[group.def.name],
                    drawing(group.values.firstOrNull(), state),
                    group.values.map { def ->
                        item(def, def.id == focused.second) { s ->
                            s.withFocused { it.copy(second = def.id) }
                        }
                    },
                )
            } + Group(
                "None",
                null,
                listOf(Item("None", "a single", null, focused.second == null, true, pick = NONE)),
            )
            Tab.BLENDS -> model.blends.map { category ->
                val first = category.blends.firstOrNull()
                val firstMain = first?.let { context.catalogue.byId(it.main) }
                Group(
                    app[category.def.name],
                    drawing(firstMain, state),
                    category.blends.map { blend ->
                        val main = context.catalogue.byId(blend.main)
                        val second = context.catalogue.byId(blend.second)
                        val text = "${main?.let(::name) ?: blend.main.value} / " +
                            (second?.let(::name) ?: blend.second.value)
                        val chosen = focused.main == blend.main && focused.second == blend.second
                        val icon = drawing(main, state)
                        val check = checks[SlotPick(blend.main, blend.second)]
                        val line = app[blend.line]
                        Item(text, line, icon, chosen, prose = true, check = check) { s ->
                            s.withFocused { it.copy(main = blend.main, second = blend.second) }
                        }
                    },
                )
            } + Group(
                LAP_GROUP,
                drawing(model.lapPairs.firstOrNull()?.first, state),
                model.lapPairs.map { (main, second) ->
                    val chosen = focused.main == main.id && focused.second == second.id
                    val icon = drawing(main, state)
                    val text = "${name(main)} / ${name(second)}"
                    val check = checks[SlotPick(main.id, second.id)]
                    Item(text, LAP_LINE, icon, chosen, prose = true, check = check) { s ->
                        s.withFocused { it.copy(main = main.id, second = second.id) }
                    }
                },
            )
        }
    }

    /** None as the second value: a single. */
    private val NONE: (FieldAppState) -> FieldAppState =
        { s -> s.withFocused { it.copy(second = null) } }

    private fun sample(sample: Sample): String = when (sample) {
        is Sample.Text -> sample.text
        is Sample.Zone -> "zone ${sample.n}"
    }

    /** The drawing a field of the state's style shows for [def]: its own legend's. */
    private fun drawing(def: ValueDef?, state: FieldAppState): IconId? {
        val icon = def?.icons?.firstOrNull() ?: return null
        val style = state.style
        return when {
            style.layout == Layout.BASELINE ->
                BaselineIconsGen.place(IconChoicesGen, icon, style.lapAvgBar)
            def.sample is Sample.Zone ->
                HeaderIconsGen.placeZone(IconChoicesGen, icon, style.headerLapAvgBar)
            else -> HeaderIconsGen.place(IconChoicesGen, icon, style.headerLapAvgBar)
        }
    }

    /** The icon [size] px wide, its marks drawn past it: they take no room, as in a field. */
    private fun icon(id: IconId, colour: Int, size: Int): ImageView {
        val room = size * MARK_ROOM / ICON_UNITS
        val full = size + 2 * room
        val bitmap = Bitmap.createBitmap(full, full, Bitmap.Config.ARGB_8888)
        val from = room.toFloat()
        marks.draw(Canvas(bitmap), id, RectF(from, from, from + size, from + size), colour)
        bitmap.density = Bitmap.DENSITY_NONE
        return ImageView(activity).apply {
            setImageBitmap(bitmap)
            layoutParams = LinearLayout.LayoutParams(full, full)
                .apply { setMargins(-room, -room, -room, -room) }
            contentDescription = id.value
        }
    }

    private companion object {
        /** The units round an icon's 38 that a mark may take: Header's legend needs 12. */
        const val MARK_ROOM = 12
        const val ICON_UNITS = 38

        /** The field app's own group of House blends, not one of the app's: every lap value. */
        const val LAP_GROUP = "Lap values · field app"
        const val LAP_LINE = "Lap marks in both rows"

        /** The width of a blend's guide stripe, in dp. */
        const val STRIPE_W = 3f

        const val ITEM_GAP = 8
        const val ITEM_ICON = 26
        const val HEAD_ICON = 20
    }
}
