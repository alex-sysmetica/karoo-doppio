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
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.debug.fieldapp.Look.Companion.MATCH
import com.alex.karoo.doppio.app.debug.fieldapp.Look.Companion.WRAP
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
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
        MAIN("Main", Glyph.MAIN),
        SECOND("Second", Glyph.SECOND),
        BLENDS("House blends", Glyph.BLENDS),
    }

    private val model = PickerModel(context.catalogue)
    private val marks = IconMark(IconPathsGen)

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
        val pick: (FieldAppState) -> FieldAppState,
    )

    private class Group(val title: String, val icon: IconId?, val items: List<Item>)

    fun view(state: FieldAppState, tab: Tab, look: Look, width: Int): View {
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
        groups(state, tab).forEach { group ->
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
            setPadding(look.dp(10), look.dp(8), look.dp(14), look.dp(8))
            background = look.round(if (item.chosen) c.sel else c.chip, Look.CHIP_RADIUS)
            isClickable = true
            setOnClickListener { onPick(item.pick) }
        }
    }

    private fun groups(state: FieldAppState, tab: Tab): List<Group> {
        val ctx = context.assemble(state)
        val app = context.appStrings(state)
        val focused = state.focused
        fun name(def: ValueDef) = ctx.names.name(def.fieldName).full
        fun item(def: ValueDef, chosen: Boolean, pick: (FieldAppState) -> FieldAppState) =
            Item(name(def), sample(def.sample), def.icons.firstOrNull(), chosen, pick = pick)
        return when (tab) {
            Tab.MAIN -> model.main.map { group ->
                Group(
                    app[group.def.name],
                    group.values.firstOrNull()?.icons?.firstOrNull(),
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
                    group.values.firstOrNull()?.icons?.firstOrNull(),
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
                    firstMain?.icons?.firstOrNull(),
                    category.blends.map { blend ->
                        val main = context.catalogue.byId(blend.main)
                        val second = context.catalogue.byId(blend.second)
                        val text = "${main?.let(::name) ?: blend.main.value} / " +
                            (second?.let(::name) ?: blend.second.value)
                        val chosen = focused.main == blend.main && focused.second == blend.second
                        val icon = main?.icons?.firstOrNull()
                        Item(text, app[blend.line], icon, chosen, prose = true) { s ->
                            s.withFocused { it.copy(main = blend.main, second = blend.second) }
                        }
                    },
                )
            }
        }
    }

    /** None as the second value: a single. */
    private val NONE: (FieldAppState) -> FieldAppState =
        { s -> s.withFocused { it.copy(second = null) } }

    private fun sample(sample: Sample): String = when (sample) {
        is Sample.Text -> sample.text
        is Sample.Zone -> "zone ${sample.n}"
    }

    private fun icon(id: IconId, colour: Int, size: Int): ImageView {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        marks.draw(Canvas(bitmap), id, RectF(0f, 0f, size.toFloat(), size.toFloat()), colour)
        bitmap.density = Bitmap.DENSITY_NONE
        return ImageView(activity).apply {
            setImageBitmap(bitmap)
            layoutParams = LinearLayout.LayoutParams(size, size)
            contentDescription = id.value
        }
    }

    private companion object {
        const val ITEM_GAP = 8
        const val ITEM_ICON = 26
        const val HEAD_ICON = 20
    }
}
