package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.model.gen.AppInfoGen
import com.alex.karoo.doppio.app.shell.ScreenId
import com.alex.karoo.doppio.app.shell.gen.QrMatrixGen
import com.alex.karoo.doppio.app.shell.harness.ScreenParity
import com.alex.karoo.doppio.ui.Qr
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.kit.Dims
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `contrib`: the page equals the design in every exported state and five languages, the walk of a
 * page without stops passes over the real page, and what no fixture line holds: the QR matrix.
 */
class ContribScreenTest {
    @Test
    fun equalsTheDesignInEveryStateAndLanguage() {
        val lines = ScreenParity.check(ScreenId.CONTRIB)
        println("contrib: $lines fixture lines equal")
    }

    /** ▲ ▼ and ● do nothing on a page without stops that fits the screen; ◀ leaves. */
    @Test
    fun theWalkOfAPageWithoutStopsPasses() {
        println("contrib: ${SettingsAndTextPages.replayWalks("page_without_stops")} walks replayed")
    }

    /** The QR code carries the repository's matrix, centred; no fixture line holds the matrix. */
    @Test
    fun theQrCodeCarriesTheRepositorysMatrixCentred() {
        val frame = ContribScreen.build(SettingsAndTextPages.ctx(ScreenId.CONTRIB))
        val qr = frame.elements.single { it.id.id == "qr" } as Qr
        assertEquals(QrMatrixGen.rows, qr.rows)
        assertEquals(Dims.SCREEN_W.toDouble(), 2 * qr.rect.x + qr.rect.w, 0.0)
        assertEquals(qr.rect.w, qr.rect.h, 0.0)
    }

    @Test
    fun theStepsHaveNoPictureAndTheAddressComesFromAppInfo() {
        val frame = ContribScreen.build(SettingsAndTextPages.ctx(ScreenId.CONTRIB))
        assertTrue(frame.stops.isEmpty())
        assertNull(frame.start)
        val steps = frame.elements.filterIsInstance<Step>()
        assertEquals(listOf(1, 2), steps.map { it.n })
        steps.forEach { assertNull(it.id.id, it.picture) }
        val url = frame.elements.single { it.id.id == "url" } as Text
        assertEquals(listOf(AppInfoGen.shortUrl), url.lines)
        assertEquals(TextAlign.CENTER, url.align)
    }
}
