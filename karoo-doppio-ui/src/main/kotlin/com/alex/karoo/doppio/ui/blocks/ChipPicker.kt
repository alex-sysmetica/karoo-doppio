package com.alex.karoo.doppio.ui.blocks

import com.alex.karoo.doppio.ui.Announcement
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.ChipBand
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.IconRef
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.RowKind
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.UiCtx
import com.alex.karoo.doppio.ui.ViewState
import com.alex.karoo.doppio.ui.engine.ChipStrip
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Speak
import com.alex.karoo.doppio.ui.kit.back
import com.alex.karoo.doppio.ui.kit.bar
import kotlin.math.max

/**
 * One section of a [chipPicker]: the [id] that [ViewState.filter] and [ViewState.folded] hold, the
 * finished [name], the chip's [icon] and the finished [count] text of its items.
 */
data class PickerSection(val id: String, val name: String, val icon: IconRef?, val count: String)

/**
 * The items of another section that carry the filter's tag, under a filter: the finished [count]
 * text of these items for their band, and the items.
 */
data class PickerBand<C>(val count: String, val items: List<PickerItem<C>>)

/**
 * The one category-picker page: a title bar, the chip band with one chip per section (and the ✕
 * chip before them while a filter is set), and the list under it.
 *
 * - Without a filter: [lead] with [leadGap] after it, then per section a header row that folds it
 *   and, while open, its [items] [itemGap] apart, then [closing]. An item's
 *   [PickerItem.under] follows it, in every list.
 * - With a filter: no [lead] and no [closing], and the sections keep their order. The filter's
 *   own section shows its [items]; each other section with items in [tagged] shows a plain band
 *   (no stop, no fold mark) and those items; any other section is left out. The own section has
 *   no header while it is the first, and a plain band too after another one.
 * - [extra] is one more filter, its chip in front of the others, with no section of its own: under
 *   it, the list is what [tagged] gives of each section. [after]: the same, after the others.
 * - ● on a chip filters to its section, ● on the picked chip or on ✕ shows all; either moves
 *   the strip so the chip stays whole and says [announce] (`null` for all). ● on a header folds
 *   or opens it and says [announceFold] with the section's state after the press.
 * - ▲ on the first stop under the strip goes to the picked chip, or the first one; ▲ on the
 *   strip's first stop goes back down to it.
 * - [start] is read in order: its first id that is a stop of the page, else the page's first stop.
 *   The page opens with it about halfway down.
 *
 * It reads the filter, the folds and the strip scroll from [view], and clamps the strip scroll to
 * the strip's length; its stops write them through [Outcome.view].
 *
 * [onGrey]: the page lies on grey ([ScreenFrame.onGrey]), and its section headers are white.
 */
