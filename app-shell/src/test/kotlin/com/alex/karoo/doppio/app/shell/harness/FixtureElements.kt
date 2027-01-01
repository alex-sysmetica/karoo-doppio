package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.CaptureCard
import com.alex.karoo.doppio.app.shell.CaptureStage
import com.alex.karoo.doppio.app.shell.CodeSteps
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.IconLead
import com.alex.karoo.doppio.app.shell.IconLeads
import com.alex.karoo.doppio.app.shell.LinkMotion
import com.alex.karoo.doppio.app.shell.NightCard
import com.alex.karoo.doppio.app.shell.PictureCard
import com.alex.karoo.doppio.app.shell.Samples
import com.alex.karoo.doppio.app.shell.ZoneRowSpec
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.gen.QrMatrixGen
import com.alex.karoo.doppio.app.shell.record.LineWriter
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ArrowDir
import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.Card
import com.alex.karoo.doppio.ui.CardKind
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.ChipBand
import com.alex.karoo.doppio.ui.Divider
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.KeyTabs
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.MarkLook
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionGroup
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.PictureRef
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.Qr
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.Swatch
import com.alex.karoo.doppio.ui.SwitchBox
import com.alex.karoo.doppio.ui.Tag
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.VersionLabel

// The way from a fixture line to the app's own elements, for FixtureScreen. What a line does not
// hold (a row's icon, an arrow's side, the padding of a pair, the word of a pill without text) is
// a neutral value: neither the engine nor ScreenParity reads it. The words are LineWriter's.

/** The elements of a line, without the options of a segmented control: they are in its box. */
internal fun ScreenLine.toElements(ctx: BuildCtx): List<Element> =
    elements.filter { it.type != "segopt" }.map { toElement(it, ctx) }

/** Where an element of the app must sit: the recorded rect. */
internal fun ScreenLine.rectOf(e: ElementLine): RectPx = e.rect

private val TEXT_STYLES: Map<String, TextStyle> =
    LineWriter.TEXT_TYPES.entries.associate { (style, type) -> type to style }

/** The fixture's type of a [Text] in this style. */
internal fun textType(style: TextStyle): String = LineWriter.TEXT_TYPES.getValue(style)

/** Whether a [Text] draws an element of the fixture's [type]. */
internal fun isPlainText(type: String): Boolean = type in TEXT_STYLES

