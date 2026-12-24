package com.alex.karoo.doppio.app.guard

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A blur is drawn from a bitmap, never live. On the Karoo's graphics chip a live blur needs
 * programs of its own, which are made at the first draw: the first opening of the Colour page
 * after an install stood still for 200 ms (KE-174).
 *
 * `CardShadow` makes the bitmap, so it holds the one call. The knob of a switch blurs a small
 * circle live and stays as it is.
 */
class LiveBlurTest {
    @Test
    fun onlyTheBakedShadowBlurs() {
        val sources = root.listFiles().orEmpty()
            .map { it.resolve("src/main/kotlin") }
            .filter(File::isDirectory)
            .flatMap { folder -> folder.walkTopDown().filter { it.extension == "kt" } }
        assertTrue("No sources under $root", sources.size > 100)
        val blurring = sources
            .filter { blurs(it.readText()) }
            .map { it.nameWithoutExtension }
        assertEquals(listOf("CardShadow", "ToggleMark"), blurring.sorted())
    }

    /** With a receiver before it, or on the receiver of a block. */
    @Test
    fun aCallIsFoundInEitherForm() {
        assertTrue(blurs("paint.setShadowLayer(4f, 0f, 2f, ink)"))
        assertTrue(blurs("Paint().apply { setShadowLayer(4f, 0f, 2f, ink) }"))
        assertFalse(blurs("/** The radius `setShadowLayer` takes. */"))
    }

    private fun blurs(source: String): Boolean = CALLS.any { it in source }

    private companion object {
        val CALLS = listOf("setShadowLayer(", "BlurMaskFilter(", "RenderEffect.create")

        /** The repository: the first folder upwards with the settings file. */
        val root: File = generateSequence(File("").absoluteFile) { it.parentFile }
            .first { it.resolve("settings.gradle.kts").isFile }
    }
}
