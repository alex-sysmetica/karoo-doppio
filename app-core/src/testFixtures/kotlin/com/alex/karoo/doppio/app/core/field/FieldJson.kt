package com.alex.karoo.doppio.app.core.field

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * How the field recording writes a case's parts, in the keys [FixtureLoader] reads (format 2).
 * Enums in lower case. A style's Secondary size is its step on the rider's rules, −3 … 3.
 */
object FieldJson {
    fun style(s: FieldStyle): JsonObject {
        require(s.secondaryRules == SecondaryRules.CURRENT) { "a case on other rules: $s" }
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
        }
    }

    fun env(e: FieldEnv): JsonObject = buildJsonObject {
        put("cardsOff", e.cardsOff)
        put("align", e.align.written)
        put(
            "extra",
            when (val x = e.extra) {
                null -> JsonNull
                is FieldExtra.WindDial -> buildJsonObject {
                    put("type", "WindDial")
                    put("deg", x.deg)
                }
                is FieldExtra.GearLadder -> buildJsonObject {
                    put("type", "GearLadder")
                    put("cogs", x.cogs)
                    put("current", x.current)
                    put("mainPx", x.mainPx)
                }
            },
        )
    }

    fun palette(p: PaletteSpec): JsonObject = buildJsonObject {
        put("colour", p.colour.value)
        put("highlight", p.highlight.written)
        put("zoneColours", p.zoneColours.written)
        put("zoneTint", p.zoneTint.written)
        put("mainTone", p.mainTone.written)
        if (!p.lastZones) put("lastZones", false)
    }

    fun content(c: FieldContent): JsonObject = buildJsonObject {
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
                c.widest?.let { put("widest", it) }
                c.bar?.let { put("bar", bar(it)) }
                c.mainRoom?.let { put("mainRoom", it) }
            }
            is FieldContent.Cards -> {
                put("type", "Cards")
                put("cards", JsonArray(c.cards.map { it?.let(::content) ?: JsonNull }))
                put("focus", c.focus)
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

    fun second(s: Second): JsonObject = buildJsonObject {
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
                s.chip?.let { put("chip", second(it)) }
                if (!s.zones) put("zones", false)
            }
            is Second.Held -> {
                put("type", "Held")
                put("last", second(s.last))
            }
        }
    }

    private fun bar(b: ZoneBar) = buildJsonObject {
        fun spot(key: String, spot: ZoneSpot?) = spot?.let {
            put(
                key,
                buildJsonObject {
                    put("n", it.n)
                    put("tenth", it.tenth)
                },
            )
        }
        put("kind", b.kind.written)
        put("of", b.of)
        spot("now", b.now)
        spot("average", b.average)
    }

    private fun name(n: FieldName) = buildJsonObject {
        put("full", n.full)
        put("shorts", JsonArray(n.shorts.map(::JsonPrimitive)))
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
                if (m.yields) put("yields", true)
            }
        }
    }

    private val Enum<*>.written: String get() = name.lowercase()
}
