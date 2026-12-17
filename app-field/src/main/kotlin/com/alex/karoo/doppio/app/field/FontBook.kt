package com.alex.karoo.doppio.app.field

import android.content.Context
import android.content.res.Resources
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.graphics.fonts.FontStyle
import android.os.Build
import androidx.annotation.FontRes
import androidx.annotation.RequiresApi
import com.alex.karoo.doppio.app.core.field.Face
import com.alex.karoo.doppio.app.core.field.gen.FieldTokensGen
import java.io.IOException
import kotlin.math.abs

/**
 * The only class that creates a [Typeface]: [typeface] serves the field's faces, [plex] the
 * app's own text. It loads every bundled file once, in its constructor, and never changes after
 * that: one instance is shared by every thread.
 *
 * - The value face is the Karoo's own family, found by name. Where the system does not know that
 *   name, [standIn] is true and the bundled stand-in draws the values.
 * - Every other face is bundled: one fallback chain per family and weight ([PlexChains]). Glyphs
 *   fall back one by one, so Latin, Cyrillic and Japanese mix inside one text.
 * - A chain asks one weight of its files ([PlexChain.asks]). Android fakes the bold of each file
 *   it draws that is too light for it ([PlexChain.fakesBold]), file by file: from API 29 nothing
 *   here fakes a bold over a whole chain.
 * - Chains and axis settings need API 29. Below it a face is its chain's first file alone.
 * - A file that does not load is left out of its chains, and an empty chain is the system's
 *   default face. Nothing here throws for a font; the names ([nameOf]) say what was found.
 */
class FontBook(context: Context) {
    /** True when the system does not have the Karoo's value family. */
    internal val standIn: Boolean

    /** The Karoo's own condensed family, or `null` where the system does not have it. */
    internal val systemCondensed: Typeface? = systemFamily(SYSTEM_CONDENSED)

    private val plex: Map<PlexFamily, Map<Int, NamedFace>>

    private val faces: Map<Face, NamedFace>

    init {
        val load: (PlexChain) -> NamedFace = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ChainLoader(context.resources)::load
        } else {
            { chain -> loadFirst(context.resources, chain) }
        }
        plex = PlexFamily.entries.associateWith { family ->
            PlexChains.WEIGHTS.associateWith { load(PlexChains.of(family, it)) }
        }
        val type = FieldTokensGen.type
        val native = systemFamily(type.number.nativeFamily)
        standIn = native == null
        faces = mapOf(
            Face.VALUE to when (native) {
                null -> condensed(type.number.standInWeight)
                else -> NamedFace(native, type.number.nativeFamily)
            },
            Face.LABEL to condensed(type.label.weight),
            Face.CHIP to condensed(FieldTokensGen.proposal.zoneChip.weight),
        )
    }

    fun typeface(face: Face): Typeface = faces.getValue(face).typeface

    fun plex(family: PlexFamily, weight: Int): Typeface = face(family, weight).typeface

    /** What [face] is drawn with: the system family's name, or the chain's files. */
    internal fun nameOf(face: Face): String = faces.getValue(face).name

    /** What [family] is drawn with, one chain per weight. */
    internal fun nameOf(family: PlexFamily): String =
        plex.getValue(family).values.map { it.name }.distinct().joinToString(" | ")

    private fun condensed(weight: Int): NamedFace = face(PlexFamily.CONDENSED, weight)

    private fun face(family: PlexFamily, weight: Int): NamedFace =
        plex.getValue(family).getValue(PlexChains.weight(weight))

    internal companion object {
        /** The Karoo's own name for the family of its labels. */
        const val SYSTEM_CONDENSED = "ibm-plex-sans-condensed"

        /** The system's family of that name. An unknown name gives the default face: `null`. */
        private fun systemFamily(name: String): Typeface? =
            Typeface.create(name, Typeface.NORMAL).takeIf { it != Typeface.DEFAULT }
    }
}

/** The three bundled IBM Plex families. */
enum class PlexFamily { CONDENSED, SANS, MONO }

