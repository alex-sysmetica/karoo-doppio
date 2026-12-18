package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.model.IconId
import android.content.Context
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.SecondarySize
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.model.AppSettings
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.core.values.Why
import com.alex.karoo.doppio.app.field.ModifierPlace
import com.alex.karoo.doppio.app.field.OverlapFamily
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/**
 * The field app's selections in a prefs file of its own, so a recreated activity keeps them.
 * Never the app's own store: a debug build shares its data with the real app.
 *
 * Bold main value and Bold second value are style keys like the others, by step name (`OFF` …
 * `PLUS_3`) under `mainBold` and `secondBold`. A save from before the style held them used the
 * same keys and names, so it reads as it was.
 *
 * The Icons page's view is one object under `icons`, its sets as lists of names. A name it no
 * longer knows is left out, and a key it lacks, a save from before the page among them, reads as
 * the default.
 */
class StateCodec(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): FieldAppState {
        val text = prefs.getString(KEY, null) ?: return FieldAppState()
        return try {
            decode(JSONObject(text))
        } catch (e: Exception) {
            Timber.w(e, "field app: the saved selections do not read; starting fresh")
            FieldAppState()
        }
    }

    fun save(state: FieldAppState) {
        prefs.edit().putString(KEY, encode(state).toString()).apply()
    }

    companion object {
        /** The prefs file's name. */
        const val PREFS = "fieldapp"
        private const val KEY = "state"

        fun encode(s: FieldAppState): JSONObject = JSONObject().apply {
            put("rows", s.view.rows.name)
            put("keyIcons", s.view.keyIcons)
            put("large", s.view.large)
            put("cell", s.view.cell ?: JSONObject.NULL)
            put("theme", s.view.theme.name)
            put("boundaries", s.view.boundaries)
            put("zoom", s.view.zoom)
            put("guides", s.view.guides)
            put("iconGuides", s.view.iconGuides)
            put("guidesOnBoard", s.view.guidesOnBoard)
            put("secondIcon", s.secondIcon.name)
            put("avgBar", s.avgBar.name)
            put("darkScreen", s.view.darkScreen)
            put("blendStatus", s.view.blendStatus)
            val st = s.style
            put("layout", st.layout.name)
            put("iconOrder", st.iconOrder.name)
            put("secondarySize", st.secondarySize.name)
            put("secondaryFont", st.secondaryFont.name)
            put("secondaryLine", st.secondaryLine.name)
            put("longNames", st.longNames.name)
            put("mainSize", st.mainSize.name)
            put("colour", st.colour.value)
            put("highlight", st.highlight.name)
            put("zoneColours", st.zoneColours.name)
            put("zoneTint", st.zoneTint.name)
            put("mainTone", st.mainTone.name)
            put("zoneMeter", st.zoneMeter)
            put("markPlace", st.markPlace.name)
            put("lapAvgBar", st.lapAvgBar)
            put("mainBold", st.mainBold.name)
            put("secondBold", st.secondBold.name)
            put("language", s.app.language?.value ?: JSONObject.NULL)
            put("fieldNamesEnglish", s.app.fieldNamesEnglish)
            put("clock24h", s.clock24h)
            put("focus", s.focus)
            put("page", s.page.name)
            put("fill", s.fill?.value ?: JSONObject.NULL)
            put("icons", icons(s.icons))
            put(
                "slots",
                JSONArray(
                    s.slots.map { slot ->
                        JSONObject().apply {
                            put("main", slot.main.value)
                            put("second", slot.second?.value ?: JSONObject.NULL)
                            put("mainState", slot.mainState.name)
                            put("cause", slot.cause.name)
                            put("secondState", slot.secondState.name)
                        }
                    },
                ),
            )
        }

        fun decode(o: JSONObject): FieldAppState {
            val d = FieldAppState()
            val ds = StyleSettings()
            val slots = o.optJSONArray("slots")?.let { a ->
                (0 until a.length()).map { i ->
                    val s = a.getJSONObject(i)
                    SlotPick(
                        main = ValueId(s.getString("main")),
                        second = s.text("second")?.let(::ValueId),
                        mainState = enum(s, "mainState", MainState.LIVE),
                        cause = enum(s, "cause", Why.NOT_YET),
                        secondState = enum(s, "secondState", SecondState.LIVE),
                    )
                }
            }?.takeIf { it.isNotEmpty() } ?: d.slots
            return FieldAppState(
                view = ViewSettings(
                    rows = enum(o, "rows", d.view.rows),
                    keyIcons = o.optBoolean("keyIcons", d.view.keyIcons),
                    large = o.optBoolean("large", d.view.large),
                    cell = o.text("cell"),
                    theme = enum(o, "theme", Theme.LIGHT),
                    boundaries = o.optBoolean("boundaries", d.view.boundaries),
                    zoom = o.optInt("zoom", d.view.zoom)
                        .takeIf { it in ViewSettings.ZOOMS } ?: d.view.zoom,
                    guides = o.optBoolean("guides", d.view.guides),
                    iconGuides = o.optBoolean("iconGuides", d.view.iconGuides),
                    guidesOnBoard = o.optBoolean("guidesOnBoard", d.view.guidesOnBoard),
                    darkScreen = o.optBoolean("darkScreen", d.view.darkScreen),
                    blendStatus = o.optBoolean("blendStatus", d.view.blendStatus),
                ),
                style = StyleSettings(
                    layout = enum(o, "layout", ds.layout),
                    iconOrder = enum(o, "iconOrder", ds.iconOrder),
                    secondarySize = size(o, enum(o, "layout", ds.layout), ds.secondarySize),
                    secondaryFont = enum(o, "secondaryFont", ds.secondaryFont),
                    secondaryLine = enum(o, "secondaryLine", ds.secondaryLine),
                    longNames = enum(o, "longNames", ds.longNames),
                    mainSize = enum(o, "mainSize", ds.mainSize),
                    colour = o.text("colour")?.let(::ColourId) ?: ds.colour,
                    highlight = enum(o, "highlight", ds.highlight),
                    zoneColours = enum(o, "zoneColours", ds.zoneColours),
                    zoneTint = enum(o, "zoneTint", ds.zoneTint),
                    mainTone = enum(o, "mainTone", ds.mainTone),
                    zoneMeter = o.optBoolean("zoneMeter", ds.zoneMeter),
                    markPlace = enum(o, "markPlace", ds.markPlace),
                    lapAvgBar = o.optBoolean("lapAvgBar", ds.lapAvgBar),
                    mainBold = enum(o, "mainBold", ds.mainBold),
                    secondBold = enum(o, "secondBold", ds.secondBold),
                ),
                app = AppSettings(
                    language = o.text("language")?.let(::Lang),
                    fieldNamesEnglish = o.optBoolean("fieldNamesEnglish", false),
                ),
                clock24h = o.optBoolean("clock24h", d.clock24h),
                slots = slots,
                focus = o.optInt("focus", 0).coerceIn(0, slots.size - 1),
                page = enum(o, "page", d.page),
                fill = o.text("fill")?.let(::ValueId),
                secondIcon = enum(o, "secondIcon", d.secondIcon),
                avgBar = enum(o, "avgBar", d.avgBar),
                icons = o.optJSONObject("icons")?.let(::icons) ?: d.icons,
            )
        }

        private fun icons(v: IconsView): JSONObject = JSONObject().apply {
            put("hidden", names(v.hidden))
            put("closed", names(v.closed))
            put("size", v.size.name)
            put("seeThrough", v.seeThrough)
            put("keyFolded", v.keyFolded)
            put("overlaysClosed", names(v.overlaysClosed))
            put("overlayHidden", JSONArray(v.overlayHidden.map { it.value }))
            put("modifiersClosed", v.modifiersClosed)
            put("cornersClosed", names(v.cornersClosed))
            v.decided?.let { set -> put("decided", JSONArray(set.map { it.value })) }
            put("greyDecided", v.greyDecided)
            put("legendClosed", names(v.legendClosed))
            put("previewClosed", JSONArray(v.previewClosed.toList()))
            put("soloClosed", JSONArray(v.soloClosed.toList()))
        }

        private fun icons(o: JSONObject): IconsView {
            val d = IconsView()
            return IconsView(
                hidden = IconsView.named(o.strings("hidden"), SheetLayer.entries, d.hidden),
                closed = IconsView.named(o.strings("closed"), IconFamily.entries, d.closed),
                size = enum(o, "size", d.size),
                seeThrough = o.optBoolean("seeThrough", d.seeThrough),
                keyFolded = o.optBoolean("keyFolded", d.keyFolded),
                overlaysClosed = IconsView.named(
                    o.strings("overlaysClosed"),
                    OverlapFamily.entries,
                    d.overlaysClosed,
                ),
                overlayHidden = IconsView.icons(o.strings("overlayHidden")),
                modifiersClosed = o.optBoolean("modifiersClosed", d.modifiersClosed),
                cornersClosed = IconsView.named(
                    o.strings("cornersClosed"),
                    ModifierPlace.entries,
                    d.cornersClosed,
                ),
                decided = o.strings("decided")?.map(::IconId)?.toSet(),
                greyDecided = o.optBoolean("greyDecided", d.greyDecided),
                legendClosed = IconsView.named(
                    o.strings("legendClosed"),
                    IconFamily.entries,
                    d.legendClosed,
                ),
                previewClosed = o.strings("previewClosed")?.toSet() ?: d.previewClosed,
                soloClosed = o.strings("soloClosed")?.toSet() ?: d.soloClosed,
            )
        }

        private fun names(set: Set<Enum<*>>): JSONArray = JSONArray(set.map { it.name })

        /** The strings of the list under [key]; `null` when there is none. */
        private fun JSONObject.strings(key: String): List<String>? =
            optJSONArray(key)?.let { a -> (0 until a.length()).map { a.optString(it) } }

        /** A size saved before the steps, a number 1 … 6, as it moves in its [layout]. */
        private fun size(o: JSONObject, layout: Layout, default: SecondarySize): SecondarySize =
            when (val v = if (o.has("secondarySize")) o.get("secondarySize") else null) {
                is Number -> SecondarySize.migrated(v.toInt(), layout) ?: default
                else -> enum(o, "secondarySize", default)
            }

        private fun JSONObject.text(key: String): String? =
            if (isNull(key) || !has(key)) null else getString(key)

        private inline fun <reified E : Enum<E>> enum(o: JSONObject, key: String, default: E): E =
            o.text(key)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
    }
}