fun <C> chipPicker(
    ui: UiCtx,
    title: String,
    view: ViewState,
    sections: List<PickerSection>,
    lead: PickerItem<C>?,
    leadGap: Int,
    items: (PickerSection) -> List<PickerItem<C>>,
    itemGap: Int,
    tagged: (filter: PickerSection, other: PickerSection) -> PickerBand<C>? = { _, _ -> null },
    closing: Element?,
    start: List<StopId?>,
    announce: (PickerSection?) -> Announcement?,
    announceFold: (section: PickerSection, open: Boolean) -> Announcement? = { _, _ -> null },
    onGrey: Boolean = false,
    extra: PickerSection? = null,
    after: List<PickerSection> = emptyList(),
): ScreenFrame<C> {
    val chips = listOfNotNull(extra) + sections + after
    val f = chips.indexOfFirst { it.id == view.filter }
    val filter = chips.getOrNull(f)
    val strip = Strip(chips.size, f, view.stripScroll)

    /** The id of chip [k] of the strip: by its place among the sections and [after]. */
    fun chipId(k: Int): StopId {
        val section = if (extra == null) k else k - 1
        return if (section < 0) EXTRA_CHIP else StopId("c$section")
    }
    val col = Column<C>(ui, Dims.PICKER_TOP + Dims.PICKER_LIST_GAP)
    col.put(bar(title, ui.texts.titleSpoken(title)))
    val band = rect(0, Dims.CHIP_BAND_Y, Dims.SCREEN_W, Dims.CHIP_BAND_H)
    col.put(ChipBand(ElementId("chips"), band, fixed = true))

    /** ● on a chip: the filter [k] (-1: all), the focus, the strip moved to keep the chip whole. */
    fun set(k: Int, focus: StopId): Outcome {
        val x = if (k < 0) {
            strip.xOf(max(0, f), Dims.CHIP_START)
        } else {
            strip.xOf(k, Dims.CHIP_START_FILTERED)
        }
        val to = ChipStrip.keepWhole(x, Dims.CHIP.toDouble(), view.stripScroll)
        val section = chips.getOrNull(k)
        return Outcome(
            focus = focus,
            scroll = 0,
            view = view.copy(filter = section?.id, stripScroll = max(0, to)),
            say = announce(section),
        )
    }

    if (f >= 0) {
        val id = ElementId("cx")
        col.put(
            Chip(
                id = id,
                rect = rect(
                    Dims.CHIP_CLEAR_X - strip.scroll,
                    Dims.CHIP_CLEAR_Y,
                    Dims.CHIP_CLEAR,
                    Dims.CHIP_CLEAR,
                ),
                fixed = true,
                slot = null,
                isClear = true,
                picked = false,
                stripX = Dims.CHIP_CLEAR_X,
            ),
        )
        col.stop(
            Stop(
                id = StopId(id.id),
                element = id,
                inStrip = true,
                pill = PillWord.SHOW_ALL,
                spoken = Speak.button(ui.texts.showAllCategories),
                press = { set(-1, chipId(f)) },
            ),
        )
    }
    chips.forEachIndexed { k, section ->
        val id = ElementId(chipId(k).id)
        val picked = k == f
        val x = strip.xOf(k)
        col.put(
            Chip(
                id = id,
                rect = rect(x - strip.scroll, Dims.CHIP_Y, Dims.CHIP, Dims.CHIP),
                fixed = true,
                slot = section.icon,
                isClear = false,
                picked = picked,
                stripX = x,
            ),
        )
        val firstItem = {
            val shown = if (section in sections) {
                items(section)
            } else {
                sections.flatMap { tagged(section, it)?.items.orEmpty() }
            }
            shown.firstNotNullOfOrNull { it.stop?.id } ?: chipId(k)
        }
        col.stop(
            Stop(
                id = StopId(id.id),
                element = id,
                inStrip = true,
                pill = if (picked) PillWord.SHOW_ALL else PillWord.FILTER,
                spoken = Speak.chip(ui, section.name, k + 1, chips.size, picked),
                press = { if (picked) set(-1, chipId(k)) else set(k, firstItem()) },
            ),
        )
    }

    fun addAll(list: List<PickerItem<C>>) = list.forEach { item ->
        col.add(item.element, itemGap)
        item.stop?.let(col::stop)
        item.under?.invoke(col)
    }

    if (f < 0 && lead != null) {
        col.add(lead.element, leadGap)
        lead.stop?.let(col::stop)
    }
    var hasBand = false
    sections.forEachIndexed { k, section ->
        val id = ElementId("h$k")
        val name = ui.texts.upper(section.name)
        fun addBand(count: String) {
            val spoken = Speak.band(ui, section.name, count)
            col.add(header(id, section.icon, name, count, null, spoken, onGrey), Dims.SECTION_GAP)
            hasBand = true
        }
        when {
            filter != null && filter !== section -> {
                val tags = tagged(filter, section)?.takeIf { it.items.isNotEmpty() }
                    ?: return@forEachIndexed
                addBand(tags.count)
                addAll(tags.items)
            }
            filter == null -> {
                val open = section.id !in view.folded
                col.add(
                    header(id, section.icon, name, section.count, open, spoken = null, onGrey),
                    if (open) Dims.SECTION_GAP else 0,
                )
                col.stop(
                    Stop(
                        id = StopId(id.id),
                        element = id,
                        pill = if (open) PillWord.COLLAPSE else PillWord.EXPAND,
                        spoken = Speak.section(ui, section.name, section.count, open),
                        press = {
                            val folded =
                                if (open) view.folded + section.id else view.folded - section.id
                            Outcome(
                                view = view.copy(folded = folded),
                                say = announceFold(section, !open),
                            )
                        },
                    ),
                )
                if (!open) return@forEachIndexed
                addAll(items(section))
            }
            else -> {
                if (hasBand) addBand(section.count)
                addAll(items(section))
            }
        }
        col.y += Dims.SECTION_TAIL
    }
    if (f < 0 && closing != null) col.add(closing)
    col.put(back(ui))

    val frame = col.frame(topInset = Dims.PICKER_TOP, centreStart = true)
    val first = frame.stops.firstOrNull { !it.inStrip }
    val stripFirst = frame.stops.firstOrNull { it.inStrip }?.id
    val stops = if (first == null || stripFirst == null) {
        frame.stops
    } else {
        frame.stops.map {
            when (it.id) {
                first.id -> it.copy(up = chipId(max(0, f)))
                stripFirst -> it.copy(up = first.id)
                else -> it
            }
        }
    }
    val ids = stops.map { it.id }.toSet()
    return frame.copy(
        stops = stops,
        start = start.firstOrNull { it != null && it in ids } ?: stops.firstOrNull()?.id,
        onGrey = onGrey,
    )
}

/** The chip strip: [n] chips, the filter [f] (-1: none), the strip scroll clamped to its length. */
private class Strip(n: Int, private val f: Int, stored: Int) {
    private val first = if (f < 0) Dims.CHIP_START else Dims.CHIP_START_FILTERED
    private val end = first + Dims.CHIP_PITCH * (n - 1) + Dims.CHIP

    /** The largest strip scroll. */
    val max: Int = ChipStrip.maxScroll(end.toDouble())
    val scroll: Int = stored.coerceIn(0, max)

    /** The x in the strip of chip [k], with the first chip at [from]. */
    fun xOf(k: Int, from: Int = first): Int = from + Dims.CHIP_PITCH * k
}

private val EXTRA_CHIP = StopId("ca")

private fun header(
    id: ElementId,
    icon: IconRef?,
    name: String,
    count: String,
    open: Boolean?,
    spoken: Spoken?,
    onGrey: Boolean,
) = Row(
    id = id,
    rect = Column.rect(Dims.SECTION_H.toDouble(), x = 0.0, w = Dims.SCREEN_W.toDouble()),
    kind = RowKind.SECTION,
    icon = icon,
    swatch = null,
    title = listOf(name),
    sub = emptyList(),
    on = null,
    toggleWord = null,
    count = count,
    open = open,
    spoken = spoken,
    onGrey = onGrey,
)

private fun rect(x: Int, y: Int, w: Int, h: Int) =
    RectPx(x.toDouble(), y.toDouble(), w.toDouble(), h.toDouble())
