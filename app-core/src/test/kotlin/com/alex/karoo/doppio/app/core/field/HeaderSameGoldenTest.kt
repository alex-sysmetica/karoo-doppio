package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.gen.CellTableGen
import com.alex.karoo.doppio.app.core.field.layout.HeaderLayout
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Header's Same-for-all sizes and fits as they were before the search was made fast (KE-101),
 * pinned so the new search cannot change them unseen. HeaderSameSearchTest holds the search to
 * a full search, but both share the fit, so a change to the fit itself shows here only.
 *
 * Measured with [Ruler]: made-up measurements, the same on every machine. Each test prints the
 * values it got when they differ; a change that keeps every size and fit never needs a new copy.
 */
class HeaderSameGoldenTest {
    /** Every cell, rider's rules: Secondary size −3 … 3, each by font × line × side. */
    @Test
    fun everyCellKeepsItsSameSizes() {
        val got = LinkedHashMap<String, String>()
        for (m in CellTableGen.all) for (step in -3..3) {
            val styles = buildList {
                for (font in SecondaryFont.entries) for (line in Line.entries) {
                    for (side in Side.entries) {
                        val style = header.copy(secondarySize = step, secondaryFont = font)
                        add(style.copy(line = line, side = side))
                    }
                }
            }
            got["${m.key} $step"] = sizes(m.key, styles)
        }
        same("every cell", CELLS, got)
    }

    /** The preview cell under the settings that change the search. */
    @Test
    fun thePreviewCellKeepsItsSameSizesUnderEverySetting() {
        val got = LinkedHashMap<String, String>()
        for (longNames in LongNames.entries) for (markPlace in MarkPlace.entries) {
            val styles = buildList {
                for (lapAvgBar in listOf(false, true)) for (zoneMeter in listOf(false, true)) {
                    for (line in Line.entries) {
                        add(
                            header.copy(
                                longNames = longNames, markPlace = markPlace,
                                lapAvgBar = lapAvgBar, zoneMeter = zoneMeter, line = line,
                            ),
                        )
                    }
                }
            }
            got["$longNames $markPlace"] = sizes(PreviewCell.KEY, styles)
        }
        same("the preview cell", PREVIEW, got)
    }

    /** Rules other than the rider's, so that every branch of the fit's icon rows runs. */
    @Test
    fun otherRulesKeepTheirSameSizes() {
        val got = LinkedHashMap<String, String>()
        for ((name, rules) in variants) {
            val steps = if (rules === RecordedRules) listOf(0, 3, 5) else listOf(0, 3)
            val styles = buildList {
                for (step in steps) for (line in Line.entries) {
                    add(header.copy(secondarySize = step, line = line, secondaryRules = rules))
                }
            }
            for (m in CellTableGen.all) got["$name ${m.key}"] = sizes(m.key, styles)
        }
        same("other rules", RULES, got)
    }

