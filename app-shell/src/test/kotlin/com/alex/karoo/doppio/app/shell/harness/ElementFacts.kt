package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.model.ColourId
import com.alex.karoo.doppio.app.core.model.PictureId
import com.alex.karoo.doppio.app.shell.CaptureCard
import com.alex.karoo.doppio.app.shell.CaptureStage
import com.alex.karoo.doppio.app.shell.CodeSteps
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.FieldStage
import com.alex.karoo.doppio.app.shell.IconLeads
import com.alex.karoo.doppio.app.shell.LinkMotion
import com.alex.karoo.doppio.app.shell.NightCard
import com.alex.karoo.doppio.app.shell.NoticePreview
import com.alex.karoo.doppio.app.shell.PictureCard
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.Card
import com.alex.karoo.doppio.ui.CardKind
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.ChipBand
import com.alex.karoo.doppio.ui.Divider
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.KeyTabs
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionGroup
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.Qr
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.Swatch
import com.alex.karoo.doppio.ui.SwitchBox
import com.alex.karoo.doppio.ui.Tabs
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.VersionLabel

// What ScreenParity compares of an element beside its id, rect, `fixed` and spoken text, as named
// facts on both sides, in the fixture's words (LineWriter's). A fact the fixture does not have is
// not compared.

/** The facts of an element of the fixture. */
internal fun ElementLine.facts(): Map<String, Any?> = buildMap {
    // The class `onbp` only gives a field on the drafting paper the shadow of a card.
    put("type", type.removeSuffix(".onbp"))
    put("text", text)
    selected?.let { put("selected", it) }
    if (type in setOf("opt", "row", "row.action", "switch", "switch.srow")) put("enabled", enabled)
    on?.let { put("on", it) }
    if (type == "sect") put("open", open)
    if (type in PICTURED) put("picture", picture)
    scale?.let { put("scale", it) }
    if (type.startsWith("cell") && type != "cells") {
        put("rotationDeg", rotationDeg ?: 0.0)
        put("shadow", type.endsWith(".onbp"))
    }
    count?.let { put("count", it) }
    current?.let { put("current", it) }
    stripX?.let { put("stripX", it) }
    if (isPlainText(type)) put("align", align)
    if (type == "sw" || type == "row" || type == "row.action") put("swatch", swatch)
    if (rows.isNotEmpty()) put("rows", rows)
    drawnIcons?.let { put("drawnIcons", it) }
    if (type.startsWith("pillok")) put("isStatic", true)
    if (type == "bp") put("inner", "${id.id}.inner".takeIf { f.isNotEmpty() })
    if (type == "opt") put("lead", "${id.id}.lead".takeIf { drawnIcons != null })
    if (type == "keytabs") put("tabs", tabs)
    if (type in TAGGED) put("tagAt", tagAt)
    shot?.let { put("shot", it) }
    if (type == "notice") put("notice", notice?.let { Triple(it.colour, it.selected, it.cards) })
}

/** The types whose elements have a picture. */
private val PICTURED = setOf("illus", "illus.r", "step", "voice", "rider", "night")

/** The types whose elements can have a tag. */
private val TAGGED = setOf("row", "opt", "card", "democ")

