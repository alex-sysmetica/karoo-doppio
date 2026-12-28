package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.catalogue.GroupDef
import com.alex.karoo.doppio.app.core.i18n.gen.PluralIds
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.gen.ColourTableGen
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.Mismatch
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ScreenLine
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.app.shell.harness.StateJson
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.RectPx
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.Spoken
import com.alex.karoo.doppio.ui.SpokenRole
import com.alex.karoo.doppio.ui.Stop
import com.alex.karoo.doppio.ui.StopId
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.NextPill
import com.alex.karoo.doppio.ui.blocks.PickerItem
import com.alex.karoo.doppio.ui.blocks.rowList
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Doppio's blocks against the fixture: each block, built inside the context of a line, gives the
 * same elements and stops as that part of the line, on every screen and state that uses it, in the
 * five languages. Through them the kit's blocks they lay out with are proven on the fixtures too.
 */
class DoppioBlocksTest {
    @Test
    fun firstRunPageGivesTheScaffoldOfItsPages() {
        compareAll("firstRunPage", linesOf(*FIRST_RUN.toTypedArray())) { line ->
            val ctx = line.ctx()
            val screen = line.screen
            val next = line.stop("next")
            val frame = firstRunPage(
                ctx,
                skip = when (screen) {
                    in INTRO -> SkipKind.INTRO
                    ScreenId.WELCOME, ScreenId.DONE -> null
                    else -> SkipKind.SETUP
                },
                next = NextPill(next.spoken.label, MarkIds.NEXT) { null },
                start = line.start,
                back = screen != ScreenId.LANG,
            ) {}
            val nextStop = frame.stops.last()
            val nextIsLast = nextStop.id.id == "next" && nextStop.isNext && nextStop.pill == null
            line.compareParts(SCAFFOLD, frame.elements, frame.stops, stopIds = listOf("skip")) +
                listOfNotNull(
                differ(line, "next", "stop", "the last, static", nextStop.id.id)
                    .takeUnless { nextIsLast },
                differ(line, "next", "spoken", next.spoken, nextStop.spoken)
                    .takeUnless { next.spoken == nextStop.spoken },
            )
        }
    }

    @Test
    fun languageListGivesTheLanguagesAndTheSwitch() {
        compareAll("languageList", linesOf(ScreenId.LANG, ScreenId.LANG_SET)) { line ->
            val col = column(line, "L0")
            languageList(col, wizard = line.screen == ScreenId.LANG)
            line.compareParts(LANGUAGE, col.elements, col.stops) + line.compareTouch(col.targets)
        }
    }

    @Test
    fun swatchGridGivesThePreviewAndTheColours() {
        compareAll("swatchGrid", linesOf(ScreenId.TINT, ScreenId.COLOUR)) { line ->
            val col = column(line, "pv")
            swatchGrid(col, wizard = line.screen == ScreenId.TINT)
            line.compareParts(listOf("pv") + (0..11).map { "c$it" }, col.elements, col.stops)
        }
    }

    /** A reserved colour is stored as it is; no list names it, so the example speaks its id. */
    @Test
    fun aReservedColourDoesNotBreakTheColourPage() {
        val line = ScreenFixtures.line(Lang("en"), "colour__fresh")
        val reserved = ColourTableGen.rows.first { !it.offered }.id
        val editor = FakeEditor(line.ui.copy(style = line.ui.style.copy(colour = reserved)))
        val col = Column<BuildCtx>(line.ctx(editor), line.element("pv").rect.y.toInt())
        swatchGrid(col, wizard = false)
        val label = col.elements.first { it.id.id == "pv" }.spoken?.label.orEmpty()
        assertTrue(label, reserved.value in label)
        assertTrue(col.stops.none { it.pill == null })
    }

    /** The page starts on the swatch of the stored colour: the block sets it, not the screen. */
    @Test
    fun swatchGridStartsOnTheStoredColour() {
        compareAll("swatchGrid start", linesOf(ScreenId.TINT, ScreenId.COLOUR)) { line ->
            val col = column(line, "pv")
            swatchGrid(col, wizard = line.screen == ScreenId.TINT)
            listOfNotNull(
                differ(line, "frame", "start", line.start?.id, col.start?.id)
                    .takeUnless { line.start == col.start },
            )
        }
    }

