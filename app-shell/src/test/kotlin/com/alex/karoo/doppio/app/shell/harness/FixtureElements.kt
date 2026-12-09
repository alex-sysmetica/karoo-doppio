package com.alex.karoo.doppio.app.shell.harness

import com.alex.karoo.doppio.app.core.catalogue.SourceDef
import com.alex.karoo.doppio.app.core.catalogue.gen.ValueTableGen
import com.alex.karoo.doppio.app.core.field.ColourRole
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.IconId
import com.alex.karoo.doppio.app.core.model.ValueId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.IconGrid
import com.alex.karoo.doppio.app.shell.IconLead
import com.alex.karoo.doppio.app.shell.IconLeads
import com.alex.karoo.doppio.app.shell.ZoneRowSpec
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.shell.gen.QrMatrixGen
import com.alex.karoo.doppio.app.shell.ref
import com.alex.karoo.doppio.ui.ArrowDir
import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.Card
import com.alex.karoo.doppio.ui.CardKind
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.ChipBand
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Option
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
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.TickAt
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.VersionLabel

// The way from a fixture line to the app's own elements, for FixtureScreen. What a line does not
// hold (a row's icon, an arrow's side, the padding of a pair, the word of a pill without text) is
// a neutral value: neither the engine nor ScreenParity reads it.

/** The elements of a line, without the options of a segmented control: they are in its box. */
internal fun ScreenLine.toElements(ctx: BuildCtx): List<Element> =
    elements.filter { it.type != "segopt" }.map { toElement(it, ctx) }

/**
 * Where an element of the app must sit. It is the design's rect, with one difference: the notices
 * on `licences` stand in a box of fixed height there, and here the text is as high as its lines.
 */
internal fun ScreenLine.rectOf(e: ElementLine): RectPx =
    if (ParityExempt.covers(screen, e.id, ParityExempt.Part.HEIGHT)) {
        e.rect.copy(h = e.text.size * TextStyle.BODY.sizePx * TextStyle.BODY.pitch)
    } else {
        e.rect
    }

private val TEXT_STYLES = mapOf(
    "h1" to TextStyle.H1,
    "h2" to TextStyle.H2,
    "label" to TextStyle.LABEL,
    "eyebrow" to TextStyle.EYEBROW,
    "p" to TextStyle.BODY,
    "p.lead" to TextStyle.LEAD,
    "p.small" to TextStyle.SMALL,
    "p.sub" to TextStyle.SUB,
)

/** The design's type of a [Text] in this style, `null` for a style no plain text has. */
internal fun textType(style: TextStyle): String? =
    TEXT_STYLES.entries.firstOrNull { it.value == style }?.key

/** Whether a [Text] draws an element of the design's [type]. */
internal fun isPlainText(type: String): Boolean = type in TEXT_STYLES

