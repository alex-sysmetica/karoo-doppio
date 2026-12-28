package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.model.IconId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/**
 * The JSON form of a [FieldPlan], and the only Kotlin reader of the op schema of
 * `plans.jsonl.gz`.
 *
 * An op is an object: `op` (the name of the [DrawOp] class), its fields by their Kotlin names, and
 * `role`, the name of the [ColourRole] or, for the role of one zone, an object with `type`, `n`,
 * `of` and `kind`. Enum texts are lower case. Whole numbers have no decimal point. A glyph's
 * `face` is written only when it is not the value face, and its `stroke` only when it is above
 * 0; a reader takes the value face and 0 when they are left out. So are a box's `upTo` and `line`,
 * where the whole box is filled.
 *
 * The recorded files add `hex` to each op. [encode] has no colours: it writes `w`, `h`,
 * `headerBandPx`, `ops`, and the fit as `out`, with the keys of `fits.jsonl.gz`.
 */
object PlanJson {
    fun encode(plan: FieldPlan): String = encoded(plan).toString()

    private fun encoded(plan: FieldPlan): JsonObject = buildJsonObject {
        put("w", plan.w)
        put("h", plan.h)
        put("headerBandPx", plan.headerBandPx)
        put("ops", buildJsonArray { plan.ops.forEach { add(encode(it)) } })
        put("out", encode(plan.fit))
        // Only a specialty field has cards: any other plan stays as it was recorded.
        if (plan.cards.isNotEmpty()) {
            put(
                "cards",
                buildJsonArray {
                    plan.cards.forEach { card ->
                        add(
                            buildJsonObject {
                                put("x", card.x)
                                if (card.alpha < 1) put("alpha", card.alpha)
                                if (card.y != 0) put("y", card.y)
                                if (card.scale != 1.0) put("scale", card.scale)
                                put("plan", encoded(card.plan))
                            },
                        )
                    }
                },
            )
        }
    }

    /** The ops of a JSON array in the schema above. An op's `hex` is left out. */
    fun decodeOps(json: String): List<DrawOp> = decodeOps(Json.parseToJsonElement(json).jsonArray)

    internal fun decodeOps(ops: JsonArray): List<DrawOp> = ops.map { decodeOp(it.jsonObject) }

    private fun encode(fit: FitInfo): JsonObject = buildJsonObject {
        put("m", fit.main)
        put("s", fit.second)
        put("secText", JsonPrimitive(fit.secondText))
        put("step", fit.step)
        put("stepDown", fit.stepDown)
        put("secondBaseline", fit.secondBaseline)
        put("labelTop", fit.labelTop)
        put("iconY", fit.iconY)
        put("name", JsonPrimitive(fit.name))
        put("nameSize", fit.nameSize)
        put("same", fit.sameSize)
    }

    private fun encode(op: DrawOp): JsonObject = buildJsonObject {
        when (op) {
            is DrawOp.Glyph -> {
                name("Glyph")
                put("ch", JsonPrimitive(op.ch.toString()))
                put("x", op.x)
                put("baseline", op.baseline)
                put("size", op.size)
                put("scaleY", op.scaleY)
                // The value face is the default: only another face is written.
                if (op.face != Face.VALUE) put("face", JsonPrimitive(op.face.name.lowercase()))
                // No outline is the default: only a glyph with a stroke has one.
                if (op.stroke > 0.0) put("stroke", op.stroke)
                put("role", encode(op.role))
            }
            is DrawOp.Line -> {
                name("Line")
                put("text", JsonPrimitive(op.text))
                put("x", op.x)
                put("baseline", op.baseline)
                put("size", op.size)
                put("face", JsonPrimitive(op.face.name.lowercase()))
                put("outline", op.outline)
                // Upright is the default: only a turned line says so.
                if (op.turnDeg != 0.0) put("turnDeg", op.turnDeg)
                put("role", encode(op.role))
            }
            is DrawOp.Box -> {
                name("Box")
                put("l", op.l)
                put("t", op.t)
                put("r", op.r)
                put("b", op.b)
                put("radius", op.radius)
                put("alpha", op.alpha)
                op.upTo?.let { put("upTo", it) }
                if (op.line > 0.0) put("line", op.line)
                put("role", encode(op.role))
            }
            is DrawOp.Poly -> {
                name("Poly")
                put("pts", encode(op.pts))
                put("role", encode(op.role))
            }
            is DrawOp.Icon -> {
                name("Icon")
                put("id", JsonPrimitive(op.id.value))
                put("x", op.x)
                put("y", op.y)
                put("box", op.box)
                put("role", encode(op.role))
            }
            is DrawOp.Arc -> {
                name("Arc")
                put("cx", op.cx)
                put("cy", op.cy)
                put("r", op.r)
                put("startDeg", op.startDeg)
                put("sweepDeg", op.sweepDeg)
                put("width", op.width)
                put("role", encode(op.role))
            }
            is DrawOp.Stroke -> {
                name("Stroke")
                put("pts", encode(op.pts))
                put("width", op.width)
                put("round", JsonPrimitive(op.round))
                put("role", encode(op.role))
            }
        }
    }

