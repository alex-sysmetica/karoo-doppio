package com.alex.karoo.doppio.app.core.model

// Every id type is hand-written here. Generators emit constants and rows, never a type.
// Ids are lower_snake strings, except value ids, which keep the SDK constant names.
// Call sites construct an id as ColourId("karoo") and read it as id.value.

/** One field of the app on a ride page, a Blend or a specialty field: the number of its kind. */
sealed interface FieldPlace {
    val n: Int
}

/** One of the Blends, numbered from 1. Storage keys and type ids use [n]: `field.<n>`. */
@JvmInline value class Slot(override val n: Int) : FieldPlace

/** The number of Blends as `:app-core` sees it. It may grow, never shrink. */
object Blends { const val COUNT = 15 }

/**
 * One of the places for a specialty field, numbered from 1. Storage keys and type ids use [n]:
 * `special.<n>`.
 */
@JvmInline value class SpecialSlot(override val n: Int) : FieldPlace

/** The places for specialty fields (KE-201). [COUNT] may grow, never shrink. */
object Specials {
    const val COUNT = 5

    /** The cards of a [SpecialIds.TRIO], and of every stored place: other kinds fill the first. */
    const val CARDS = 3
}

/** A kind of specialty field: one of [SpecialIds.OFFERED]. */
@JvmInline value class SpecialId(val value: String)

/** The kinds of specialty field, in the order of the page that offers them. */
object SpecialIds {
    /** Three cards in one full-width field: side by side, or one under the other in a high one. */
    val TRIO = SpecialId("trio")

    /** The heart rate, its average and a bar of the rider's zones (KE-206). */
    val HEART_RATE = SpecialId("heart_rate")

    /** The same of the power, over as long a time as the rider picks. */
    val POWER = SpecialId("power")

    val OFFERED: List<SpecialId> = listOf(HEART_RATE, POWER, TRIO)
}

/** An app text. The lookup is `Strings[id]`. */
@JvmInline value class StringId(val value: String)

/** A counted text. The lookup is `Strings.plural(id, n)`. */
@JvmInline value class PluralId(val value: String)

/** A field's header name with its short steps. The lookup is `FieldNames.name(id)`. */
@JvmInline value class FieldNameId(val value: String)

/** A value of the catalogue: an SDK constant name, or `doppio:<NAME>` for Doppio's own. */
@JvmInline value class ValueId(val value: String)

/** A picker group or a blend category. The two lists differ: never use one for the other. */
@JvmInline value class GroupId(val value: String)

/** A value icon the field draws. Not an [IconSlot]. */
@JvmInline value class IconId(val value: String)

/** A picture place of the app. */
@JvmInline value class PictureId(val value: String)

/** The rider's colour. */
@JvmInline value class ColourId(val value: String)

/** One of the style presets. Not stored: the picked preset is derived. */
@JvmInline value class PresetId(val value: String)

/** What a tap on a field does: one of [TapIds.OFFERED]. */
@JvmInline value class TapId(val value: String)

/**
 * The On tap choices (KE-38), in the picker's order: a field with [DEFAULT] does what Settings say
 * for all fields (`AppSettings.tap`, KE-238); with [NONE] Doppio attaches no tap to the field, so
 * the Karoo's own long-press stays; [OPEN_BLEND], [OPEN_FIELDS] and [OPEN_STYLE] open a Doppio page
 * alone; [RING_BELL] rings the Karoo's beeper and opens nothing (KE-167). [SCREENSHOT] and
 * [RECORD_VIDEO] capture the Karoo's screen (KE-216). The ids are frozen in `ids.lock`.
 *
 * Up to 1.1.1 `none` was the only None and the default. Nobody could tell it from a field that was
 * never set, so it is [DEFAULT]'s id now, and [NONE] has a new one. Those builds read that as None
 * too.
 */
object TapIds {
    val DEFAULT = TapId("none")
    val NONE = TapId("off")
    val OPEN_BLEND = TapId("open_blend")
    val OPEN_FIELDS = TapId("open_fields")
    val OPEN_STYLE = TapId("open_style")
    val RING_BELL = TapId("ring_bell")
    val SCREENSHOT = TapId("screenshot")
    val RECORD_VIDEO = TapId("record_video")

    /** The choices of one field. */
    val OFFERED: List<TapId> = listOf(
        DEFAULT, NONE, OPEN_BLEND, OPEN_FIELDS, OPEN_STYLE, RING_BELL, SCREENSHOT, RECORD_VIDEO,
    )

    /** The choices for all fields: those without settings or an icon of their own. */
    val FOR_ALL: List<TapId> = listOf(NONE, OPEN_BLEND, OPEN_FIELDS, OPEN_STYLE)

    /** The taps that act on the spot. The field may show an icon of each (`TapMark`). */
    val WITH_ICON: Set<TapId> = setOf(RING_BELL, SCREENSHOT, RECORD_VIDEO)

    /** The taps that capture the screen. */
    val CAPTURES: Set<TapId> = setOf(SCREENSHOT, RECORD_VIDEO)
}

/** A language of the app. */
@JvmInline value class Lang(val value: String)

/** One of the values Doppio computes itself. Not stored: the stored id is its [ValueId]. */
@JvmInline value class DerivedId(val value: String)

/** An icon place of the app's own UI: a row icon, a category icon, a flag, a small mark. */
@JvmInline value class IconSlot(val value: String)