    /** A reserved colour has no swatch: the page starts on the first one. */
    @Test
    fun aReservedColourStartsOnTheFirstSwatch() {
        val line = ScreenFixtures.line(Lang("en"), "colour__fresh")
        val reserved = ColourTableGen.rows.first { !it.offered }.id
        val editor = FakeEditor(line.ui.copy(style = line.ui.style.copy(colour = reserved)))
        val col = Column<BuildCtx>(line.ctx(editor), line.element("pv").rect.y.toInt())
        swatchGrid(col, wizard = false)
        assertEquals(StopId("c0"), col.start)
    }

    /**
     * Every example pair: `pv` of the setup's `tint`, Long names, Zones and the second value's
     * page, and the two rows of `intro3`. A setup page's pair sits where the block puts it by
     * default, moved down by the line under the heading as the frame grows it; the fields and the
     * spoken text come from the line.
     */
    @Test
    fun examplePairGivesThePairsOfTheSetupAndIntro3() {
        val screens = arrayOf(
            ScreenId.TINT, ScreenId.SETUP2, ScreenId.SETUP_ZONES, ScreenId.SETUP_FONT,
            ScreenId.INTRO3,
        )
        compareAll("examplePair", linesOf(*screens)) { line ->
            val ctx = line.ctx()
            val replayed = Replayed(line, ctx)
            val col = Column<BuildCtx>(ctx, 0)
            val ids = line.elements.filter { it.type == "cells" }.map { it.id.id }
            ids.forEach { id ->
                val pair = replayed.elements.getValue(id) as FieldPair
                val spoken = pair.spoken?.label.orEmpty()
                if (id == "pv") {
                    val desc = textOf(ctx, line.element("desc").text)
                    col.fixedText("desc", SETUP_DESC, TextStyle.SMALL, desc)
                    col.examplePair(pair.a, pair.b, spoken)
                } else {
                    col.examplePair(pair.a, pair.b, spoken, id = id, y = pair.rect.y)
                }
            }
            col.growBody()
            line.compareParts(ids, col.elements, col.stops) + listOfNotNull(
                differ(line, "pv", "type", "cells", "none").takeIf { ids.isEmpty() },
            )
        }
    }

    /**
     * The heading of every setup page, and the line under it on the pages that draw it in the
     * design's box: `lang`, `tint`, Zones, Long names and the second value's page. Presets and the
     * main size's page give their line its height themselves: the heading alone. The texts come
     * from the line.
     */
    @Test
    fun setupHeadingAndItsLineGiveTheSetupPagesTexts() {
        val withLine = setOf(
            ScreenId.LANG, ScreenId.TINT, ScreenId.SETUP_ZONES, ScreenId.SETUP2,
            ScreenId.SETUP_FONT,
        )
        val screens = withLine + setOf(ScreenId.SETUP1, ScreenId.SETUP_SIZE)
        compareAll("setupHeading", linesOf(*screens.toTypedArray())) { line ->
            val ctx = line.ctx()
            val col = Column<BuildCtx>(ctx, Dims.INTRO_TOP)
            val h = line.element("h")
            val text = textOf(ctx, h.text)
            col.setupHeading(text, h.spoken?.label ?: text)
            val ids = if (line.screen in withLine) {
                val desc = textOf(ctx, line.element("desc").text)
                col.fixedText("desc", SETUP_DESC, TextStyle.SMALL, desc)
                listOf("h", "desc")
            } else {
                listOf("h")
            }
            // The line takes the room of its lines as the frame is made.
            col.growBody()
            line.compareParts(ids, col.elements, col.stops)
        }
    }

    /**
     * Every switch row: with the toggle's word on Settings, Accessibility and Debug, without it on
     * the setup's Zones (KE-105), greyed where the line greys it. The title and the line come from
     * the line's row, ● from the line's stop.
     */
    @Test
    fun switchItemGivesTheSwitchRows() {
        val screens = arrayOf(
            ScreenId.SETTINGS, ScreenId.ACCESSIBILITY, ScreenId.DEBUG, ScreenId.SETUP_ZONES,
        )
        compareAll("switchItem", linesOf(*screens)) { line ->
            val ctx = line.ctx()
            val replayed = Replayed(line, ctx)
            val rows = line.elements.filter { it.type == "switch.srow" }
            val found = rows.flatMap { e ->
                val id = e.id.id
                val row = replayed.elements.getValue(id) as Row
                val col = Column<BuildCtx>(ctx, e.rect.y.toInt())
                val item = switchItem(
                    ctx, id, textOf(ctx, row.title), textOf(ctx, row.sub), on = row.on == true,
                    unavailable = row.spoken?.state.takeUnless { row.enabled },
                ) { c -> replayed.stops[id]?.press?.invoke(c) }
                rowList(col, listOf(item), gap = 0, toggleWords = false)
                line.compareParts(listOf(id), col.elements, col.stops)
            }
            found + listOfNotNull(
                differ(line, "rows", "type", "switch.srow", "none").takeIf { rows.isEmpty() },
            )
        }
    }

