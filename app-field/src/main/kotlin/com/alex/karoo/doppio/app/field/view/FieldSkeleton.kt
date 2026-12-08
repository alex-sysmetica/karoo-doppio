package com.alex.karoo.doppio.app.field.view

import com.alex.karoo.doppio.app.core.field.Layout

/**
 * The skeleton a field's card shows while its preview is still being planned: stand-in C of
 * KE-101, the owner's pick of 2026-12-08. Static grey shapes in the preview cell (238 × 126 px)
 * where the field of its layout draws its parts, read off the Karoo's own previews:
 *
 * - [Layout.BASELINE]: the two icons side by side at the top left, the name at the top right,
 *   and at the bottom the second value beside the main value, on one line.
 * - [Layout.HEADER]: the icons one under the other at the left; at the right the name, the
 *   second value under it, and the main value below them. The second value stands on the right
 *   (KE-99).
 *
 * No motion: a still card costs no battery. The shapes are in the card's own pixels, before the
 * view's scale. Plain Kotlin, so a JVM test reaches it.
 */
object FieldSkeleton {
    /** One grey shape: its box at [x], [y], [w] × [h] in the cell's px, its corner radius [r]. */
    data class Bone(val x: Float, val y: Float, val w: Float, val h: Float, val r: Float)

    /** The shapes of a field in [layout]. */
    fun bones(layout: Layout): List<Bone> = when (layout) {
        Layout.BASELINE -> BASELINE
        Layout.HEADER -> HEADER
    }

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
}
