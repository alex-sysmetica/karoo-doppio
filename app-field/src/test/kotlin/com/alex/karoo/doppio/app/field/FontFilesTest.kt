package com.alex.karoo.doppio.app.field

import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.FixtureLoader
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import com.alex.karoo.doppio.app.core.i18n.StringTables
import com.alex.karoo.doppio.app.core.i18n.gen.FieldNameChars
import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.gen.LanguageTableGen
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bundled font files are the ones the chains name, and they cover what a field draws. */
class FontFilesTest {

    /**
     * Nine Plex files and no other: the Karoo's own fonts are never bundled. Hidden files are not
     * counted: no build packs the one a file browser leaves in a folder.
     */
    @Test
    fun theFontFolderHoldsTheFilesOfTheChainsOnly() {
        assertEquals(
            PlexFile.entries.map { "${it.fileName}.ttf" }.sorted(),
            checkNotNull(fontFolder.list { _, name -> !name.startsWith(".") }).sorted(),
        )
    }

    @Test
    fun eachFileIsTheResourceOfItsName() {
        val fonts = R.font::class.java
        PlexFile.entries.forEach { file ->
            assertEquals(file.name, fonts.getField(file.fileName).getInt(null), file.res)
        }
    }

    @Test
    fun eachFileHasTheWeightItsChainsCountOn() {
        PlexFile.entries.forEach { assertEquals(it.name, it.weight, ttf(it).weight) }
    }

    @Test
    fun onlySansIsVariableAndItsAxesReachEveryLink() {
        PlexFile.entries.filterNot { it == PlexFile.SANS }.forEach {
            assertEquals(it.name, emptyMap<String, ClosedRange<Double>>(), ttf(it).axes)
        }
        val axes = ttf(PlexFile.SANS).axes
        val links = PlexFamily.entries.flatMap { family ->
            PlexChains.WEIGHTS.flatMap { PlexChains.of(family, it).links }
        }.filter { it.file == PlexFile.SANS }
        assertTrue(links.isNotEmpty())
        links.forEach { link ->
            assertTrue("$link", link.weight.toDouble() in axes.getValue("wght"))
            assertTrue("$link", checkNotNull(link.width).toDouble() in axes.getValue("wdth"))
        }
    }

    /** The reason for the second link of a condensed chain. */
    @Test
    fun condensedHasNoCyrillicAndSansHas() {
        assertFalse(ttf(PlexFile.CONDENSED_MEDIUM).covers('Ж'))
        assertTrue(ttf(PlexFile.SANS).covers('Ж'))
    }

    /** The reason for the second link of a mono chain (KE-32). */
    @Test
    fun monoHasNoJapaneseAndSansJpHas() {
        assertFalse(ttf(PlexFile.MONO).covers('オ'))
        PlexChains.WEIGHTS.forEach {
            val japanese = PlexChains.of(PlexFamily.MONO, it).links.last().file
            assertTrue("$it", ttf(japanese).covers('オ'))
        }
    }

    /**
     * The words the app draws in the mono face, as they are and in capitals, in every language of
     * the table and in both voices: the eyebrow on `done`, the On / Off word, the NEW badge, the
     * tape's words and the empty cup (KE-32). Else the device draws them in the system's fallback
     * font.
     */
    @Test
    fun theMonoChainsCoverEveryMonoWord() {
        val ids = listOf(
            StringIds.DONE_EYEBROW,
            StringIds.ON,
            StringIds.OFF,
            StringIds.BADGE_NEW,
            StringIds.COMING_IN_A_LATER_UPDATE,
            StringIds.EMPTY_CUP,
            StringIds.SPECIALTY_CUP,
        )
        PlexChains.WEIGHTS.forEach { weight ->
            val chain = PlexChains.of(PlexFamily.MONO, weight).links.map { ttf(it.file) }
            LanguageTableGen.rows.map { it.id }.forEach { lang ->
                listOf(false, true).forEach { mechanic ->
                    val strings = StringTables.strings(lang, mechanic)
                    ids.forEach { id ->
                        val missing = (strings[id] + strings[id].uppercase(Locale.ROOT))
                            .filter { ch -> chain.none { it.covers(ch) } }
                        val where = "${lang.value} ${id.value}, mechanic $mechanic, at $weight"
                        assertEquals(where, "", missing)
                    }
                }
            }
        }
    }

    /** In every language of the table, so a new one is checked as it is added. */
    @Test
    fun theLabelAndChipChainsCoverEveryFieldName() {
        val type = FieldTokensGen.type
        val weights = listOf(type.label.weight, FieldTokensGen.proposal.zoneChip.weight)
        weights.forEach { weight ->
            val chain = PlexChains.of(PlexFamily.CONDENSED, weight).links.map { ttf(it.file) }
            LanguageTableGen.rows.map { it.id }.forEach { lang ->
                val missing = FieldNameChars.of(lang).filter { ch -> chain.none { it.covers(ch) } }
                assertEquals("${lang.value} at $weight", "", missing)
            }
        }
    }