    /** The whole page: the picker is all of `blends` and `pickValue`. Items come from the line. */
    @Test
    fun categoryPickerGivesThePickerPages() {
        compareAll("categoryPicker", linesOf(ScreenId.BLENDS, ScreenId.PICK_VALUE)) { line ->
            ScreenParity.compare(line, Screen { pickerOf(line, it) })
        }
    }

    @Test
    fun settingBlockGivesEverySettingOfStyle() {
        compareAll("settingBlock", linesOf(ScreenId.STYLE)) { line ->
            val ctx = line.ctx()
            val replayed = Replayed(line, ctx)
            line.elements.filter { it.id.id.startsWith("l-") }.flatMap { label ->
                val key = label.id.id.removePrefix("l-")
                val cards = line.elements
                    .filter { it.id.id.startsWith("$key-") && it.type.startsWith("preset") }
                // A switch of one stop (Secondary size, the bolds) is a segmented control, no
                // cards: the page parity compares it.
                if (cards.isEmpty()) return@flatMap emptyList()
                val col = Column<BuildCtx>(ctx, label.rect.y.toInt())
                settingBlock(
                    col,
                    key,
                    name = idOf(ctx, label.text.joinToString(" ")),
                    help = line.elements.firstOrNull { it.id.id == "d-$key" }
                        ?.let { idOf(ctx, joined(it.text)) },
                    options = cards.map { card ->
                        val stop = line.stop(card.id.id)
                        SettingOption(
                            id = StopId(card.id.id),
                            fields =
                                (replayed.elements.getValue(card.id.id) as FieldOptionCard).fields,
                            caption = textOf(ctx, card.text),
                            selected = card.selected == true,
                            pick = { c ->
                                stop.outcome.ui?.let { StateJson.replay(c.editor, line.ui, it) }
                            },
                        )
                    },
                    columns = cards.count { it.rect.y == cards.first().rect.y },
                    // The options of a Trio's own style draw one of its cards (KE-209).
                    look = if (ctx.route.special == null) OptionLook.PREVIEW else OptionLook.CARD,
                )
                val ids = listOf("l-$key", "d-$key") + cards.map { it.id.id }
                val bottom = cards.maxOf { it.rect.y + it.rect.h }
                val after = line.elements.filter { !it.fixed && it.rect.y > bottom }
                    .minOfOrNull { it.rect.y }
                line.compareParts(ids, col.elements, col.stops) + listOfNotNull(
                    after?.takeUnless { it == col.y }
                        ?.let { differ(line, "d-$key", "the column's y after", it, col.y) },
                )
            }
        }
    }

    private fun differ(line: ScreenLine, id: String, field: String, expected: Any?, got: Any?) =
        Mismatch(line.where, id, field, "$expected", "$got")

    /** A column at the y of the line's element [first], as the screen leaves it for the block. */
    private fun column(line: ScreenLine, first: String) =
        Column<BuildCtx>(line.ctx(), line.element(first).rect.y.toInt())

