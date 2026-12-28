package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.ZoneLook
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialId
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.StyleSettings
import com.alex.karoo.doppio.app.shell.blocks.exampleLabel
import com.alex.karoo.doppio.app.shell.gen.DemoFieldsGen
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.record.RecordCtx
import com.alex.karoo.doppio.app.shell.record.RecordPlan
import com.alex.karoo.doppio.ui.TextMeasure
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.ViewState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Zone look (KE-206) on the way from the settings to an example: whose it is, that the content and
 * the style of a shot say the same, and what a specialty field of one value makes of it.
 */
class ZoneLookScopeTest {
    private val zone = FieldConfig(ValueIds.HEART_RATE, ValueIds.HR_ZONE)

    private fun editor(
        shared: StyleSettings = StyleSettings(),
        field: FieldConfig = zone,
        special: SpecialConfig = SpecialConfig(),
    ) = RecordPlan.STATES.first { it.id == "filled" }.ui.let { ui ->
        FakeEditor(
            ui.copy(
                fields = listOf(field) + ui.fields.drop(1),
                specials = listOf(special) + ui.specials.drop(1),
                style = shared,
            ),
        )
    }

    private fun ctx(editor: FakeEditor, route: Route) =
        RecordCtx.build(Lang("en"), editor, route, ViewState(), false, Measure, { Probe }, "")

    /** The one look of the zones of [shot], by what its content holds and what its style says. */
    private fun lookOf(shot: FieldShot): ZoneLook {
        val zones = when (val content = checkNotNull(shot.content)) {
            is FieldContent.Values -> listOf(content.second)
            is FieldContent.Cards -> content.cards.map { it.second }
            is FieldContent.Unset -> emptyList()
        }.filterIsInstance<Second.Zone>()
        val bar = shot.style.zoneBar
        return when (zones.map { it.tenth != null }.distinct().single()) {
            false -> ZoneLook.TEXT.also { assertTrue("a bar without its fill", !bar) }
            true -> if (bar) ZoneLook.BAR else ZoneLook.TENTHS
        }
    }

    /** The Blend's own look, else that of all Blends; an example of a page has the page's. */
    @Test
    fun everyExampleHasTheLookOfItsStyle() {
        val demo = DemoFieldsGen.of("style_zc-0")
        for (all in ZoneLook.entries) {
            val shared = StyleSettings(zoneLook = all)
            val page = ctx(editor(shared), Route(ScreenId.STYLE))
            assertEquals(all, lookOf(Samples.ofSlot(page, Slot(1))))
            assertEquals(all, lookOf(Samples.demo(page, demo)))
            for (own in ZoneLook.entries) {
                val patch = StylePatch(zoneLook = own)
                assertEquals(own, lookOf(Samples.demo(page, demo, patch)))
                val trio = SpecialConfig(SpecialIds.TRIO, List(3) { zone }, style = patch)
                val mine = editor(shared, zone.copy(style = patch), trio)
                val fields = ctx(mine, Route(ScreenId.FIELDS))
                assertEquals(own, lookOf(Samples.ofSlot(fields, Slot(1))))
                assertEquals(own, lookOf(Samples.ofSpecial(fields, PLACE)))
            }
        }
    }

    /** The tenth is said where it is a number on the field, and not where it is a bar. */
    @Test
    fun onlyTenthsAreSaid() {
        for (look in ZoneLook.entries) {
            val ctx = ctx(editor(StyleSettings(zoneLook = look)), Route(ScreenId.FIELD, Slot(1)))
            val said = exampleLabel(ctx, Samples.ofSlot(ctx, Slot(1)), Slot(1))
            val number = if (look == ZoneLook.TENTHS) "Z2.6" else "Z2"
            assertEquals(said, number, Regex("Z[0-9.]+").find(said)?.value)
        }
    }

    private fun power(kind: SpecialId, style: StylePatch? = null) = SpecialConfig(
        kind,
        listOf(FieldConfig(ValueIds.POWER, ValueIds.AVERAGE_POWER), FieldConfig(), FieldConfig()),
        style = style,
    )

    /**
     * A field of one value is laid out as the rider's others, always as a bar, and Zone number is
     * its own also while the zones of all Blends are a text. The cards of a Trio are in Header.
     */
    @Test
    fun aFieldOfOneValueKeepsTheLayoutAndIsAlwaysABar() {
        for (layout in Layout.entries) {
            val shared = StyleSettings(layout = layout, zoneLook = ZoneLook.TEXT)
            val editor = editor(shared, special = power(SpecialIds.POWER))
            val route = Route(ScreenId.STYLE, special = PLACE)
            fun page() = ctx(editor, route)
            assertEquals(shared.copy(zoneLook = ZoneLook.BAR), page().style)

            page().restyle { it.copy(zoneNumber = false) }
            assertEquals(StylePatch(zoneNumber = false), editor.ui.specials[0].style)
            val bare = shared.copy(zoneLook = ZoneLook.BAR, zoneNumber = false)
            assertEquals(bare, page().style)
            val after = page().restyled { it.copy(averageBar = false) }
            assertEquals(bare.copy(averageBar = false), after)

            val other = Layout.entries.first { it != layout }
            page().restyle { it.copy(layout = other) }
            assertEquals(StylePatch(other, zoneNumber = false), editor.ui.specials[0].style)
            page().restyle { it.copy(layout = layout, zoneNumber = true) }
            assertNull(editor.ui.specials[0].style)

            val trio = editor(shared, special = SpecialConfig(SpecialIds.TRIO, List(3) { zone }))
            assertEquals(shared.copy(layout = Layout.HEADER), ctx(trio, route).style)
        }
    }

    private object Measure : TextMeasure {
        override fun width(text: String, style: TextStyle): Double = text.length * style.sizePx * .5
    }

    private object Probe : FieldProbe {
        override fun chipWidth(word: String, of: Int, sizePx: Int): Double =
            word.length * sizePx * .5

        override fun shownName(
            name: FieldName,
            icons: Int,
            longNames: LongNames,
            cellKey: String,
        ): List<String> = listOf(name.full)

        override fun longNamesShow(name: FieldName, icons: Int): Boolean = false
    }

    private companion object {
        val PLACE = SpecialSlot(1)
    }
}
