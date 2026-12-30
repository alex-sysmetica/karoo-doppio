package com.alex.karoo.doppio.app.debug.fieldapp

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
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/**
 * The field app's selections in a prefs file of its own, so a recreated activity keeps them.
 * Never the app's own store: the Blends of Doppio DEV stay as they are.
 *
 * Bold main value and Bold second value are style keys like the others, by step name (`OFF` …
 * `PLUS_3`) under `mainBold` and `secondBold`. A save from before the style held them used the
 * same keys and names, so it reads as it was.
 *
 * The Icons page's view is one object under `icons`, its sets as lists of names. A name it no
 * longer knows is left out, and a key it lacks, a save from before the page among them, reads as
 * the default. The layers are under `off`: a save from before each style had its own sub-page held
 * them under `hidden`, and the layers were others.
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
            put("darkScreen", s.view.darkScreen)
            put("blendStatus", s.view.blendStatus)
            put("special", s.view.special)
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
            put("zoneLook", st.zoneLook.name)
            put("zoneNumber", st.zoneNumber)
            put("averageBar", st.averageBar)
            put("over1000", st.over1000)
            put("lastZones", st.lastZones)
            st.barOneColour?.let { put("barOneColour", it) }
            put("zoneMain", st.zoneMain)
            put("lapAvgBar", st.lapAvgBar)
            put("headerLapAvgBar", st.headerLapAvgBar)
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
                    special = o.optBoolean("special", d.view.special),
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
                    lapAvgBar = o.optBoolean("lapAvgBar", ds.lapAvgBar),
                    headerLapAvgBar = o.optBoolean("headerLapAvgBar", ds.headerLapAvgBar),
                    mainBold = enum(o, "mainBold", ds.mainBold),
                    secondBold = enum(o, "secondBold", ds.secondBold),
                    zoneLook = enum(o, "zoneLook", ds.zoneLook),
                    zoneNumber = o.optBoolean("zoneNumber", ds.zoneNumber),
                    averageBar = o.optBoolean("averageBar", ds.averageBar),
                    over1000 = o.optBoolean("over1000", ds.over1000),
                    lastZones = o.optBoolean("lastZones", ds.lastZones),
                    barOneColour = o.opt("barOneColour") as? Boolean,
                    zoneMain = o.optBoolean("zoneMain", ds.zoneMain),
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
                icons = o.optJSONObject("icons")?.let(::icons) ?: d.icons,
            )
        }

        private fun icons(v: IconsView): JSONObject = JSONObject().apply {
            put("set", v.set.name)
            put("off", names(v.hidden))
            put("closed", names(v.closed))
            put("marksClosed", v.marksClosed)
            put("size", v.size.name)
            put("seeThrough", v.seeThrough)
            put("keyFolded", v.keyFolded)
        }

        private fun icons(o: JSONObject): IconsView {
            val d = IconsView()
            return IconsView(
                set = enum(o, "set", d.set),
                hidden = IconsView.named(o.strings("off"), SheetLayer.entries, d.hidden),
                closed = IconsView.named(o.strings("closed"), IconFamily.entries, d.closed),
                marksClosed = o.optBoolean("marksClosed", d.marksClosed),
                size = enum(o, "size", d.size),
                seeThrough = o.optBoolean("seeThrough", d.seeThrough),
                keyFolded = o.optBoolean("keyFolded", d.keyFolded),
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
