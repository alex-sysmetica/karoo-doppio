package com.alex.karoo.doppio.app.shell.record

import com.alex.karoo.doppio.app.core.field.TapIconColour
import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldExtra
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Ground
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.NameProbe
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.RowSign
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.SecondaryRules
import com.alex.karoo.doppio.app.core.field.TapIcon
import com.alex.karoo.doppio.app.core.field.TapSign
import com.alex.karoo.doppio.app.core.field.ZoneBar
import com.alex.karoo.doppio.app.core.field.ZoneSpot
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.IconId
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * A [FieldShot] as a fixture holds it: every part of it, so that [read] of [write] is the same
 * shot. An example field of a screen line is one of these; `content` `null` is the empty cup.
 * Enums are written in lower case, as the store writes them.
 */
object ShotJson {
    fun write(shot: FieldShot): JsonObject = buildJsonObject {
        put("content", shot.content?.let(::content) ?: JsonNull)
        put("style", style(shot.style))
        put("palette", palette(shot.palette))
        put("cellKey", shot.cellKey)
        put("extra", shot.extra?.let(::extra) ?: JsonNull)
        put("emptyWords", shot.emptyWords)
        // Only where there is one: a line without it stays as it was recorded.
        shot.tapIcon?.let {
            put("tapIcon", it.id.value)
            put("tapIconColour", it.colour.written)
            if (it.sign != TapSign.NONE) put("tapSign", it.sign.written)
        }
        shot.card?.let { put("card", it) }
    }

    fun read(json: JsonElement): FieldShot = with(json.jsonObject) {
        FieldShot(
            content = orNull("content")?.let(::content),
            style = style(getValue("style").jsonObject),
            palette = palette(getValue("palette").jsonObject),
            cellKey = text("cellKey"),
            extra = orNull("extra")?.let(::extra),
            emptyWords = textOrNull("emptyWords"),
            tapIcon = textOrNull("tapIcon")
                ?.let {
                    val sign = textOrNull("tapSign")?.let { s -> enumOf<TapSign>(s) }
                    TapIcon(IconId(it), enumOf(text("tapIconColour")), sign ?: TapSign.NONE)
                },
            card = orNull("card")?.jsonPrimitive?.int,
        )
    }

    private fun content(c: FieldContent): JsonObject = buildJsonObject {
        when (c) {
            is FieldContent.Values -> {
                put("type", "Values")
                put("name", name(c.name))
                put("icons", JsonArray(c.icons.map { JsonPrimitive(it.value) }))
                put("main", main(c.main))
                put("second", c.second?.let(::second) ?: JsonNull)
                put(
                    "nameProbe",
                    c.nameProbe?.let {
                        buildJsonObject {
                            put("main", it.main)
                            put("second", it.second)
                        }
                    } ?: JsonNull,
                )
                // Beside a zone bar alone (KE-206).
                c.widest?.let { put("widest", it) }
                c.bar?.let { put("bar", bar(it)) }
                c.mainRoom?.let { put("mainRoom", it) }
            }
            is FieldContent.Cards -> {
                put("type", "Cards")
                // An empty card is null (KE-221).
                put("cards", JsonArray(c.cards.map { it?.let(::content) ?: JsonNull }))
                put("focus", c.focus)
                c.sign?.let {
                    put("sign", it.name)
                    put("signLook", it.look.written)
                }
            }
            is FieldContent.Unset -> {
                put("type", "Unset")
                put("name", name(c.name))
                put("glyph", c.glyph.value)
                put("hint", c.hint)
                put("hintShort", c.hintShort)
            }
        }
    }

    private fun content(json: JsonElement): FieldContent = with(json.jsonObject) {
        when (val type = text("type")) {
            "Values" -> FieldContent.Values(
                name = name(getValue("name")),
                icons = getValue("icons").jsonArray.map { IconId(it.jsonPrimitive.content) },
                main = main(getValue("main")),
                second = orNull("second")?.let(::second),
                nameProbe = orNull("nameProbe")?.jsonObject?.let {
                    NameProbe(it.text("main"), it.textOrNull("second"))
                },
                widest = textOrNull("widest"),
                bar = orNull("bar")?.jsonObject?.let(::bar),
                mainRoom = textOrNull("mainRoom"),
            )
            "Cards" -> FieldContent.Cards(
                cards = getValue("cards").jsonArray.map { card ->
                    card.takeUnless { it is JsonNull }?.let { content(it) as FieldContent.Values }
                },
                focus = orNull("focus")?.jsonPrimitive?.int,
                sign = textOrNull("sign")?.let { RowSign(it, enumOf(text("signLook"))) },
            )
            "Unset" -> FieldContent.Unset(
                name = name(getValue("name")),
                glyph = IconId(text("glyph")),
                hint = text("hint"),
                hintShort = text("hintShort"),
            )
            else -> error("unknown content $type")
        }
    }

