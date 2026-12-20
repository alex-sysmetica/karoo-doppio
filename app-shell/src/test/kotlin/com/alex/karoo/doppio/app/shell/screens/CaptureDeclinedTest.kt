package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.catalogue.gen.ValueIds
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.Lang
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.SpecialIds
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.Route
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.FakeEditor
import com.alex.karoo.doppio.app.shell.harness.ScreenFixtures
import com.alex.karoo.doppio.app.shell.harness.ctx
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionVariant
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * After a no to a capture of the screen (KE-216): the card of each field whose tap captures, its
 * On tap row and its On tap page warn, and nothing else does, until the rider allows it.
 */
class CaptureDeclinedTest {
    private val line = ScreenFixtures.line(Lang("en"), "field-1__fresh")
    private var asked = 0

    private fun <T> build(
        screen: Screen<BuildCtx>,
        route: Route,
        editor: FakeEditor,
        declined: Boolean = true,
        read: (ScreenFrame<BuildCtx>, BuildCtx) -> T,
    ): T {
        val plain = line.ctx(editor, route = route)
        val ctx = HomeFieldChecks.measuredByLength(
            plain, env = plain.env.copy(captureDeclined = declined), askCapture = { asked++ },
        )
        return read(screen.build(ctx), ctx)
    }

    private val pair = FieldConfig(ValueIds.SPEED, ValueIds.AVERAGE_SPEED)

    @Test
    fun theCardOfAFieldThatCapturesHasTheTag() {
        for (tap in TapIds.OFFERED) for (declined in listOf(true, false)) {
            val editor = FakeEditor(line.ui)
            val own = StylePatch(layout = Layout.HEADER)
            editor.field(Slot(1)) { pair.copy(tap = tap, style = own) }
            editor.field(Slot(2)) { FieldConfig(tap = tap) }
            build(FieldsScreen, Route(ScreenId.FIELDS), editor, declined) { frame, _ ->
                val (first, empty) = frame.elements.filterIsInstance<FieldCard>()
                val warns = declined && tap in TapIds.CAPTURES
                val words = listOfNotNull("Custom style", "Needs your OK".takeIf { warns })
                assertEquals(tap.value, words, first.tags.map { it.text })
                assertEquals(tap.value, warns, first.tags.last().warns)
                assertEquals("an empty cup has no tag", 0, empty.tags.size)
            }
        }
    }

    /** A Trio keeps its On tap in the left card, which may be empty (KE-221). */
    @Test
    fun aSpecialtyFieldHasItToo() {
        val video = FieldConfig(tap = TapIds.RECORD_VIDEO)
        val trio = SpecialConfig(SpecialIds.TRIO).withCard(0) { video }.withCard(1) { pair }
        val editor = FakeEditor(line.ui)
        editor.special(SpecialSlot(1)) { trio }
        editor.special(SpecialSlot(2)) { SpecialConfig(SpecialIds.TRIO).withCard(0) { video } }
        build(SpecialsScreen, Route(ScreenId.SPECIALS), editor) { frame, _ ->
            val (filled, empty) = frame.elements.filterIsInstance<FieldCard>()
            assertEquals(listOf("Needs your OK"), filled.tags.map { it.text })
            assertEquals(MarkIds.WARNING, filled.tags.single().mark)
            assertEquals(0, empty.tags.size)
        }
    }

    @Test
    fun theOnTapRowHasTheTagAndSaysIt() {
        val editor = FakeEditor(line.ui)
        editor.field(Slot(1)) { pair.copy(tap = TapIds.SCREENSHOT) }
        val route = Route(ScreenId.FIELD, slot = Slot(1))
        for (declined in listOf(true, false)) build(FieldScreen, route, editor, declined) { f, _ ->
            val row = f.elements.filterIsInstance<Row>().single { it.id.id == "rTap" }
            assertEquals("Needs your OK".takeIf { declined }, row.tag?.text)
            val said = f.stops.single { it.id.id == "rTap" }.spoken.label
            assertEquals(declined, "On tap, Needs your OK" in said)
        }
    }

    /** Under the choices, over the example: ● asks again, and the page stays. */
    @Test
    fun theOnTapPageHasABannerThatAsksAgain() {
        val route = Route(ScreenId.ON_TAP, slot = Slot(1))
        for (tap in TapIds.OFFERED) for (declined in listOf(true, false)) {
            val editor = FakeEditor(line.ui)
            editor.field(Slot(1)) { pair.copy(tap = tap) }
            build(OnTapScreen, route, editor, declined) { frame, ctx ->
                val options = frame.elements.filterIsInstance<Option>()
                val banner = options.singleOrNull { it.variant == OptionVariant.WARNING }
                if (!declined || tap !in TapIds.CAPTURES) {
                    assertNull(tap.value, banner)
                    return@build
                }
                assertEquals(listOf("Needs your OK"), banner?.title)
                val last = options.last { it.id.id.startsWith("tap-") }
                assertTrue(banner!!.rect.y >= last.rect.y + last.rect.h)
                val before = asked
                assertNull(frame.stops.single { it.id.id == "needsOk" }.press(ctx))
                assertEquals(before + 1, asked)
                assertEquals("the pick stays", tap, editor.ui.fields[0].tap)
            }
        }
    }
}
