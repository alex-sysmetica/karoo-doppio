package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.shell.FieldProbe
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Pill
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The pages a Control Center card opens alone (KE-113): Fields, Style and Settings. At the bottom
 * of the stack their back pill closes Doppio, so it draws the exit mark, as Home's does; opened
 * from another page it keeps the back arrow.
 */
class LinkedPagesTest {
    private val linked = listOf(ScreenId.FIELDS, ScreenId.STYLE, ScreenId.SETTINGS)

    private fun backIcon(screen: ScreenId, root: Boolean): MarkId {
        val ctx = SettingsAndTextPages.ctx(screen, root = root).with(fieldProbe = AnyWidths)
        val frame = Screens.screen(ctx.route).build(ctx)
        return (frame.elements.single { it.id.id == "back" } as Pill).icon
    }

    @Test
    fun aLinkedPageAloneDrawsTheExitMark() {
        for (screen in linked) assertEquals(screen.id, MarkIds.EXIT, backIcon(screen, root = true))
    }

    @Test
    fun aLinkedPageOverAnotherKeepsTheBackArrow() {
        for (screen in linked) assertEquals(screen.id, MarkIds.BACK, backIcon(screen, root = false))
    }

    /** Fields and Style draw fields: any widths will do, only the back pill is looked at. */
    private object AnyWidths : FieldProbe {
        override fun chipWidth(word: String, of: Int, sizePx: Int, meter: Boolean): Double =
            word.length * 10.0

        override fun shownName(
            name: FieldName,
            icons: Int,
            longNames: LongNames,
            cellKey: String,
        ): List<String> = listOf("NAME")

        override fun shortOf(name: FieldName, sizePx: Double, maxW: Double): String = "NAME"
    }
}