    private fun decodeOp(o: JsonObject): DrawOp {
        val role = decodeRole(o.getValue("role"))
        return when (val op = o.text("op")) {
            "Glyph" -> DrawOp.Glyph(
                ch = o.text("ch").single(),
                x = o.num("x"),
                baseline = o.num("baseline"),
                size = o.num("size"),
                role = role,
                scaleY = o.num("scaleY"),
                face = if ("face" in o) o.enum<Face>("face") else Face.VALUE,
                stroke = if ("stroke" in o) o.num("stroke") else 0.0,
            )
            "Line" -> DrawOp.Line(
                text = o.text("text"),
                x = o.num("x"),
                baseline = o.num("baseline"),
                size = o.num("size"),
                face = o.enum<Face>("face"),
                role = role,
                outline = o.num("outline"),
                turnDeg = if ("turnDeg" in o) o.num("turnDeg") else 0.0,
            )
            "Box" -> DrawOp.Box(
                l = o.num("l"),
                t = o.num("t"),
                r = o.num("r"),
                b = o.num("b"),
                radius = o.num("radius"),
                role = role,
                alpha = o.num("alpha"),
                upTo = if ("upTo" in o) o.num("upTo") else null,
                line = if ("line" in o) o.num("line") else 0.0,
            )
            "Poly" -> DrawOp.Poly(o.nums("pts"), role)
            "Icon" -> DrawOp.Icon(
                id = IconId(o.text("id")),
                x = o.num("x"),
                y = o.num("y"),
                box = o.num("box"),
                role = role,
            )
            "Arc" -> DrawOp.Arc(
                cx = o.num("cx"),
                cy = o.num("cy"),
                r = o.num("r"),
                startDeg = o.num("startDeg"),
                sweepDeg = o.num("sweepDeg"),
                width = o.num("width"),
                role = role,
            )
            "Stroke" -> DrawOp.Stroke(o.nums("pts"), o.num("width"), role, o.bool("round"))
            else -> throw IllegalArgumentException("PlanJson: no op $op")
        }
    }

    /** The roles without a field, by their names. */
    private val PLAIN_ROLES: Map<String, ColourRole> = mapOf(
        "Text" to ColourRole.Text,
        "Name" to ColourRole.Name,
        "MainIcon" to ColourRole.MainIcon,
        "SingleIcon" to ColourRole.SingleIcon,
        "IdleIcon" to ColourRole.IdleIcon,
        "TapIconText" to ColourRole.TapIcon(TapIconColour.TEXT),
        "TapIconGrey" to ColourRole.TapIcon(TapIconColour.GREY),
        "TapIconColour" to ColourRole.TapIcon(TapIconColour.COLOUR),
        "Secondary" to ColourRole.Secondary,
        "Cell" to ColourRole.Cell,
        "CardEdge" to ColourRole.CardEdge,
        "Sign" to ColourRole.Sign,
        "SignRim" to ColourRole.SignRim,
        "SignInk" to ColourRole.SignInk,
        "SignHills" to ColourRole.SignHills,
        "DialTrack" to ColourRole.DialTrack,
        "UnsetInk" to ColourRole.UnsetInk,
        "ZoneOff" to ColourRole.ZoneOff,
        "ZoneAverage" to ColourRole.ZoneAverage,
    )

    private fun encode(role: ColourRole): JsonElement = when (role) {
        is ColourRole.ZoneFill -> zoneRole("ZoneFill", role.n, role.of, role.kind)
        is ColourRole.ZoneRim -> zoneRole("ZoneRim", role.n, role.of, role.kind)
        is ColourRole.ZoneInk -> zoneRole("ZoneInk", role.n, role.of, role.kind)
        is ColourRole.ZoneRest -> zoneRole("ZoneRest", role.n, role.of, role.kind)
        is ColourRole.ZoneEdge -> zoneRole("ZoneEdge", role.n, role.of, role.kind)
        else -> JsonPrimitive(PLAIN_ROLES.entries.first { it.value == role }.key)
    }

    private fun zoneRole(type: String, n: Int, of: Int, kind: ZoneKind) = buildJsonObject {
        put("type", JsonPrimitive(type))
        put("n", n)
        put("of", of)
        put("kind", JsonPrimitive(kind.name.lowercase()))
    }

    private fun decodeRole(role: JsonElement): ColourRole {
        if (role is JsonPrimitive) {
            return requireNotNull(PLAIN_ROLES[role.content]) { "PlanJson: no role $role" }
        }
        val o = role.jsonObject
        val n = o.int("n")
        val of = o.int("of")
        val kind = o.enum<ZoneKind>("kind")
        return when (val type = o.text("type")) {
            "ZoneFill" -> ColourRole.ZoneFill(n, of, kind)
            "ZoneRim" -> ColourRole.ZoneRim(n, of, kind)
            "ZoneInk" -> ColourRole.ZoneInk(n, of, kind)
            "ZoneRest" -> ColourRole.ZoneRest(n, of, kind)
            "ZoneEdge" -> ColourRole.ZoneEdge(n, of, kind)
            else -> throw IllegalArgumentException("PlanJson: no role $type")
        }
    }

    private fun encode(pts: List<Double>) = buildJsonArray { pts.forEach { add(number(it)) } }

    private fun JsonObjectBuilder.name(op: String) {
        put("op", JsonPrimitive(op))
    }

    private fun JsonObjectBuilder.put(key: String, value: Number?) {
        put(key, value?.let { number(it.toDouble()) } ?: JsonNull)
    }

    private fun number(value: Double): JsonPrimitive {
        val whole = value.toLong()
        return if (whole.toDouble() == value) JsonPrimitive(whole) else JsonPrimitive(value)
    }
}
