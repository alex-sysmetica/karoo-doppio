package com.alex.karoo.doppio.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * An element at another place takes the places it holds besides its rect along: an option its
 * lead, a panel its inner element, by the same x and y (KE-69).
 */
class ElementAtTest {
    private val box = RectPx(x = 24.0, y = 300.0, w = 432.0, h = 88.0)

    /** A 29 px box in front of the option's title, half way down it. */
    private val sign = Text(
        ElementId("o.lead"),
        RectPx(44.0, 329.5, 29.0, 29.0),
        style = TextStyle.CAPTION,
        lines = listOf("ab"),
    )

    private fun option(lead: Element? = sign) = Option(
        ElementId("o"), box, variant = OptionVariant.VALUE, title = listOf("Speed"),
        sub = emptyList(), lead = lead, flag = null, sample = emptyList(), selected = false,
        enabled = true,
    )

    private fun panel(inner: Element?, rect: RectPx = RectPx(24.0, 100.0, 432.0, 200.0)) =
        Panel(ElementId("p"), rect, inner = inner)

    @Test
    fun anOptionTakesItsLeadAlong() {
        val moved = option().at(RectPx(0.0, 520.5, 480.0, 88.0)) as Option
        assertEquals(RectPx(0.0, 520.5, 480.0, 88.0), moved.rect)
        val lead = checkNotNull(moved.lead)
        assertEquals(RectPx(20.0, 550.0, 29.0, 29.0), lead.rect)
        assertEquals("only the place changes", sign.copy(rect = lead.rect), lead)
    }

    @Test
    fun aPanelTakesItsInnerElementAlong() {
        val field = sign.copy(id = ElementId("p.inner"), rect = RectPx(121.0, 137.0, 238.0, 126.0))
        val moved = panel(field).at(RectPx(24.0, 40.0, 432.0, 200.0)) as Panel
        assertEquals(RectPx(121.0, 77.0, 238.0, 126.0), moved.inner!!.rect)
    }

    /** An inner element that holds a place of its own moves it too, through its own `at`. */
    @Test
    fun anInnerOptionTakesItsLeadAlongToo() {
        val moved = panel(option(), RectPx(24.0, 280.0, 432.0, 128.0))
            .at(RectPx(34.0, 180.0, 432.0, 128.0)) as Panel
        val inner = moved.inner as Option
        assertEquals(RectPx(34.0, 200.0, 432.0, 88.0), inner.rect)
        assertEquals(RectPx(54.0, 229.5, 29.0, 29.0), inner.lead!!.rect)
    }

    /** A new size alone, as a growing text gets, leaves the lead and the inner element. */
    @Test
    fun aNewSizeLeavesThemWhereTheyAre() {
        val taller = option().at(box.copy(h = 120.0)) as Option
        assertEquals(sign.rect, taller.lead!!.rect)
        val inner = sign.copy(id = ElementId("p.inner"))
        val wider = panel(inner).at(RectPx(24.0, 100.0, 456.0, 260.0)) as Panel
        assertSame(inner, wider.inner)
    }

    @Test
    fun atTheSameRectIsTheSameElement() {
        val o = option()
        assertEquals(o, o.at(box))
        assertSame(sign, (o.at(box) as Option).lead)
        val inner = sign.copy(id = ElementId("p.inner"))
        val p = panel(inner)
        assertEquals(p, p.at(p.rect))
        assertSame(inner, (p.at(p.rect) as Panel).inner)
    }

    @Test
    fun withoutALeadOrAnInnerElementOnlyTheRectMoves() {
        val to = RectPx(24.0, 10.0, 432.0, 88.0)
        assertNull((option(lead = null).at(to) as Option).lead)
        assertNull((panel(null).at(to) as Panel).inner)
        assertEquals(to, panel(null).at(to).rect)
    }
}