private fun ScreenLine.toElement(e: ElementLine, ctx: BuildCtx): Element {
    val id = e.id
    val rect = rectOf(e)
    val spoken = e.spoken
    val shots = e.f
    fun flag(value: Boolean?, name: String) = value ?: error("$where.${id.id} has no $name")
    val parts: Parts by lazy { e.parts ?: error("$where.${id.id} has no parts") }
    TEXT_STYLES[e.type]?.let {
        return Text(id, rect, e.fixed, it, e.text, e.align, spoken = spoken)
    }
    return when (e.type) {
        "bar" -> TitleBar(id, rect, e.fixed, e.text.single(), spoken)
        "pillb", "pillok", "pillok.pill-ground" -> Pill(
            id, rect, e.fixed,
            side = if (e.type == "pillb") PillSide.BACK else PillSide.ACTION,
            word = e.text.singleOrNull().orEmpty(),
            showWord = e.text.isNotEmpty(),
            icon = if (e.type == "pillb") MarkIds.BACK else MarkIds.NEXT,
            isStatic = e.type != "pillb",
            tone = if (e.type == "pillok.pill-ground") PillTone.PICTURE else PillTone.ACTION,
            spoken = spoken,
        )
        "link.pill" -> SkipPill(id, rect, e.fixed, e.text.single(), spoken)
        "link" -> Link(id, rect, e.fixed, e.text.single(), spoken)
        "ver" -> VersionLabel(id, rect, e.fixed, e.text.single(), spoken)
        "tape" -> Tape(id, rect, e.fixed, e.text.single(), angleDeg = 0.0, spoken)
        "dots" -> Dots(id, rect, e.fixed, e.count ?: 0, e.current ?: 0, spoken = spoken)
        "illus", "illus.r" -> {
            val picture = e.picture ?: error("$where.${id.id} has no picture")
            val radius = if (e.type == "illus") 0 else PICTURE_RADIUS
            Picture(id, rect, e.fixed, picture.ref(), radius, picture.animated, spoken)
        }
        "illus.r.qr" -> Qr(id, rect, e.fixed, QrMatrixGen.rows, spoken)
        "cell", "cell.onbp" -> Field(
            id, rect, e.fixed, shots.single(), e.scale ?: 1.0, e.rotationDeg ?: 0.0,
            shadow = e.type == "cell.onbp", spoken = spoken,
        )
        "cells" -> FieldPair(
            id, rect, e.fixed, shots[0], shots[1], e.scale ?: 1.0, pad = 0, loop = null, spoken,
        )
        "bp" -> Panel(id, rect, e.fixed, innerOf(e, shots, ctx), spoken)
        "callout" ->
            Callout(id, rect, e.fixed, ArrowDir.LEFT, e.text.first(), e.text.drop(1), spoken)
        "step" -> Step(
            id, rect, e.fixed, e.text.first().toInt(), e.picture?.ref(), e.text.drop(1), spoken,
        )
        "mark.list", "mark.alone", "mark.tag" -> MarkText(
            id, rect, e.fixed, mark = MarkIds.TICK,
            look = MarkLook.valueOf(e.type.substringAfter('.').uppercase()), lines = e.text,
            spoken = spoken,
        )
        "hint", "news" -> Card(
            id, rect, e.fixed, if (e.type == "hint") CardKind.HINT else CardKind.NEWS,
            title = parts.title, lines = parts.lines, version = parts.version,
            badge = parts.badge, more = parts.more, spoken = spoken,
        )
        "row", "row.action" -> Row(
            id, rect, e.fixed,
            when {
                e.type == "row.action" -> RowKind.ACTION
                e.enabled -> RowKind.NAV
                else -> RowKind.STATIC
            },
            icon = null, swatch = e.swatch?.ref(), title = parts.title, sub = parts.sub,
            on = null, toggleWord = null, count = null, open = null, spoken = spoken,
            tag = tag(e),
        )
        "switch.srow" -> Row(
            id, rect, e.fixed, RowKind.SWITCH,
            icon = null, swatch = null, title = parts.title, sub = parts.sub,
            on = e.on, toggleWord = parts.toggleWord, count = null, open = null,
            enabled = e.enabled, spoken = spoken,
        )
        "sect" -> Row(
            id, rect, e.fixed, RowKind.SECTION,
            icon = null, swatch = null, title = parts.title, sub = parts.sub,
            on = null, toggleWord = null, count = parts.count, open = e.open,
            spoken = spoken,
        )
        "switch" -> SwitchBox(
            id, rect, e.fixed, parts.title, flag(e.on, "on"), e.enabled, e.text.last(), spoken,
        )
        "seg" -> {
            val options = options(e)
            Segmented(
                id, rect, e.fixed,
                options = options.map { it.text.single() },
                selected = options.indexOfFirst { it.selected == true },
                widths = options.map { it.rect.w },
                spoken = spoken,
            )
        }
        "opt" -> Option(
            id, rect, e.fixed,
            variant = if (e.drawnIcons == null) OptionVariant.LANGUAGE else OptionVariant.VALUE,
            title = parts.title,
            sub = parts.sub,
            lead = e.drawnIcons?.let { icons ->
                IconLeads(
                    ElementId("${id.id}.lead"), rect, false, icons.map(::anyRole), palette(ctx),
                )
            },
            flag = null,
            sample = parts.sample,
            selected = flag(e.selected, "selected"),
            enabled = e.enabled,
            spoken = spoken,
            tag = tag(e),
        )
        "preset", "preset.oc" -> FieldOptionCard(
            id, rect, e.fixed, shots, e.text,
            if (e.type == "preset") TickAt.CORNER else TickAt.BY_NAME,
            flag(e.selected, "selected"), e.scale ?: 1.0, spoken,
        )
        "card", "democ" -> FieldCard(
            id, rect, e.fixed, shots.single(), title = parts.title, sub = parts.sub,
            chevron = false, previewW = if (e.type == "card") CARD_PREVIEW_W else DEMO_PREVIEW_W,
            selected = e.selected == true, spoken = spoken, tags = tags(e),
        )
        "sw" -> Swatch(
            id, rect, e.fixed, (e.swatch ?: error("$where.${id.id} has no swatch")).ref(),
            e.text.single(), flag(e.selected, "selected"), spoken,
        )
        "group" -> OptionGroup(id, rect, e.fixed, spoken)
        "chips" -> ChipBand(id, rect, e.fixed, spoken)
        "divider" -> Divider(id, rect, e.fixed, spoken)
        "chip", "chip.x" -> {
            val stripX = e.stripX ?: error("$where.${id.id} has no stripX")
            Chip(
                id, rect.copy(x = (stripX - ctx.view.stripScroll).toDouble()), e.fixed,
                slot = null, isClear = e.type == "chip.x", picked = flag(e.selected, "selected"),
                stripX, spoken,
            )
        }
        "keytabs" -> {
            val tabs = e.tabs ?: error("$where.${id.id} has no tabs")
            KeyTabs(id, rect, e.fixed, tabs.up, tabs.down, spoken)
        }
        "notice" -> (e.notice ?: error("$where.${id.id} has no notice"))
            .copy(rect = rect, fixed = e.fixed, caption = e.text, spoken = spoken)
        "voice", "rider" -> PictureCard(
            id, rect, e.fixed,
            picture = (e.picture ?: error("$where.${id.id} has no picture")).ref(),
            pictureH = if (e.type == "voice") VOICE_PICTURE_H else RIDER_PICTURE_H,
            name = parts.title,
            examples = parts.lines,
            selected = flag(e.selected, "selected"),
            spoken = spoken,
        )
        "night" -> NightCard(
            id, rect, e.fixed,
            picture = (e.picture ?: error("$where.${id.id} has no picture")).ref(),
            name = parts.title,
            line = parts.sub,
            label = parts.lines.single(),
            selected = flag(e.selected, "selected"),
            spoken = spoken,
        )
        "shot" -> {
            val shot = e.shot ?: error("$where.${id.id} has no capture")
            val length = e.text.firstOrNull { ':' in it && ',' !in it }
            val label = e.text.lastOrNull { it != length }
            CaptureCard(id, rect, e.fixed, shot.capture, length, label, shot.picked, spoken)
        }
        "stage" -> {
            val shot = e.shot ?: error("$where.${id.id} has no capture")
            CaptureStage(
                id, rect, e.fixed, shot.capture, e.text.singleOrNull(), shot.before, shot.after,
                playing = shot.picked == true, animated = e.on == true, spoken = spoken,
            )
        }
        "steps" -> CodeSteps(id, rect, e.fixed, e.current ?: 0, e.count ?: 0, spoken)
        "motion" -> LinkMotion(id, rect, e.fixed, flag(e.on, "on"), spoken)
        "zones" -> ZoneRows(
            id, rect, e.fixed,
            rows = e.rows.mapIndexed { i, row ->
                val bars = row.bar?.let { (w, h) ->
                    row.bars.split(" ").map {
                        Samples.bar(ctx, row.kind, it.toInt(), row.of, w, h)
                    }
                }
                ZoneRowSpec(
                    e.text[i], row.kind, row.of, row.perLine,
                    chips = emptyList(),
                    bars = bars.orEmpty(),
                )
            },
            sizePx = e.rows.first().sizePx,
            spoken = spoken,
        )
        else -> error("$where.${id.id} has the type ${e.type}, which no element of the app has")
    }
}

