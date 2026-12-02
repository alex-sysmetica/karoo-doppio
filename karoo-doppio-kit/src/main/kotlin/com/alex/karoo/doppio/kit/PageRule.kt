/*
 * Adapted from karoo-common 1.9.1 (KarooType.kt, onPage), from karoo-mountaineer at commit c94ae56.
 * Copyright (c) 2026 Dubadai. MIT License, see karoo-doppio-kit/LICENSE.
 * What changed in this fork: see karoo-doppio-kit/FORK.md.
 */
package com.alex.karoo.doppio.kit

/** The page rule: is a view of a field on the ride page that is on screen. Pure Kotlin. */
object PageRule {

    /**
     * Is a view of this field on the ride page that is on screen?
     *
     * A ride page is 60 grid rows tall. The Karoo stretches the last element of a page into the
     * rows that are left free, but it reports the size the element was set to. So a view belongs
     * to the page when one of the field's elements has the view's grid size, or has its width
     * and its height plus the free rows.
     *
     * [pageGrids]: the grid size (width to height) of every element of the active page.
     * [fieldGrids]: the grid sizes of this field's elements on that page.
     * [view]: the grid size of the view.
     */
    fun onPage(
        pageGrids: List<Pair<Int, Int>>,
        fieldGrids: List<Pair<Int, Int>>,
        view: Pair<Int, Int>,
    ): Boolean {
        val full = pageGrids.filter { it.first >= 60 }.sumOf { it.second }
        val half = pageGrids.filter { it.first < 60 }.sumOf { it.second }
        val free = 60 - (full + (half + 1) / 2)
        return fieldGrids.any {
            it == view || (it.first == view.first && it.second + free == view.second)
        }
    }
}
