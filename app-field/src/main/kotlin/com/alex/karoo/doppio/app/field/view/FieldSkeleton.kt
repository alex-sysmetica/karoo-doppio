package com.alex.karoo.doppio.app.field.view

import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.SpecialCell
import kotlin.math.roundToInt

/**
 * The skeleton a field's card shows while its preview is still being planned: stand-in C of
 * KE-101. Static grey shapes in the preview cell (238 × 126 px) where the field of its layout
 * draws its parts, read off the Karoo's own previews:
 *
 * - [Layout.BASELINE]: the two icons side by side at the top left, the name at the top right,
 *   and at the bottom the second value beside the main value, on one line.
 * - [Layout.HEADER]: the icons one under the other at the left; at the right the name, the
 *   second value under it, and the main value below them. The second value stands on the right
 *   (KE-99).
 *
 * A row of three cards (KE-201) has a skeleton of its own ([row]): the parts of Header for each,
 * and the lines between them, in the cell the app shows a specialty field in. One of its cards
 * alone, as the settings of a card show it, has that card's part ([rowCard]). The row in small of a
 * list has them in small ([smallRow], KE-221).
 *
 * No motion: a still card costs no battery. The shapes are in the card's own pixels, before the
 * view's scale. Plain Kotlin, so a JVM test reaches it.
 */
object FieldSkeleton {
    /** One grey shape: its box at [x], [y], [w] × [h] in the cell's px, its corner radius [r]. */
    data class Bone(val x: Float, val y: Float, val w: Float, val h: Float, val r: Float)

    /**
     * A field's card of [w] × [h] with its [bones], and the left edges of the [lines] in it.
     * [round]: its corners' radius in shares of a field's.
     */
    data class Card(
        val w: Int,
        val h: Int,
        val bones: List<Bone>,
        val lines: List<Int> = emptyList(),
        val round: Float = 1f,
    )

    /** The card of a field in the preview cell, with its [bones]. */
    fun card(bones: List<Bone>): Card = Card(PreviewCell.W, PreviewCell.H, bones)

    /**
     * The card of a specialty field with a card in it for each of [seconds]: whether that one has
     * a second value, `null` for an empty card, which has no shapes. Without [icons] (Data icons
     * off) none has an icon.
     */
    fun row(seconds: List<Boolean?>, icons: Boolean): Card {
        val step = (SpecialCell.W - SpecialCell.CARD_W) / (seconds.size - 1)
        val bones = seconds.flatMapIndexed { i, second ->
            if (second == null) return@flatMapIndexed emptyList()
            drawn(ROW_CARD, second, icons).map { it.copy(x = it.x + i * step) }
        }
        return Card(SpecialCell.W, SpecialCell.H, bones, List(seconds.size - 1) { (it + 1) * step })
    }

    /** [row] in small, as wide as the preview cell and as high as it then is. */
    fun smallRow(seconds: List<Boolean?>, icons: Boolean): Card {
        val scale = PreviewCell.W / SpecialCell.W.toFloat()
        val row = row(seconds, icons)
        return Card(
            PreviewCell.W, (row.h * scale).roundToInt(),
            row.bones.map {
                Bone(it.x * scale, it.y * scale, it.w * scale, it.h * scale, it.r * scale)
            },
            row.lines.map { (it * scale).roundToInt() },
            round = scale,
        )
    }

    /** One card of a specialty field on its own, with or without a [second] value and [icons]. */
    fun rowCard(second: Boolean, icons: Boolean): Card =
        Card(SpecialCell.CARD_W, SpecialCell.H, drawn(ROW_CARD, second, icons))

    /** The shapes of a field in [layout]. */
    fun bones(layout: Layout): List<Bone> = when (layout) {
        Layout.BASELINE -> BASELINE
        Layout.HEADER -> HEADER
    }

    /**
     * The shapes of a field in [layout] that draws only what it has: without [second] (a Single
     * shot) no second value and no second icon; without [icons] (Data icons off) no icon.
     */
    fun bones(layout: Layout, second: Boolean, icons: Boolean): List<Bone> =
        drawn(bones(layout), second, icons)

    private fun drawn(bones: List<Bone>, second: Boolean, icons: Boolean): List<Bone> =
        bones.filterIndexed { i, _ ->
            (icons || i != MAIN_ICON && i != SECOND_ICON) &&
                (second || i != SECOND_ICON && i != SECOND_VALUE)
        }

    private const val MAIN_ICON = 0
    private const val SECOND_ICON = 1
    private const val SECOND_VALUE = 3

    /** Main icon, second icon, name, second value, main value. */
    val BASELINE: List<Bone> = listOf(
        Bone(x = 11f, y = 18f, w = 20f, h = 20f, r = 5f),
        Bone(x = 37f, y = 18f, w = 20f, h = 20f, r = 5f),
        Bone(x = 150f, y = 24f, w = 79f, h = 14f, r = 7f),
        Bone(x = 40f, y = 94f, w = 62f, h = 24f, r = 7f),
        Bone(x = 120f, y = 72f, w = 108f, h = 46f, r = 12f),
    )

    /** Main icon, second icon, name, second value, main value. */
    val HEADER: List<Bone> = listOf(
        Bone(x = 11f, y = 10f, w = 20f, h = 20f, r = 5f),
        Bone(x = 11f, y = 39f, w = 20f, h = 20f, r = 5f),
        Bone(x = 150f, y = 14f, w = 79f, h = 14f, r = 7f),
        Bone(x = 168f, y = 38f, w = 61f, h = 24f, r = 7f),
        Bone(x = 120f, y = 72f, w = 108f, h = 46f, r = 12f),
    )

    /** A card of a row: main icon, second icon, name, second value, main value. */
    val ROW_CARD: List<Bone> = listOf(
        Bone(x = 12f, y = 12f, w = 20f, h = 20f, r = 5f),
        Bone(x = 12f, y = 44f, w = 20f, h = 20f, r = 5f),
        Bone(x = 80f, y = 16f, w = 70f, h = 14f, r = 7f),
        Bone(x = 92f, y = 43f, w = 58f, h = 24f, r = 7f),
        Bone(x = 42f, y = 82f, w = 108f, h = 56f, r = 12f),
    )
}