    private fun name(n: FieldName) = buildJsonObject {
        put("full", n.full)
        put("shorts", JsonArray(n.shorts.map(::JsonPrimitive)))
    }

    private fun bar(b: ZoneBar): JsonObject = buildJsonObject {
        put("kind", b.kind.written)
        put("of", b.of)
        b.now?.let { put("now", spot(it)) }
        b.average?.let { put("average", spot(it)) }
    }

    private fun bar(o: JsonObject) = ZoneBar(
        kind = enumOf(o.text("kind")),
        of = o.int("of"),
        now = o["now"]?.jsonObject?.let(::spot),
        average = o["average"]?.jsonObject?.let(::spot),
    )

    private fun spot(s: ZoneSpot): JsonObject = buildJsonObject {
        put("n", s.n)
        put("tenth", s.tenth)
    }

    private fun spot(o: JsonObject) = ZoneSpot(o.int("n"), o.int("tenth"))

    private fun name(json: JsonElement) = with(json.jsonObject) {
        FieldName(text("full"), getValue("shorts").jsonArray.map { it.jsonPrimitive.content })
    }

    private fun main(m: MainText): JsonObject = buildJsonObject {
        when (m) {
            is MainText.Text -> {
                put("type", "Text")
                put("text", m.text)
                put("live", m.live)
            }
            MainText.Dashes -> put("type", "Dashes")
            is MainText.Words -> {
                put("type", "Words")
                put("text", m.text)
            }
        }
    }

    private fun main(json: JsonElement): MainText = with(json.jsonObject) {
        when (val type = text("type")) {
            "Text" -> MainText.Text(text("text"), flag("live"))
            "Dashes" -> MainText.Dashes
            "Words" -> MainText.Words(text("text"))
            else -> error("unknown main $type")
        }
    }

    private fun second(s: Second): JsonObject = buildJsonObject {
        when (s) {
            is Second.Text -> {
                put("type", "Text")
                put("text", s.text)
                put("icon", s.icon?.value)
                put("live", s.live)
            }
            is Second.Zone -> {
                put("type", "Zone")
                put("n", s.n)
                put("of", s.of)
                put("kind", s.kind.written)
                put("word", s.word)
                put("icon", s.icon?.value)
                put("live", s.live)
                s.tenth?.let { put("tenth", it) }
            }
            is Second.Missing -> {
                put("type", "Missing")
                put("icon", s.icon?.value)
                if (s.zone) put("zone", true)
                if (!s.zones) put("zones", false)
            }
            is Second.Held -> {
                put("type", "Held")
                put("last", second(s.last))
            }
        }
    }

    private fun second(json: JsonElement): Second = with(json.jsonObject) {
        when (val type = text("type")) {
            "Text" -> Second.Text(text("text"), textOrNull("icon")?.let(::IconId), flag("live"))
            "Zone" -> Second.Zone(
                n = int("n"),
                of = int("of"),
                kind = enumOf(text("kind")),
                word = text("word"),
                icon = textOrNull("icon")?.let(::IconId),
                live = flag("live"),
                tenth = if ("tenth" in this) int("tenth") else null,
            )
            "Missing" -> Second.Missing(
                textOrNull("icon")?.let(::IconId), zone = "zone" in this, zones = "zones" !in this,
            )
            "Held" -> Second.Held(second(getValue("last")))
            else -> error("unknown second $type")
        }
    }

    private fun style(s: FieldStyle): JsonObject {
        require(s.secondaryRules == SecondaryRules.CURRENT) { "an example on other rules: $s" }
        return buildJsonObject {
            put("layout", s.layout.written)
            put("iconOrder", s.iconOrder.written)
            put("secondarySize", s.secondarySize)
            put("line", s.line.written)
            put("longNames", s.longNames.written)
            put("mainSize", s.mainSize.written)
            if (s.zoneBar) put("zoneBar", true)
            if (!s.zoneNumber) put("zoneNumber", false)
            if (!s.averageBar) put("averageBar", false)
            if (s.over1000) put("over1000", true)
            if (!s.barOneColour) put("barOneColour", false)
            if (s.zoneMain) put("zoneMain", true)
            if (!s.secondIcon) put("secondIcon", false)
            if (s.zonesAlike) put("zonesAlike", true)
            if (s.averageTitle != AverageTitle.OFF) {
                put("averageTitle", s.averageTitle.written)
                if (s.averageAsName) put("averageAsName", true)
            }
            put("dataIcons", s.dataIcons)
            put("lapAvgBar", s.lapAvgBar)
            put("secondaryFit", s.secondaryFit.written)
            put("secondaryFont", s.secondaryFont.written)
            put("mainBold", s.mainBold)
            put("secondBold", s.secondBold)
            s.inRows?.let { put("inRows", style(it)) }
        }
    }