    /** The picker page of a line: the items are the line's, else stand-ins never laid out. */
    private fun pickerOf(line: ScreenLine, ctx: BuildCtx) = run {
        val replayed = Replayed(line, ctx)
        fun item(id: String) = PickerItem(
            replayed.elements[id] ?: Text(
                ElementId(id), RectPx(0.0, 0.0, 0.0, 1.0), style = TextStyle.BODY,
                lines = emptyList(),
            ),
            replayed.stops[id] ?: Stop(
                StopId(id), ElementId(id), pill = null,
                spoken = Spoken(id, null, SpokenRole.TEXT),
            ) { null },
            under = zoneDetail(line, replayed).takeIf { line.start?.id == id },
        )
        val lead = listOf("intro", "none").firstNotNullOfOrNull { id ->
            replayed.elements[id]?.let { PickerItem(it, replayed.stops[id]) }
        }
        if (line.screen == ScreenId.BLENDS) {
            categoryPicker(
                ctx, StringIds.BAR_HOUSE_BLENDS, ctx.catalogue.blendCategories, PluralIds.N_BLENDS,
                lead, leadGap = 14,
                items = { g ->
                    ctx.catalogue.blends.withIndex()
                        .filter { it.value.category == g.id }
                        .map { item("b${it.index}") }
                },
                itemGap = 12,
                tagged = { filter, g ->
                    ctx.catalogue.blends.withIndex()
                        .filter { it.value.category == g.id }
                        .filter { filter.id == ctx.catalogue.autoSwitch.id }
                        .filter { ctx.catalogue.isAuto(it.value) }
                        .map { item("b${it.index}") }
                },
                closing = null, start = listOf(line.start),
            )
        } else {
            val role = line.route.role ?: PickRole.MAIN
            val groups = ctx.catalogue.groups
            fun k(g: GroupDef) = groups.indexOf(g)
            categoryPicker(
                ctx,
                if (role == PickRole.MAIN) StringIds.BAR_MAIN_VALUE else StringIds.BAR_SECOND_VALUE,
                groups, PluralIds.N_VALUES, lead, leadGap = 16,
                items = { g ->
                    ctx.catalogue.inGroup(g.id, role).indices.map { item("v-${k(g)}-$it") }
                },
                itemGap = 12,
                tagged = { filter, other ->
                    ctx.catalogue.tagged(filter.id, role).filter { it.group == other.id }.indices
                        .map { item("v-${k(other)}-$it") }
                },
                closing = replayed.elements["note"],
                start = listOf(line.start),
            )
        }
    }

    /**
     * Zone detail as the line has it, under the zone that is picked (KE-202), where the picker
     * starts, with the 20 px the page leaves under it. `null` on a line without it.
     */
    private fun zoneDetail(line: ScreenLine, replayed: Replayed): ((Column<BuildCtx>) -> Unit)? {
        val parts = line.elements.filter { it.id.id == "zdEx" || it.id.id.endsWith("zoneDetail") }
        if (parts.isEmpty()) return null
        val bottom = parts.maxOf { it.rect.y + it.rect.h }
        return { col ->
            parts.forEach { col.put(replayed.elements.getValue(it.id.id)) }
            replayed.stops.filterKeys { it.startsWith("zoneDetail") }.values.forEach(col::stop)
            col.y = bottom + 20
        }
    }

    /** The string id whose text in the app language is [text]. */
    private fun idOf(ctx: BuildCtx, text: String): StringId =
        (StringIds.SHIPS + StringIds.EXTRA_EN).firstOrNull { ctx.t[it] == text }
            ?: error("no string id for \"$text\"")

    /**
     * The text of the app language that the line breaker split into [lines]: a word broken in
     * two joins without a space. Else the lines joined.
     */
    private fun textOf(ctx: BuildCtx, lines: List<String>): String {
        val bare = lines.joinToString("").replace(" ", "")
        return (StringIds.SHIPS + StringIds.EXTRA_EN).map { ctx.t[it] }
            .firstOrNull { it.replace(" ", "") == bare } ?: joined(lines)
    }

    /** A text split by the line breaker, joined again: CJK lines join without a space. */
    private fun joined(lines: List<String>): String =
        lines.joinToString(if (lines.any { CJK.containsMatchIn(it) }) "" else " ")

    private companion object {
        val CJK = Regex("[぀-ヿ㐀-鿿]")
        val INTRO = setOf(ScreenId.INTRO1, ScreenId.INTRO2, ScreenId.INTRO3, ScreenId.INTRO4)
        val FIRST_RUN = listOf(
            ScreenId.WELCOME, ScreenId.INTRO1, ScreenId.INTRO2, ScreenId.INTRO3, ScreenId.INTRO4,
            ScreenId.LANG, ScreenId.TINT, ScreenId.SETUP2, ScreenId.SETUP1, ScreenId.SETUP_ZONES,
            ScreenId.DONE,
        )
        // The version label and the help under the language switch sit where their page puts
        // them: the page parity compares them.
        val SCAFFOLD = listOf("dots", "skip", "back", "next")
        val LANGUAGE = (0..4).map { "L$it" } + listOf("sEn")
    }
}