/** A bundled font file: its resource, its resource name and its weight. */
internal enum class PlexFile(@param:FontRes val res: Int, val fileName: String, val weight: Int) {
    CONDENSED_REGULAR(R.font.plex_sans_condensed_regular, "plex_sans_condensed_regular", 400),
    CONDENSED_MEDIUM(R.font.plex_sans_condensed_medium, "plex_sans_condensed_medium", 500),
    CONDENSED_SEMIBOLD(R.font.plex_sans_condensed_semibold, "plex_sans_condensed_semibold", 600),
    CONDENSED_BOLD(R.font.plex_sans_condensed_bold, "plex_sans_condensed_bold", 700),

    /** Weight and width are axes: [weight] is the file's own, where no axis is set. */
    SANS(R.font.plex_sans_variable, "plex_sans_variable", 400),
    MONO(R.font.plex_mono_medium, "plex_mono_medium", 500),
    JP_REGULAR(R.font.plex_sans_jp_regular, "plex_sans_jp_regular", 400),
    JP_MEDIUM(R.font.plex_sans_jp_medium, "plex_sans_jp_medium", 500),
    JP_SEMIBOLD(R.font.plex_sans_jp_semibold, "plex_sans_jp_semibold", 600),
}

/**
 * One file of a chain at [weight]: the weight Android takes the file to have, which is also the
 * value of its weight axis for the variable file. [width] is set for the variable file only: its
 * axis value.
 */
internal data class ChainLink(val file: PlexFile, val weight: Int, val width: Int? = null) {
    val name: String get() = if (width == null) file.fileName else "${file.fileName} $axes"

    /** The axis values, as a font's variation settings. */
    val axes: String get() = "'wdth' $width, 'wght' $weight"
}

/**
 * The files a typeface falls through, in order, and the weight the typeface [asks] of them: its
 * style. Android matches each file it draws against that weight, and fakes the bold of a file
 * that is too light for it ([fakesBold]).
 */
internal data class PlexChain(val links: List<ChainLink>, val asks: Int) {
    /**
     * Android's rule, file by file: from an asked [FAKE_BOLD_FROM] up, a file [FAKE_BOLD_GAP] or
     * more below the asked weight is drawn with a fake bold.
     */
    fun fakesBold(link: ChainLink): Boolean =
        asks >= FAKE_BOLD_FROM && asks - link.weight >= FAKE_BOLD_GAP

    /** [link]'s name in a report, marked where Android fakes its bold. */
    fun nameOf(link: ChainLink): String =
        if (fakesBold(link)) "${link.name} fake bold" else link.name

    companion object {
        const val FAKE_BOLD_FROM = 600
        const val FAKE_BOLD_GAP = 200
    }
}

/**
 * The chain of every family and weight.
 *
 * - Plex Sans Condensed has no Cyrillic, so its chain goes on with Plex Sans at 75 % width, the
 *   same design.
 * - Every chain ends in Plex Sans JP, Plex Mono's too: Plex Mono has no Japanese (KE-32).
 * - Japanese has no weight above 600, so a heavier chain takes 600.
 * - A Condensed or Sans chain asks its own weight: no file of it is so light that Android fakes
 *   its bold.
 * - Plex Mono is bundled at 500 only. From 600 up a Mono chain asks [MONO_BOLD_ASKS], 200 above
 *   the Mono file: Android fakes that file's bold, and draws Plex Sans JP 600, 100 below, as it
 *   is. A bold put over the whole chain would ask 800 and fake the Japanese file's bold too.
 */
internal object PlexChains {
    /** The weights a typeface is built for. */
    val WEIGHTS = listOf(400, 500, 600, 700)

    private const val CONDENSED_WIDTH = 75
    private const val NORMAL_WIDTH = 100
    private const val MONO_BOLD_FROM = 600

    /** What a Mono chain asks from [MONO_BOLD_FROM] up. */
    private val MONO_BOLD_ASKS = PlexFile.MONO.weight + PlexChain.FAKE_BOLD_GAP

    private val condensed = listOf(
        PlexFile.CONDENSED_REGULAR,
        PlexFile.CONDENSED_MEDIUM,
        PlexFile.CONDENSED_SEMIBOLD,
        PlexFile.CONDENSED_BOLD,
    )
    private val japanese = listOf(
        PlexFile.JP_REGULAR,
        PlexFile.JP_MEDIUM,
        PlexFile.JP_SEMIBOLD,
    )

    /** The weight of [WEIGHTS] nearest to [asked]: the heavier of two that are as near. */
    fun weight(asked: Int): Int = WEIGHTS.nearestTo(asked) { it }