internal const val PICTURE_RADIUS = LineWriter.PICTURE_RADIUS
internal const val CARD_PREVIEW_W = LineWriter.CARD_PREVIEW_W
internal const val DEMO_PREVIEW_W = LineWriter.DEMO_PREVIEW_W
internal const val VOICE_PICTURE_H = LineWriter.VOICE_PICTURE_H
internal const val RIDER_PICTURE_H = LineWriter.RIDER_PICTURE_H

private fun PictureLine.ref() = PictureRef(id.value, tint?.ref(), version)

private fun anyRole(icon: IconId) = IconLead(icon, ColourRole.SingleIcon)

private fun palette(ctx: BuildCtx): PaletteSpec = with(ctx.ui.style) {
    PaletteSpec(Theme.LIGHT, colour, highlight, zoneColours, zoneTint, mainTone, lastZones = true)
}

private fun innerOf(e: ElementLine, shots: List<FieldShot>, ctx: BuildCtx): Element? {
    val id = ElementId("${e.id.id}.inner")
    return shots.singleOrNull()?.let { Field(id, e.rect, false, it, e.scale ?: 1.0, 0.0) }
}

/** The tag of [e], from its word and its place; the mark is no fact of a line. */
private fun tag(e: ElementLine): Tag? =
    e.tagAt?.let { Tag(MarkIds.AUTO_SWITCH, checkNotNull(e.parts?.tag) { "no word: ${e.id}" }, it) }

/** The tags of the card [e], from their words and their place. */
private fun tags(e: ElementLine): List<Tag> = e.parts?.tags.orEmpty().map {
    Tag(MarkIds.AUTO_SWITCH, it, checkNotNull(e.tagAt) { "no place: ${e.id}" })
}
