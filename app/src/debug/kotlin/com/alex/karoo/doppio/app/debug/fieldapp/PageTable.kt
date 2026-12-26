package com.alex.karoo.doppio.app.debug.fieldapp

import com.alex.karoo.doppio.app.core.field.FieldTokens

/** A cell of a 480 × 800 page: its top-left corner and the key of its cell. */
data class PageCell(val x: Int, val y: Int, val key: String)

/**
 * The page table: which row of a page is full width and which cell key each slot takes, beside
 * the row tops, columns and full-width span of the tokens' page layouts. The map page's cards
 * stack up from the strip's bottom: map3 is a row of two over a full-width row, map4 two rows of
 * two (the measured editor shots behind the tokens).
 */
object PageTable {
    /** The four map pages, with 1 to 4 fields. */
    val MAP_PAGES = listOf("map1", "map2", "map3", "map4")

    /** The size of a Karoo screen. */
    const val PAGE_W = 480
    const val PAGE_H = 800

    /** A row of one full-width cell, or of two half-width ones. */
    enum class Row { FULL, HALVES }

    val ROWS: Map<String, List<Row>> = mapOf(
        "map1" to listOf(Row.FULL),
        "map2" to listOf(Row.HALVES),
        "map3" to listOf(Row.HALVES, Row.FULL),
        "map4" to listOf(Row.HALVES, Row.HALVES),
    )

    /**
     * The Sizes page's cells of each Key Button Icons set, large to small: four full-width,
     * then four half-width. The map-only cells are on the map pages.
     */
    val SIZES_ON = listOf(
        "478x200", "478x190", "478x148", "478x126",
        "238x148", "238x126", "238x126L", "236x125",
    )
    val SIZES_OFF = listOf(
        "478x228", "478x216", "478x168", "478x142",
        "238x168", "238x142", "238x142L", "236x141",
    )

    fun sizes(keyIcons: Boolean): List<String> = if (keyIcons) SIZES_ON else SIZES_OFF

    /** The cells of map page [page], in reading order: row by row, left to right. */
    fun cells(page: String, keyIcons: Boolean, tokens: FieldTokens): List<PageCell> {
        val layouts = if (keyIcons) tokens.page.layouts.on else tokens.page.layouts.off
        val layout = requireNotNull(layouts[page]) { "no page layout $page" }
        val rows = requireNotNull(ROWS[page]) { "no rows for $page" }
        val full = requireNotNull(layout.full) { "$page has no full-width span" }
        val columns = requireNotNull(layout.columns) { "$page has no columns" }
        require(rows.size == layout.tops.size) { "$page: ${rows.size} rows, ${layout.tops}" }
        return rows.zip(layout.tops).flatMap { (row, top) ->
            when (row) {
                Row.FULL -> listOf(PageCell(full[0], top, "${full[1]}x${layout.h}"))
                Row.HALVES -> columns.map { PageCell(it[0], top, "${it[1]}x${layout.h}") }
            }
        }
    }
}