    /**
     * The recorded measurements were made with these very files. One other byte, and the device
     * no longer measures what was recorded.
     */
    @Test
    fun eachFileIsTheOneTheRecordingMeasured() {
        val recorded = RecordedFiles.read(RecordedFiles.METRICS) { gz ->
            val text = GZIPInputStream(gz).bufferedReader().readText()
            Json.parseToJsonElement(text).jsonObject.getValue("fonts").jsonArray.associate {
                val font = it.jsonObject
                font.getValue("name").jsonPrimitive.content to
                    font.getValue("sha256").jsonPrimitive.content
            }
        }
        val shipped = PlexFile.entries.associate {
            "${it.fileName}.ttf" to sha256(fontFile(it).readBytes())
        }
        assertEquals(recorded.toSortedMap(), shipped.toSortedMap())
    }

    /** Else the device would measure the system's own fallback font there. */
    @Test
    fun theChainsCoverEveryRecordedText() {
        val type = FieldTokensGen.type
        val weights = mapOf(
            Face.VALUE to type.number.standInWeight,
            Face.LABEL to type.label.weight,
            Face.CHIP to FieldTokensGen.proposal.zoneChip.weight,
        )
        val queries = RecordedFiles.read(RecordedFiles.METRICS, FixtureLoader::textQueries)
        assertEquals(Face.entries.toSet(), queries.map { it.face }.toSet())
        queries.groupBy { it.face }.forEach { (face, of) ->
            val links = PlexChains.of(PlexFamily.CONDENSED, weights.getValue(face)).links
            val chain = links.map { ttf(it.file) }
            val missing = of.flatMap { it.text.toSet() }.toSet()
                .filter { ch -> chain.none { it.covers(ch) } }
            assertEquals("$face", emptyList<Char>(), missing)
        }
    }

    /** The glyphs of a value, the minus and the units in it included. */
    @Test
    fun theStandInCoversAValue() {
        val chain = PlexChains.of(PlexFamily.CONDENSED, FieldTokensGen.type.number.standInWeight)
        val file = ttf(chain.links.first().file)
        assertEquals("", "0123456789.:-/%h".filterNot(file::covers))
    }

    @Test
    fun theFontLicenceShips() {
        val licence = File("src/main/assets/licences/OFL.txt").absoluteFile
        assertTrue(licence.readText().contains("SIL Open Font License, Version 1.1"))
    }

    private companion object {
        /** The test runs in the module's folder. */
        val fontFolder: File = File("src/main/res/font").absoluteFile

        val read = mutableMapOf<PlexFile, Ttf>()

        fun fontFile(file: PlexFile): File = fontFolder.resolve("${file.fileName}.ttf")

        fun ttf(file: PlexFile): Ttf = read.getOrPut(file) { Ttf(fontFile(file).readBytes()) }

        fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
    }
}

/** What these tests read of a TrueType file: its weight, its axes and its characters. */
private class Ttf(bytes: ByteArray) {
    private val data = ByteBuffer.wrap(bytes)

    /** The offset of each table. */
    private val tables: Map<String, Int> = (0 until u16(4)).associate { i ->
        tag(12 + 16 * i) to data.getInt(12 + 16 * i + 8)
    }

    val weight: Int = u16(tables.getValue("OS/2") + 4)

    /** The lowest and the highest value of each axis. */
    val axes: Map<String, ClosedRange<Double>> = readAxes()

    private val chars: Set<Int> = readChars()

    fun covers(ch: Char): Boolean = ch.code in chars

    private fun readAxes(): Map<String, ClosedRange<Double>> {
        val fvar = tables["fvar"] ?: return emptyMap()
        val first = fvar + u16(fvar + 4)
        return (0 until u16(fvar + 8)).associate { i ->
            val axis = first + i * u16(fvar + 10)
            tag(axis) to fixed(axis + 4)..fixed(axis + 12)
        }
    }

    /** The characters of every sub-table of format 4: the basic plane. */
    private fun readChars(): Set<Int> {
        val cmap = tables.getValue("cmap")
        val subtables = (0 until u16(cmap + 2)).map { cmap + data.getInt(cmap + 8 + 8 * it) }
        return subtables.filter { u16(it) == 4 }.flatMap { segments(it) }.toSet()
    }

    private fun segments(table: Int): List<Int> {
        val size = u16(table + 6)
        val ends = table + 14
        val starts = ends + size + 2
        val deltas = starts + size
        val ranges = deltas + size
        return (0 until size step 2).flatMap { at ->
            (u16(starts + at)..u16(ends + at)).filter { ch ->
                val range = u16(ranges + at)
                val glyph = when (range) {
                    0 -> ch + u16(deltas + at)
                    else -> u16(ranges + at + range + 2 * (ch - u16(starts + at)))
                }
                ch != 0xFFFF && glyph and 0xFFFF != 0
            }
        }
    }

    private fun u16(at: Int): Int = data.getShort(at).toInt() and 0xFFFF

    private fun fixed(at: Int): Double = data.getInt(at) / 65536.0

    private fun tag(at: Int): String = String(ByteArray(4) { data.get(at + it) }, Charsets.US_ASCII)
}