    /**
     * Every distinct fit the full search makes in the preview cell, with its icon place, by kind
     * of pair: how many, and a hash of them all.
     */
    @Test
    fun thePreviewCellKeepsEveryFitOfTheSearch() {
        val got = LinkedHashMap<String, String>()
        for ((name, style) in fitStyles) {
            val engine = FieldFixtures.engine(Ruler())
            val cell = engine.cell(PreviewCell.KEY)
            val fits = sortedSetOf<String>()
            val le = engine.envFor(style)
            val step = style.secondarySize
            HeaderLayout.searchFits(cell, style, step, le, quick = false) { _, pair, fit ->
                fits += "$pair|$fit"
            }
            val digest = MessageDigest.getInstance("SHA-256")
            fits.forEach { digest.update("$it\n".toByteArray()) }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }.take(HASH)
            got[name] = "${fits.size} $hash"
        }
        same("the preview cell's fits", FITS, got)
    }

    // Helpers.

    /** The Same size of each of [styles] in cell [key], in order. */
    private fun sizes(key: String, styles: List<FieldStyle>): String {
        val engine = FieldFixtures.engine(Ruler())
        val cell = engine.cell(key)
        return styles.joinToString(" ") { engine.sameMainSize(cell, it, env).toString() }
    }

    private fun same(what: String, want: Map<String, String>, got: Map<String, String>) {
        val listing = got.entries.joinToString("\n") { (k, v) -> "            \"$k\" to \"$v\"," }
        assertEquals("$what changed; now:\n$listing", want, got)
    }

    /** The rider's rules, with one setting another way. */
    private class Variant(
        override val secondIconPlace: SecondIconPlace = SecondaryRules.CURRENT.secondIconPlace,
        override val marksKeepClears: Boolean = SecondaryRules.CURRENT.marksKeepClears,
        override val mainIconsStay: Boolean = SecondaryRules.CURRENT.mainIconsStay,
        override val marksMoveRows: Boolean = SecondaryRules.CURRENT.marksMoveRows,
        override val chipIconOnRow: Boolean = SecondaryRules.CURRENT.chipIconOnRow,
    ) : SecondaryRules by SecondaryRules.CURRENT

    private companion object {
        const val HASH = 16

        val header = FieldStyle(
            layout = Layout.HEADER,
            iconOrder = IconOrder.MAIN_FIRST,
            secondarySize = 0,
            side = Side.RIGHT,
            line = Line.BELOW,
            longNames = LongNames.SHORTEN,
            mainSize = MainSize.SAME,
            zoneMeter = true,
            dataIcons = true,
            markPlace = MarkPlace.PER_CATEGORY,
            lapAvgBar = false,
        )
        val env = FieldEnv(cardsOff = false, align = Align.RIGHT, extra = null)

        val variants: List<Pair<String, SecondaryRules>> = listOf(
            "recorded" to RecordedRules,
            "onValue" to Variant(secondIconPlace = SecondIconPlace.ON_VALUE),
            "byRules" to Variant(secondIconPlace = SecondIconPlace.RULES),
            "marksKeepClears" to Variant(marksKeepClears = true),
            "rowsApart" to Variant(mainIconsStay = false),
            "marksMoveRows" to Variant(marksMoveRows = true),
            "chipOffRow" to Variant(chipIconOnRow = false),
        )

        val fitStyles: List<Pair<String, FieldStyle>> = listOf(
            "below" to header,
            "above" to header.copy(line = Line.ABOVE),
            "narrow +2" to header.copy(secondaryFont = SecondaryFont.NARROW, secondarySize = 2),
            "bottom marks, bar" to header.copy(markPlace = MarkPlace.BOTTOM, lapAvgBar = true),
            "recorded 3" to header.copy(secondarySize = 3, secondaryRules = RecordedRules),
            "recorded 3 above" to
                header.copy(secondarySize = 3, line = Line.ABOVE, secondaryRules = RecordedRules),
            "onValue" to header.copy(secondaryRules = Variant(SecondIconPlace.ON_VALUE)),
        )

        val CELLS: Map<String, String> = mapOf(
            "478x200 -3" to "139 136 114 114 140 136 114 114",
            "478x200 -2" to "135 132 109 109 136 131 109 109",
            "478x200 -1" to "131 127 102 102 132 127 99 99",
            "478x200 0" to "127 121 95 95 128 121 92 92",
            "478x200 1" to "110 100 95 95 111 99 92 92",
            "478x200 2" to "93 93 93 93 95 95 92 92",
            "478x200 3" to "93 93 93 93 95 95 92 92",
            "478x190 -3" to "127 124 102 102 128 124 102 102",
            "478x190 -2" to "122 120 96 96 124 118 96 96",
            "478x190 -1" to "118 114 89 89 120 114 86 86",
            "478x190 0" to "114 109 82 82 115 109 79 79",
            "478x190 1" to "99 89 82 82 100 89 79 79",
            "478x190 2" to "99 89 82 82 100 89 79 79",
            "478x190 3" to "99 89 82 82 100 89 79 79",
            "478x148 -3" to "78 75 53 53 79 75 53 53",
            "478x148 -2" to "74 71 47 47 75 70 47 47",
            "478x148 -1" to "70 65 60 60 71 65 60 60",
            "478x148 0" to "65 60 56 56 67 60 53 53",
            "478x148 1" to "65 60 56 56 67 60 53 53",
            "478x148 2" to "65 60 56 56 67 60 53 53",
            "478x148 3" to "65 60 56 56 67 60 53 53",
            "238x148 -3" to "86 85 74 74 85 85 73 73",
            "238x148 -2" to "79 79 71 71 79 79 70 70",
            "238x148 -1" to "75 75 67 67 75 75 66 66",
            "238x148 0" to "71 71 60 60 70 70 60 60",
            "238x148 1" to "67 67 58 58 67 67 56 56",
            "238x148 2" to "61 61 51 51 61 61 51 51",
            "238x148 3" to "65 65 47 47 65 65 47 47",
            "238x126 -3" to "81 77 65 65 81 75 65 65",
            "238x126 -2" to "77 71 63 63 77 71 62 62",
            "238x126 -1" to "74 67 59 59 74 67 59 59",
            "238x126 0" to "71 64 55 55 71 63 55 55",
            "238x126 1" to "67 59 49 49 67 59 48 48",
            "238x126 2" to "63 53 44 44 60 53 42 42",
            "238x126 3" to "57 53 37 37 60 53 37 37",
            "238x126L -3" to "77 71 59 59 77 71 59 59",
            "238x126L -2" to "73 65 58 58 73 65 56 56",
            "238x126L -1" to "70 61 53 53 70 61 52 52",
            "238x126L 0" to "66 57 47 47 63 56 47 47",
            "238x126L 1" to "65 56 47 47 61 56 47 47",
            "238x126L 2" to "62 62 47 47 62 62 47 47",
            "238x126L 3" to "54 54 45 45 54 54 45 45",
            "236x125 -3" to "80 75 63 63 80 74 63 63",
            "236x125 -2" to "76 70 62 62 76 70 60 60",
            "236x125 -1" to "73 65 58 58 73 65 58 58",
            "236x125 0" to "70 63 53 53 70 61 53 53",
            "236x125 1" to "66 57 48 48 66 57 47 47",
            "236x125 2" to "62 52 42 42 59 52 41 41",
            "236x125 3" to "56 52 35 35 59 52 35 35",
            "474x167 -3" to "97 95 72 72 99 95 72 72",
            "474x167 -2" to "93 90 67 67 95 89 67 67",
            "474x167 -1" to "89 85 60 60 90 85 57 57",
            "474x167 0" to "85 79 53 53 86 79 50 50",
            "474x167 1" to "74 65 53 53 75 64 50 50",
            "474x167 2" to "74 65 53 53 75 64 50 50",
            "474x167 3" to "74 65 53 53 75 64 50 50",
            "474x125 -3" to "57 54 35 35 57 54 34 34",
            "474x125 -2" to "53 49 45 45 53 49 43 43",
            "474x125 -1" to "50 45 45 45 50 45 45 45",
            "474x125 0" to "47 47 105 105 47 47 105 105",
            "474x125 1" to "47 47 94 94 47 47 94 94",
            "474x125 2" to "47 47 84 84 47 47 84 84",
            "474x125 3" to "47 47 73 73 47 47 73 73",
            "478x228 -3" to "147 145 122 122 149 145 122 122",
            "478x228 -2" to "143 140 117 117 145 139 117 117",
            "478x228 -1" to "139 135 110 110 140 135 107 107",
            "478x228 0" to "135 129 103 103 136 129 100 100",
            "478x228 1" to "118 109 103 103 120 107 100 100",
            "478x228 2" to "102 102 102 102 103 103 100 100",
            "478x228 3" to "102 102 102 102 103 103 100 100",
            "478x216 -3" to "135 132 110 110 136 132 110 110",
            "478x216 -2" to "131 128 104 104 132 127 104 104",
            "478x216 -1" to "127 122 97 97 128 122 95 95",
            "478x216 0" to "122 117 90 90 124 117 88 88",
            "478x216 1" to "107 97 90 90 109 97 88 88",
            "478x216 2" to "90 90 90 90 93 93 88 88",
            "478x216 3" to "90 90 90 90 93 93 88 88",
            "478x168 -3" to "86 84 61 61 88 84 61 61",
            "478x168 -2" to "82 79 56 56 84 78 56 56",
            "478x168 -1" to "78 74 49 49 79 74 46 46",
            "478x168 0" to "74 68 64 64 75 68 61 61",
            "478x168 1" to "65 65 64 64 67 67 61 61",
            "478x168 2" to "65 65 64 64 67 67 61 61",
            "478x168 3" to "65 65 64 64 67 67 61 61",
            "478x142 -3" to "67 64 43 43 67 64 40 40",
            "478x142 -2" to "63 59 39 39 63 59 53 53",
            "478x142 -1" to "60 54 50 50 60 54 50 50",
            "478x142 0" to "56 50 53 53 56 49 53 53",
            "478x142 1" to "53 50 53 53 53 49 53 53",
            "478x142 2" to "53 50 53 53 53 49 53 53",
            "478x142 3" to "53 50 53 53 53 49 53 53",
            "238x168 -3" to "94 94 88 88 94 94 87 87",
            "238x168 -2" to "94 94 85 85 94 94 84 84",
            "238x168 -1" to "94 94 81 81 94 94 80 80",
            "238x168 0" to "94 94 74 74 94 94 74 74",
            "238x168 1" to "84 84 71 71 84 84 70 70",
            "238x168 2" to "75 75 65 65 75 75 65 65",
            "238x168 3" to "65 65 60 60 65 65 60 60",
            "238x142 -3" to "88 88 76 76 88 88 76 76",
            "238x142 -2" to "88 82 74 74 88 82 73 73",
            "238x142 -1" to "84 78 70 70 80 78 70 70",
            "238x142 0" to "78 75 66 66 75 74 66 66",
            "238x142 1" to "71 70 60 60 70 70 59 59",
            "238x142 2" to "70 70 55 55 70 70 53 53",
            "238x142 3" to "61 61 48 48 61 61 48 48",
            "238x142L -3" to "78 78 70 70 78 78 70 70",
            "238x142L -2" to "78 78 69 69 78 78 67 67",
            "238x142L -1" to "78 78 65 65 78 78 63 63",
            "238x142L 0" to "68 68 58 58 67 67 58 58",
            "238x142L 1" to "70 70 58 58 70 70 58 58",
            "238x142L 2" to "62 62 58 58 62 62 58 58",
            "238x142L 3" to "54 54 54 54 54 54 54 54",
            "236x141 -3" to "88 88 74 74 88 88 74 74",
            "236x141 -2" to "87 81 73 73 84 81 71 71",
            "236x141 -1" to "82 77 69 69 79 77 69 69",
            "236x141 0" to "77 74 65 65 73 72 65 65",
            "236x141 1" to "70 68 59 59 68 68 58 58",
            "236x141 2" to "70 70 53 53 70 70 52 52",
            "236x141 3" to "61 61 47 47 61 61 47 47",
            "474x188 -3" to "106 103 81 81 107 103 81 81",
            "474x188 -2" to "102 99 75 75 103 97 75 75",
            "474x188 -1" to "97 93 68 68 99 93 65 65",
            "474x188 0" to "93 88 61 61 95 88 59 59",
            "474x188 1" to "82 74 61 61 84 72 59 59",
            "474x188 2" to "82 74 61 61 84 72 59 59",
            "474x188 3" to "82 74 61 61 84 72 59 59",
            "474x141 -3" to "65 63 43 43 65 63 40 40",
            "474x141 -2" to "61 57 38 38 61 57 52 52",
            "474x141 -1" to "59 53 49 49 59 53 49 49",
            "474x141 0" to "54 49 52 52 54 47 52 52",
            "474x141 1" to "54 49 52 52 54 47 52 52",
            "474x141 2" to "54 49 52 52 54 47 52 52",
            "474x141 3" to "54 49 52 52 54 47 52 52",
        )
        val PREVIEW: Map<String, String> = mapOf(
            "SHORTEN PER_CATEGORY" to "64 55 64 55 64 55 64 55",
            "SHORTEN TOP" to "64 55 64 55 64 55 64 55",
            "SHORTEN BOTTOM" to "64 55 64 55 64 55 64 55",
            "WRAP PER_CATEGORY" to "74 74 71 71 74 74 71 71",
            "WRAP TOP" to "74 74 71 71 74 74 71 71",
            "WRAP BOTTOM" to "74 74 71 71 74 74 71 71",
        )
        val RULES: Map<String, String> = mapOf(
            "recorded 478x200" to "111 100 85 84 85 84",
            "recorded 478x190" to "99 88 89 71 89 71",
            "recorded 478x148" to "50 46 52 46 52 46",
            "recorded 238x148" to "73 65 65 55 65 47",
            "recorded 238x126" to "46 53 45 47 45 37",
            "recorded 238x126L" to "55 48 42 47 42 44",
            "recorded 236x125" to "45 52 43 45 43 35",
            "recorded 474x167" to "70 59 67 59 67 59",
            "recorded 474x125" to "42 40 42 40 42 40",
            "recorded 478x228" to "120 109 93 89 93 89",
            "recorded 478x216" to "107 96 85 79 85 79",
            "recorded 478x168" to "59 47 60 47 60 47",
            "recorded 478x142" to "40 40 40 40 40 40",
            "recorded 238x168" to "87 78 77 69 65 60",
            "recorded 238x142" to "70 65 65 58 61 48",
            "recorded 238x142L" to "60 59 58 58 54 54",
            "recorded 236x141" to "69 63 63 56 56 47",
            "recorded 474x188" to "78 67 75 57 75 57",
            "recorded 474x141" to "42 40 42 40 42 40",
            "onValue 478x200" to "121 95 93 93",
            "onValue 478x190" to "109 82 89 82",
            "onValue 478x148" to "60 56 60 56",
            "onValue 238x148" to "71 60 65 47",
            "onValue 238x126" to "64 55 53 37",
            "onValue 238x126L" to "57 47 54 45",
            "onValue 236x125" to "63 53 52 35",
            "onValue 474x167" to "79 53 65 53",
            "onValue 474x125" to "47 105 47 73",
            "onValue 478x228" to "129 103 102 102",
            "onValue 478x216" to "117 90 90 90",
            "onValue 478x168" to "68 64 65 64",
            "onValue 478x142" to "50 53 50 53",
            "onValue 238x168" to "94 74 65 60",
            "onValue 238x142" to "75 66 61 48",
            "onValue 238x142L" to "68 58 54 54",
            "onValue 236x141" to "74 65 61 47",
            "onValue 474x188" to "88 61 74 61",
            "onValue 474x141" to "49 52 49 52",
            "byRules 478x200" to "121 95 93 93",
            "byRules 478x190" to "109 82 89 82",
            "byRules 478x148" to "60 56 60 56",
            "byRules 238x148" to "71 60 65 47",
            "byRules 238x126" to "64 55 53 37",
            "byRules 238x126L" to "57 47 54 45",
            "byRules 236x125" to "63 53 52 35",
            "byRules 474x167" to "79 53 65 53",
            "byRules 474x125" to "47 105 47 73",
            "byRules 478x228" to "129 103 102 102",
            "byRules 478x216" to "117 90 90 90",
            "byRules 478x168" to "68 64 65 64",
            "byRules 478x142" to "50 53 50 53",
            "byRules 238x168" to "94 74 65 60",
            "byRules 238x142" to "75 66 61 48",
            "byRules 238x142L" to "68 58 54 54",
            "byRules 236x141" to "74 65 61 47",
            "byRules 474x188" to "88 61 74 61",
            "byRules 474x141" to "49 52 49 52",
            "marksKeepClears 478x200" to "121 95 93 93",
            "marksKeepClears 478x190" to "109 82 89 82",
            "marksKeepClears 478x148" to "60 50 60 50",
            "marksKeepClears 238x148" to "71 59 65 47",
            "marksKeepClears 238x126" to "64 52 53 37",
            "marksKeepClears 238x126L" to "57 45 54 44",
            "marksKeepClears 236x125" to "63 51 52 35",
            "marksKeepClears 474x167" to "79 53 65 53",
            "marksKeepClears 474x125" to "47 105 47 73",
            "marksKeepClears 478x228" to "129 103 102 102",
            "marksKeepClears 478x216" to "117 90 90 90",
            "marksKeepClears 478x168" to "68 54 65 54",
            "marksKeepClears 478x142" to "50 47 50 47",
            "marksKeepClears 238x168" to "92 73 65 60",
            "marksKeepClears 238x142" to "75 63 61 48",
            "marksKeepClears 238x142L" to "68 56 54 54",
            "marksKeepClears 236x141" to "74 62 61 47",
            "marksKeepClears 474x188" to "88 61 74 61",
            "marksKeepClears 474x141" to "49 49 49 49",
            "rowsApart 478x200" to "121 95 93 93",
            "rowsApart 478x190" to "109 82 89 82",
            "rowsApart 478x148" to "60 56 60 56",
            "rowsApart 238x148" to "71 60 65 47",
            "rowsApart 238x126" to "64 55 53 37",
            "rowsApart 238x126L" to "57 47 54 45",
            "rowsApart 236x125" to "63 53 52 35",
            "rowsApart 474x167" to "79 53 65 53",
            "rowsApart 474x125" to "47 105 47 73",
            "rowsApart 478x228" to "129 103 102 102",
            "rowsApart 478x216" to "117 90 90 90",
            "rowsApart 478x168" to "68 64 65 64",
            "rowsApart 478x142" to "50 53 50 53",
            "rowsApart 238x168" to "94 74 65 60",
            "rowsApart 238x142" to "75 66 61 48",
            "rowsApart 238x142L" to "68 58 54 54",
            "rowsApart 236x141" to "74 65 61 47",
            "rowsApart 474x188" to "88 61 74 61",
            "rowsApart 474x141" to "49 52 49 52",
            "marksMoveRows 478x200" to "121 95 93 93",
            "marksMoveRows 478x190" to "109 82 89 82",
            "marksMoveRows 478x148" to "60 54 60 54",
            "marksMoveRows 238x148" to "71 60 65 47",
            "marksMoveRows 238x126" to "64 55 53 37",
            "marksMoveRows 238x126L" to "57 47 54 45",
            "marksMoveRows 236x125" to "63 53 52 35",
            "marksMoveRows 474x167" to "79 53 65 53",
            "marksMoveRows 474x125" to "47 105 47 73",
            "marksMoveRows 478x228" to "129 103 102 102",
            "marksMoveRows 478x216" to "117 90 90 90",
            "marksMoveRows 478x168" to "68 63 65 63",
            "marksMoveRows 478x142" to "50 47 50 47",
            "marksMoveRows 238x168" to "94 74 65 60",
            "marksMoveRows 238x142" to "75 66 61 48",
            "marksMoveRows 238x142L" to "68 58 54 54",
            "marksMoveRows 236x141" to "74 65 61 47",
            "marksMoveRows 474x188" to "88 61 74 61",
            "marksMoveRows 474x141" to "49 49 49 49",
            "chipOffRow 478x200" to "121 95 93 93",
            "chipOffRow 478x190" to "109 82 89 82",
            "chipOffRow 478x148" to "60 56 60 56",
            "chipOffRow 238x148" to "71 60 65 47",
            "chipOffRow 238x126" to "64 55 53 37",
            "chipOffRow 238x126L" to "57 47 54 45",
            "chipOffRow 236x125" to "63 53 52 35",
            "chipOffRow 474x167" to "79 53 65 53",
            "chipOffRow 474x125" to "47 105 47 73",
            "chipOffRow 478x228" to "129 103 102 102",
            "chipOffRow 478x216" to "117 90 90 90",
            "chipOffRow 478x168" to "68 64 65 64",
            "chipOffRow 478x142" to "50 47 50 47",
            "chipOffRow 238x168" to "94 74 65 60",
            "chipOffRow 238x142" to "75 66 61 48",
            "chipOffRow 238x142L" to "68 58 54 54",
            "chipOffRow 236x141" to "74 65 61 47",
            "chipOffRow 474x188" to "88 61 74 61",
            "chipOffRow 474x141" to "49 49 49 49",
        )
        val FITS: Map<String, String> = mapOf(
            "below" to "975 a779b90fa2588117",
            "above" to "12 8dc9de94a1676b9a",
            "narrow +2" to "975 a1087017269d479a",
            "bottom marks, bar" to "975 a779b90fa2588117",
            "recorded 3" to "2620 e8110ff392cd6667",
            "recorded 3 above" to "234 c576e60c719e71b2",
            "onValue" to "2103 cf22e584fc82765b",
        )
    }
}