    fun of(family: PlexFamily, asked: Int): PlexChain {
        val weight = weight(asked)
        return when (family) {
            PlexFamily.CONDENSED -> PlexChain(
                listOf(fixed(condensed, weight), sans(weight, CONDENSED_WIDTH), japanese(weight)),
                asks = weight,
            )
            PlexFamily.SANS -> PlexChain(
                listOf(sans(weight, NORMAL_WIDTH), japanese(weight)),
                asks = weight,
            )
            PlexFamily.MONO -> PlexChain(
                listOf(ChainLink(PlexFile.MONO, PlexFile.MONO.weight), japanese(weight)),
                asks = if (weight >= MONO_BOLD_FROM) MONO_BOLD_ASKS else weight,
            )
        }
    }

    private fun sans(weight: Int, width: Int) = ChainLink(PlexFile.SANS, weight, width)

    private fun japanese(weight: Int) = fixed(japanese, weight)

    private fun fixed(files: List<PlexFile>, weight: Int): ChainLink {
        val file = files.nearestTo(weight) { it.weight }
        return ChainLink(file, file.weight)
    }

    private fun <T> List<T>.nearestTo(weight: Int, of: (T) -> Int): T =
        asReversed().minBy { abs(of(it) - weight) }
}

/** A typeface with the name it goes by in a report. */
private class NamedFace(val typeface: Typeface, val name: String)

private fun defaultFace(chain: PlexChain): NamedFace =
    NamedFace(Typeface.DEFAULT, "the default face, without ${chain.links.first().name}")

/**
 * Below API 29: the chain's first file alone, as it is, or with the system's bold where the chain
 * fakes that file's bold. That face falls back to the system's fonts, whose bold is then faked
 * too: there, Japanese in the mono face is the system's font.
 */
private fun loadFirst(resources: Resources, chain: PlexChain): NamedFace {
    val first = chain.links.first()
    return try {
        val font = resources.getFont(first.file.res)
        val faked = chain.fakesBold(first)
        val face = if (faked) Typeface.create(font, Typeface.BOLD) else font
        val bold = if (faked) " fake bold" else ""
        NamedFace(face, "${first.file.fileName}$bold alone (API ${Build.VERSION.SDK_INT})")
    } catch (_: Resources.NotFoundException) {
        defaultFace(chain)
    }
}

/** Loads each file once and builds the chains from them. */
@RequiresApi(Build.VERSION_CODES.Q)
private class ChainLoader(resources: Resources) {
    private val files: Map<PlexFile, Font?> = PlexFile.entries.associateWith { file ->
        orNull { Font.Builder(resources, file.res).setWeight(file.weight).build() }
    }

    /** One family per link, shared by every chain that has the link: built once. */
    private val families = HashMap<ChainLink, FontFamily?>()

    fun load(chain: PlexChain): NamedFace {
        val found = chain.links.mapNotNull { link -> family(link)?.let { link to it } }
        if (found.isEmpty()) return defaultFace(chain)
        val families = found.map { (_, family) -> family }
        val builder = Typeface.CustomFallbackBuilder(families.first())
        families.drop(1).forEach { builder.addCustomFallback(it) }
        // The style is the weight the chain asks. Android matches each file it draws against it
        // and fakes the bold of a file too light for it (PlexChain.fakesBold); the system's own
        // fallback, behind the chain, takes its weight from it too.
        val style = FontStyle(chain.asks, FontStyle.FONT_SLANT_UPRIGHT)
        val name = found.joinToString(" > ") { (link, _) -> chain.nameOf(link) }
        return NamedFace(builder.setStyle(style).build(), name)
    }

    private fun family(link: ChainLink): FontFamily? = families.getOrPut(link) {
        font(link)?.let { FontFamily.Builder(it).build() }
    }

    /** The link's font: the file as loaded, or the same bytes with the link's axis values. */
    private fun font(link: ChainLink): Font? {
        val file = files[link.file] ?: return null
        if (link.width == null) return file
        return orNull {
            Font.Builder(file.buffer.duplicate())
                .setWeight(link.weight)
                .setFontVariationSettings(link.axes)
                .build()
        }
    }

    /** `null` for a file the system cannot read or does not take as a font. */
    private fun orNull(build: () -> Font): Font? = try {
        build()
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