/** The facts of an element of the app, in the fixture's words. */
internal fun Element.facts(): Map<String, Any?> = when (this) {
    is TitleBar -> facts("bar", listOf(text))
    is Text -> facts(textType(style), lines, "align" to align)
    is VersionLabel -> facts("ver", listOf(text))
    is Dots -> facts("dots", emptyList(), "count" to count, "current" to current)
    is Pill -> facts(
        when {
            side == PillSide.BACK -> "pillb"
            tone == PillTone.PICTURE -> "pillok.pill-ground"
            else -> "pillok"
        },
        if (showWord) listOf(word) else emptyList(),
        "isStatic" to isStatic,
    )
    is SkipPill -> facts("link.pill", listOf(word))
    is Link -> facts("link", listOf(text))
    is Tape -> facts("tape", listOf(text))
    is Picture -> facts(
        when (radius) {
            0 -> "illus"
            PICTURE_RADIUS -> "illus.r"
            else -> "a picture with a radius of $radius px"
        },
        emptyList(),
        "picture" to picture.line(animated),
    )
    is Qr -> facts("illus.r.qr", emptyList())
    is Callout -> facts("callout", listOf(title) + sub)
    is Step -> facts(
        "step", listOf(n.toString()) + lines, "picture" to picture?.line(animated = false),
    )
    is MarkText -> facts("mark.${look.name.lowercase()}", lines)
    is Card -> facts(
        if (kind == CardKind.HINT) "hint" else "news",
        listOfNotNull(version) + title + listOfNotNull(badge) + lines.flatten() +
            listOfNotNull(more),
    )
    is Row -> rowFacts()
    is SwitchBox ->
        facts("switch", title + toggleWord, "enabled" to enabled, "on" to on)
    is Segmented -> facts("seg", emptyList())                // its options: ScreenParity
    is Option -> facts(
        "opt", title + sub + sample + listOfNotNull(tag?.text),
        "selected" to selected, "enabled" to enabled, "lead" to lead?.id?.id,
        "drawnIcons" to (lead as? IconLeads)?.icons?.map { it.id }, "tagAt" to tag?.at,
    )
    is OptionGroup -> facts("group", emptyList())
    is ChipBand -> facts("chips", emptyList())
    is Divider -> facts("divider", emptyList())
    is Chip -> facts(
        if (isClear) "chip.x" else "chip", emptyList(), "selected" to picked, "stripX" to stripX,
    )
    is Swatch -> facts(
        "sw", listOf(name), "selected" to selected, "swatch" to ColourId(colour.name),
    )
    is Panel -> facts(
        "bp", emptyList(), "inner" to inner?.id?.id,
        "scale" to ((inner as? Field)?.scale ?: (inner as? FieldStage)?.scale),
    )
    is Field -> facts(
        "cell", emptyList(), "scale" to scale, "rotationDeg" to rotationDeg, "shadow" to shadow,
    )
    is FieldPair -> facts("cells", emptyList(), "scale" to scale)
    is FieldOptionCard -> facts(
        if (tickAt == TickAt.CORNER) "preset" else "preset.oc", caption,
        "selected" to selected, "scale" to scale,
    )
    is FieldCard -> facts(
        when (previewW) {
            CARD_PREVIEW_W -> "card"
            DEMO_PREVIEW_W -> "democ"
            else -> "a card with a preview of $previewW px"
        },
        title + sub + tags.map { it.text },
        "selected" to selected, "tagAt" to tags.firstOrNull()?.at,
    )
    is KeyTabs -> facts("keytabs", emptyList(), "tabs" to Tabs(up, down))
    is NoticePreview -> facts(
        "notice", caption, "notice" to Triple(colour, selected, cards),
    )
    is PictureCard -> facts(
        when (pictureH) {
            VOICE_PICTURE_H -> "voice"
            RIDER_PICTURE_H -> "rider"
            else -> "a card with a picture $pictureH px high"
        },
        name + examples.flatten(),
        "selected" to selected, "picture" to picture.line(animated = false),
    )
    is NightCard -> facts(
        "night", name + line + label,
        "selected" to selected, "picture" to picture.line(animated = false),
    )
    is CaptureCard -> facts(
        "shot", listOfNotNull(length, label), "shot" to ShotLine(capture, picked, null, null),
    )
    is CaptureStage -> facts(
        "stage", listOfNotNull(length), "on" to animated,
        "shot" to ShotLine(capture, playing, before, after),
    )
    is CodeSteps -> facts("steps", emptyList(), "count" to count, "current" to current)
    is LinkMotion -> facts("motion", emptyList(), "on" to animated)
    is ZoneRows -> facts(
        "zones", rows.map { it.label },
        "rows" to rows.map { row ->
            ZoneRowLine(
                row.kind, row.of, row.perLine, sizePx,
                bar = row.bars.firstOrNull()?.let { it.w to it.h },
                bars = row.bars.joinToString(" ") { "${it.now.n}" },
            )
        },
    )
    else -> facts(this::class.java.simpleName, emptyList())
}

private fun Row.rowFacts(): Map<String, Any?> = when (kind) {
    RowKind.NAV, RowKind.STATIC, RowKind.ACTION -> facts(
        if (kind == RowKind.ACTION) "row.action" else "row", title + sub + listOfNotNull(tag?.text),
        "enabled" to (kind != RowKind.STATIC), "swatch" to swatch?.let { ColourId(it.name) },
        "tagAt" to tag?.at,
    )
    RowKind.SWITCH -> facts(
        "switch.srow", title + sub + listOfNotNull(toggleWord),
        "enabled" to enabled, "on" to on,
    )
    RowKind.SECTION -> facts("sect", title + sub + listOfNotNull(count), "open" to open)
}

private fun facts(type: String, text: List<String>, vararg more: Pair<String, Any?>) =
    mapOf("type" to type, "text" to text) + more

private fun PictureRef.line(animated: Boolean) =
    PictureLine(PictureId(name), tint?.let { ColourId(it.name) }, animated, version)

/** The example fields an element shows, in order. */
internal fun Element.shots(): List<FieldShot> = when (this) {
    is Field -> listOf(shot)
    is FieldStage -> listOf(shot)
    is FieldPair -> listOf(a, b)
    is FieldOptionCard -> fields
    is FieldCard -> listOf(field)
    is Panel -> inner?.shots().orEmpty()
    else -> emptyList()
}

/** The facts of the app's shot. A value that is not live, or no value, is named as such. */
internal fun shotFacts(shot: FieldShot): Map<String, Any?> {
    val content = shot.content
    val values = content as? FieldContent.Values
    return mapOf(
        "content" to when (content) {
            null -> "the empty cup"
            is FieldContent.Values -> "values"
            is FieldContent.Unset -> "the unset tile"
            is FieldContent.Cards -> "cards"
        },
        "cards" to (content as? FieldContent.Cards),
        "card" to shot.card,
        "emptyWords" to shot.emptyWords,
        "name" to values?.name,
        "icons" to values?.icons,
        "mainText" to when (val main = values?.main) {
            is MainText.Text -> if (main.live) main.text else main.toString()
            null -> null
            else -> main.toString()
        },
        "second" to when (val second = values?.second) {
            is Second.Text -> if (second.live) second.text else second.toString()
            is Second.Zone ->
                if (second.live) {
                    "zone ${second.n} of ${second.of}, ${second.kind}, ${second.word}"
                } else {
                    second.toString()
                }
            null -> null
            else -> second.toString()
        },
        "secondIcon" to when (val second = values?.second) {
            is Second.Text -> second.icon
            is Second.Zone -> second.icon
            is Second.Missing -> second.icon
            is Second.Held, null -> null
        },
        "extra" to shot.extra,
        "tapIcon" to shot.tapIcon,
        "style" to shot.style,
        "palette" to shot.palette,
        "cellKey" to shot.cellKey,
        "nameProbe" to values?.nameProbe,
        "unset" to (content as? FieldContent.Unset),
    )
}
