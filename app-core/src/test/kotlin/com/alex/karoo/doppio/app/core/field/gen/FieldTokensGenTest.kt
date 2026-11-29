package com.alex.karoo.doppio.app.core.field.gen

import com.alex.karoo.doppio.app.core.field.FieldTokens
import org.junit.Assert.assertTrue
import org.junit.Test

/** The value the part `tokens` generates into FieldTokens.kt. */
class FieldTokensGenTest {
    @Test
    fun tokenHashIsALowerCaseSha256() {
        val hash = FieldTokensGen.tokenHash
        assertTrue(hash, Regex("[0-9a-f]{64}").matches(hash))
    }

    @Test
    fun coloursStayRrggbb() {
        val colours = themeColours(FieldTokensGen.colors.light) +
            themeColours(FieldTokensGen.colors.dark) + FieldTokensGen.colors.zones.colours
        assertTrue(colours.isNotEmpty())
        for (colour in colours) assertTrue(colour, Regex("#[0-9A-Fa-f]{6}").matches(colour))
    }

    private fun themeColours(theme: FieldTokens.Colors.ThemeColors): List<String> = listOf(
        theme.pageNoBoundaries, theme.cell, theme.border, theme.text, theme.iconIdle,
        theme.secondary, theme.dialTrack,
    )
}