private fun ScreenLine.toElement(e: ElementLine, ctx: BuildCtx): Element {
    val id = e.id
    val rect = rectOf(e)
    val spoken = e.spoken
    val shots = e.f.map { shotOf(it, ctx) }
    fun flag(value: Boolean?, name: String) = value ?: error("$where.${id.id} has no $name")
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
        "hint" -> Card(
            id, rect, e.fixed, CardKind.HINT, e.text.take(1), listOf(e.text.drop(1)),
            version = null, badge = null, more = null, spoken,
        )
        "news" -> Card(
            id, rect, e.fixed, CardKind.NEWS,
            title = listOf(e.text[1]),
            lines = e.text.drop(2).dropLast(1).map { listOf(it) },
            version = e.text.first(),
            badge = null,
            more = e.text.last(),
            spoken = spoken,
        )
        "row" -> Row(
            id, rect, e.fixed, if (e.enabled) RowKind.NAV else RowKind.STATIC,
            icon = null, swatch = e.swatch?.ref(), title = e.text.take(1), sub = e.text.drop(1),
            on = null, toggleWord = null, count = null, open = null, spoken = spoken,
        )
        "switch.srow" -> Row(
            id, rect, e.fixed, RowKind.SWITCH,
            icon = null, swatch = null, title = e.text.take(1), sub = e.text.drop(1).dropLast(1),
            on = e.on, toggleWord = e.text.last(), count = null, open = null,
            enabled = e.enabled, spoken = spoken,
        )
        "sect" -> Row(
            id, rect, e.fixed, RowKind.SECTION,
            icon = null, swatch = null, title = e.text.take(1), sub = emptyList(),
            on = null, toggleWord = null, count = e.text.getOrNull(1), open = e.open,
            spoken = spoken,
        )
        "switch" -> SwitchBox(
            id, rect, e.fixed, e.text.take(1), flag(e.on, "on"), e.enabled, e.text[1], spoken,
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
            title = e.text.take(1),
            sub = e.text.drop(1),
            lead = e.drawnIcons?.let { icons ->
                IconLeads(
                    ElementId("${id.id}.lead"), rect, false, icons.map(::anyRole), palette(ctx),
                )
            },
            flag = null,
            sample = emptyList(),
            selected = flag(e.selected, "selected"),
            enabled = e.enabled,
            spoken = spoken,
        )
        "preset", "preset.oc" -> FieldOptionCard(
            id, rect, e.fixed, shots, e.text,
            if (e.type == "preset") TickAt.CORNER else TickAt.BY_NAME,
            flag(e.selected, "selected"), e.scale ?: 1.0, spoken,
        )
        "card", "democ" -> FieldCard(
            id, rect, e.fixed, shots.single(), title = e.text.take(1), sub = e.text.drop(1),
            chevron = false, previewW = if (e.type == "card") CARD_PREVIEW_W else DEMO_PREVIEW_W,
            selected = e.selected == true, spoken = spoken,
        )
        "sw" -> Swatch(
            id, rect, e.fixed, (e.swatch ?: error("$where.${id.id} has no swatch")).ref(),
            e.text.single(), flag(e.selected, "selected"), spoken,
        )
        "chips" -> ChipBand(id, rect, e.fixed, spoken)
        "chip", "chip.x" -> {
            val stripX = e.stripX ?: error("$where.${id.id} has no stripX")
            Chip(
                id, rect.copy(x = (stripX - ctx.view.stripScroll).toDouble()), e.fixed,
                slot = null, isClear = e.type == "chip.x", picked = flag(e.selected, "selected"),
                stripX, spoken,
            )
        }
        "zones" -> ZoneRows(
            id, rect, e.fixed,
            rows = e.rows.mapIndexed { i, row ->
                ZoneRowSpec(e.text[i], row.kind, row.of, row.perLine, chips = emptyList())
            },
            sizePx = e.rows.first().sizePx,
            spoken = spoken,
        )
        else -> error("$where.${id.id} has the type ${e.type}, which no element of the app has")
    }
}

/** The corner radius of a picture place with round corners. */
internal const val PICTURE_RADIUS = 16

/** The width of the field preview on a card of a list, and on an example card. */
internal const val CARD_PREVIEW_W = 150
internal const val DEMO_PREVIEW_W = 190

private fun PictureLine.ref() = PictureRef(id.value, tint?.ref())

private fun anyRole(icon: IconId) = IconLead(icon, ColourRole.SingleIcon)

private fun palette(ctx: BuildCtx): PaletteSpec = with(ctx.ui.style) {
    PaletteSpec(Theme.LIGHT, colour, highlight, zoneColours, zoneTint, mainTone)
}

private fun innerOf(e: ElementLine, shots: List<FieldShot>, ctx: BuildCtx): Element? {
    val id = ElementId("${e.id.id}.inner")
    return when {
        e.drawnIcons != null -> IconGrid(
            id, e.rect, false, e.drawnIcons.map(::anyRole), e.text, palette(ctx), boxPx = 0,
        )
        shots.isNotEmpty() -> Field(id, e.rect, false, shots.single(), e.scale ?: 1.0, 0.0)
        else -> null
    }
}

/** The shot an example field stands for, `null` for the empty cup. */
internal fun shotOf(f: ExampleField?, ctx: BuildCtx): FieldShot {
    if (f == null) {
        val style = ctx.ui.style
        return FieldShot(
            content = null,
            style = FieldStyle(
                style.layout, style.iconOrder, style.secondarySize.step, style.secondarySide,
                style.secondaryLine, style.longNames, style.mainSize, style.zoneMeter,
                dataIcons = true, style.markPlace, style.lapAvgBar,
                secondaryFont = style.secondaryFont,
            ),
            palette = palette(ctx),
            emptyWords = ctx.t[StringIds.EMPTY_CUP],
        )
    }
    return FieldShot(
        content = FieldContent.Values(
            name = ctx.names.name(f.label),
            icons = f.icons,
            main = MainText.Text(f.mainText, live = true),
            second = f.zone?.let {
                Second.Zone(
                    it.n, it.of, zoneKind(f.second), ctx.names.zoneWord, f.secondIcon, live = true,
                )
            } ?: f.secondText?.let { Second.Text(it, f.secondIcon, live = true) },
        ),
        style = f.style,
        palette = f.palette,
        extra = f.extra,
    )
}

/** The zones a value counts in. Read from the table: the line holds only how many there are. */
internal fun zoneKind(value: ValueId?): ZoneKind {
    val row = ValueTableGen.rows.firstOrNull { it.id == value }
    return (row?.source as? SourceDef.ZoneStream)?.kind ?: error("${value?.value} is no zone value")
}