    private fun style(o: JsonObject): FieldStyle = FieldStyle(
        layout = enumOf(o.text("layout")),
        iconOrder = enumOf(o.text("iconOrder")),
        secondarySize = o.int("secondarySize"),
        line = enumOf(o.text("line")),
        longNames = enumOf(o.text("longNames")),
        mainSize = enumOf(o.text("mainSize")),
        zoneBar = "zoneBar" in o,
        zoneNumber = "zoneNumber" !in o,
        averageBar = "averageBar" !in o,
        over1000 = "over1000" in o,
        barOneColour = "barOneColour" !in o,
        zoneMain = "zoneMain" in o,
        secondIcon = "secondIcon" !in o,
        zonesAlike = "zonesAlike" in o,
        averageTitle = o.textOrNull("averageTitle")?.let { enumOf(it) } ?: AverageTitle.OFF,
        averageAsName = "averageAsName" in o,
        dataIcons = o.flag("dataIcons"),
        lapAvgBar = o.flag("lapAvgBar"),
        secondaryFit = enumOf(o.text("secondaryFit")),
        secondaryFont = enumOf(o.text("secondaryFont")),
        mainBold = o.int("mainBold"),
        secondBold = o.int("secondBold"),
        inRows = o["inRows"]?.let { style(it.jsonObject) },
    )

    private fun palette(p: PaletteSpec) = buildJsonObject {
        put("theme", p.theme.written)
        put("colour", p.colour.value)
        put("highlight", p.highlight.written)
        put("zoneColours", p.zoneColours.written)
        put("zoneTint", p.zoneTint.written)
        put("mainTone", p.mainTone.written)
        if (!p.lastZones) put("lastZones", false)
        if (p.ground != Ground.PAGE) put("ground", p.ground.written)
    }

    private fun palette(o: JsonObject) = PaletteSpec(
        theme = enumOf(o.text("theme")),
        colour = ColourId(o.text("colour")),
        highlight = enumOf(o.text("highlight")),
        zoneColours = enumOf(o.text("zoneColours")),
        zoneTint = enumOf(o.text("zoneTint")),
        mainTone = enumOf(o.text("mainTone")),
        lastZones = "lastZones" !in o,
        ground = o.textOrNull("ground")?.let { enumOf<Ground>(it) } ?: Ground.PAGE,
    )

    private fun extra(e: FieldExtra) = buildJsonObject {
        when (e) {
            is FieldExtra.WindDial -> {
                put("type", "WindDial")
                put("deg", e.deg)
            }
            is FieldExtra.GearLadder -> {
                put("type", "GearLadder")
                put("cogs", e.cogs)
                put("current", e.current)
                put("mainPx", e.mainPx)
            }
        }
    }

    private fun extra(json: JsonElement): FieldExtra = with(json.jsonObject) {
        when (val type = text("type")) {
            "WindDial" -> FieldExtra.WindDial(getValue("deg").jsonPrimitive.double)
            "GearLadder" -> FieldExtra.GearLadder(int("cogs"), int("current"), int("mainPx"))
            else -> error("unknown extra $type")
        }
    }
}

/** An enum constant as a fixture writes it: `MAIN_FIRST` is `main_first`. */
val Enum<*>.written: String get() = name.lowercase()

/** The constant of [E] written as [text]. */
inline fun <reified E : Enum<E>> enumOf(text: String): E =
    enumValues<E>().firstOrNull { it.written == text } ?: error("no ${E::class.simpleName} $text")

internal fun JsonObject.orNull(key: String): JsonElement? = get(key)?.takeUnless { it is JsonNull }

internal fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content

internal fun JsonObject.textOrNull(key: String): String? = orNull(key)?.jsonPrimitive?.content

internal fun JsonObject.int(key: String): Int = getValue(key).jsonPrimitive.int

internal fun JsonObject.flag(key: String): Boolean =
    getValue(key).jsonPrimitive.content.toBooleanStrict()
