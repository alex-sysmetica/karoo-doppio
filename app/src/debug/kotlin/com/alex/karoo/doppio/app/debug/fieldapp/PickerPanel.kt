package com.alex.karoo.doppio.app.debug.fieldapp

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.BaseExpandableListAdapter
import android.widget.Button
import android.widget.ExpandableListView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.alex.karoo.doppio.app.core.catalogue.Sample
import com.alex.karoo.doppio.app.core.catalogue.ValueDef
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.field.gen.IconPathsGen
import com.alex.karoo.doppio.app.field.paint.IconMark

/**
 * The picker, in the panel's place: one plain list, grouped as the app's value picker groups it,
 * in three tabs. Each row: the value's icon, its name in the field-names language, its sample.
 * A pick changes the focused field.
 */
class PickerPanel(
    private val activity: Activity,
    private val context: FieldAppContext,
    private val onPick: ((FieldAppState) -> FieldAppState) -> Unit,
    private val onBack: () -> Unit,
) {
    enum class Tab { MAIN, SECOND, BLENDS }

    private val model = PickerModel(context.catalogue)
    private val marks = IconMark(IconPathsGen)

    /** One row of the list: its text, its icon and what a tap does. */
    private class Item(
        val text: String,
        val icon: IconId?,
        val pick: (FieldAppState) -> FieldAppState,
    )

    private class Group(val title: String, val items: List<Item>)

    fun view(state: FieldAppState, tab: Tab): View {
        val box = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val buttons = LinearLayout(activity)
        buttons.addView(button("Back") { onBack() })
        Tab.entries.forEach { t ->
            val label = when (t) {
                Tab.MAIN -> "Main"
                Tab.SECOND -> "Second"
                Tab.BLENDS -> "House blends"
            }
            buttons.addView(
                button(if (t == tab) "[$label]" else label) {
                    val parent = box.parent as? ViewGroup ?: return@button
                    parent.removeAllViews()
                    parent.addView(view(state, t))
                },
            )
        }
        box.addView(buttons)
        val groups = groups(state, tab)
        val list = ExpandableListView(activity)
        list.setAdapter(Adapter(groups))
        list.setOnChildClickListener { _, _, g, c, _ ->
            onPick(groups[g].items[c].pick)
            true
        }
        box.addView(list, LinearLayout.LayoutParams(MATCH, MATCH))
        groups.indices.forEach { list.expandGroup(it) }
        return box
    }

    private fun groups(state: FieldAppState, tab: Tab): List<Group> {
        val ctx = context.assemble(state)
        val app = context.appStrings(state)
        fun name(def: ValueDef) = ctx.names.name(def.fieldName).full
        fun item(def: ValueDef, pick: (FieldAppState) -> FieldAppState) =
            Item("${name(def)}  ·  ${sample(def.sample)}", def.icons.firstOrNull(), pick)
        return when (tab) {
            Tab.MAIN -> model.main.map { group ->
                Group(
                    app[group.def.name],
                    group.values.map { def ->
                        item(def) { s ->
                            s.withFocused { slot ->
                                val second = slot.second?.takeIf { it != def.id }
                                slot.copy(main = def.id, second = second)
                            }
                        }
                    },
                )
            }
            Tab.SECOND -> model.second(state.focused.main).map { group ->
                Group(
                    app[group.def.name],
                    group.values.map { def ->
                        item(def) { s -> s.withFocused { it.copy(second = def.id) } }
                    },
                )
            } + Group("None", listOf(Item("None: a single", null, NONE)))
            Tab.BLENDS -> model.blends.map { category ->
                Group(
                    app[category.def.name],
                    category.blends.map { blend ->
                        val main = context.catalogue.byId(blend.main)
                        val second = context.catalogue.byId(blend.second)
                        val text = "${main?.let(::name) ?: blend.main.value} / " +
                            "${second?.let(::name) ?: blend.second.value}  ·  ${app[blend.line]}"
                        Item(text, main?.icons?.firstOrNull()) { s ->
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

    private inner class Adapter(private val groups: List<Group>) : BaseExpandableListAdapter() {
        override fun getGroupCount() = groups.size

        override fun getChildrenCount(group: Int) = groups[group].items.size

        override fun getGroup(group: Int): Any = groups[group]

        override fun getChild(group: Int, child: Int): Any = groups[group].items[child]

        override fun getGroupId(group: Int) = group.toLong()

        override fun getChildId(group: Int, child: Int) = group * CHILDREN + child.toLong()

        override fun hasStableIds() = true

        override fun isChildSelectable(group: Int, child: Int) = true

        override fun getGroupView(
            group: Int,
            expanded: Boolean,
            old: View?,
            parent: ViewGroup?,
        ): View = text(groups[group].title, LARGE).apply { setPadding(INDENT, PAD, PAD, PAD) }

        override fun getChildView(
            group: Int,
            child: Int,
            last: Boolean,
            old: View?,
            parent: ViewGroup?,
        ): View {
            val item = groups[group].items[child]
            return LinearLayout(activity).apply {
                setPadding(PAD, PAD / 2, PAD, PAD / 2)
                addView(
                    ImageView(activity).apply {
                        item.icon?.let { setImageBitmap(icon(it)) }
                        layoutParams = LinearLayout.LayoutParams(ICON, ICON)
                    },
                )
                addView(text(item.text, SMALL).apply { setPadding(PAD, 0, 0, 0) })
            }
        }
    }

    private fun icon(id: IconId): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON, ICON, Bitmap.Config.ARGB_8888)
        marks.draw(Canvas(bitmap), id, RectF(0f, 0f, ICON.toFloat(), ICON.toFloat()), Color.BLACK)
        bitmap.density = Bitmap.DENSITY_NONE
        return bitmap
    }

    private fun text(value: String, size: Float) = TextView(activity).apply {
        text = value
        setTextColor(Color.BLACK)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
    }

    private fun button(label: String, onTap: () -> Unit) = Button(activity).apply {
        text = label
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_PX, SMALL)
        setOnClickListener { onTap() }
    }

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val ICON = 40
        const val PAD = 12
        const val INDENT = 56
        const val LARGE = 26f
        const val SMALL = 22f
        const val CHILDREN = 1000L
    }
}
