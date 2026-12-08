package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil

/**
 * `licences`: the page equals the design in every exported state and five languages, with the
 * design's lines as its notices; and a notices file of many lines, as the app ships one.
 */
class LicencesScreenTest {
    @Test
    fun equalsTheDesignInEveryStateAndLanguage() {
        val lines = ScreenParity.check(ScreenId.LICENCES)
        println("licences: $lines fixture lines equal")
    }

    /** Every line of the text is a line of `Lines`, the text as high as its lines. */
    @Test
    fun aNoticesFileOfManyLinesShowsEveryLine() {
        val notices = (1..40).joinToString("\n") { n ->
            if (n % 5 == 0) "" else "Library $n, a licence whose name runs past the end of a line"
        }
        val ctx = SettingsAndTextPages.ctx(ScreenId.LICENCES, notices = notices)
        val frame = LicencesScreen.build(ctx)
        val text = frame.elements.single { it.id.id == "p" } as Text
        val style = TextStyle.BODY
        val expected = Lines.split(notices, style, Dims.COL_W.toDouble(), ctx.measure)
        assertTrue(expected.size > notices.lines().size)
        assertEquals(expected, text.lines)
        assertEquals(Heights.bodyText(expected.size), text.rect.h, 1e-9)
        assertEquals(ceil(expected.size * style.sizePx * style.pitch), text.rect.h, 1e-9)
        assertTrue(frame.contentHeight > Dims.SCREEN_H)
        assertTrue(frame.stops.isEmpty())
        assertNull(frame.start)
    }
}
