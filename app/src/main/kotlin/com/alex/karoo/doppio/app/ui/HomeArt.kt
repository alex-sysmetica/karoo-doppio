package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.home.HomeSpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Where each piece of the Home world is drawn from: the raw resource `pic_home_art`, written by
 * the Home world's exporter with the pages: `pic_home_world_<n>`, which every ride needs, and
 * `pic_home_pack_<id>`, which it needs only there: a city's, a country's, or that of a place that
 * takes turns ([HomeSpec.turns], as the Dolomites among the mountains). A piece has a cell at the
 * largest scale the world draws it at, and the still's pieces one at each of their own scales, so
 * frame 0 is drawn from cells at their size.
 */
internal class HomeArt(
    val pages: List<Page>,
    val rider: Rider,
    private val cells: Map<String, List<Cell>>,
) {
    /** A page; [pack]: the city, country or place it belongs to, `null` for one all rides need. */
    class Page(val index: Int, val w: Int, val h: Int, val pack: String?) {
        /** Its picture's name, without `pic_home_`. */
        val name: String get() = if (pack != null) "pack_$pack" else "world_$index"
    }

    /**
     * One cell: its scale [zc] (thousandths), its [page], its box there and its origin in it (the
     * piece's origin and ground line), px at 1x.
     */
    class Cell(
        val zc: Int,
        val page: Int,
        val x: Int,
        val y: Int,
        val w: Int,
        val h: Int,
        val ox: Int,
        val oy: Int,
    )

    /** The rider's cell in the still and its sheet: [frames] cells, [cols] a row. */
    class Rider(val x: Int, val y: Int, val w: Int, val h: Int, val cols: Int, val frames: Int)

    /** The cells of [key], by scale, the largest last; `null` when it has none. */
    fun cellsOf(key: String): List<Cell>? = cells[key]

    /** The cells of every piece of [spec], by its id ([HomeSpec.Piece.id]). */
    fun byId(spec: HomeSpec): Array<Array<Cell>?> =
        Array(spec.pieces.size) { cellsOf(spec.pieces[it].key)?.toTypedArray() }

    companion object {
        fun parse(text: String): HomeArt {
            val root = Json.parseToJsonElement(text).jsonObject
            val version = root.getValue("version").jsonPrimitive.int
            require(version == 2) { "an art table of version $version" }
            val cells = LinkedHashMap<String, MutableList<Cell>>()
            for (e in root.getValue("cells").jsonArray) {
                val a = e.jsonArray
                val n = (1..8).map { a[it].jsonPrimitive.int }
                cells.getOrPut(a[0].jsonPrimitive.content) { ArrayList() }
                    .add(Cell(n[0], n[1], n[2], n[3], n[4], n[5], n[6], n[7]))
            }
            for (list in cells.values) list.sortBy { it.zc }
            val r = root.getValue("rider").jsonObject
            fun ri(k: String) = r.getValue(k).jsonPrimitive.int
            return HomeArt(
                pages = root.getValue("pages").jsonArray.mapIndexed { i, e ->
                    val p = e.jsonArray
                    val pack = p.getOrNull(2)?.jsonPrimitive?.content
                    Page(i, p[0].jsonPrimitive.int, p[1].jsonPrimitive.int, pack)
                },
                rider = Rider(ri("x"), ri("y"), ri("w"), ri("h"), ri("cols"), ri("frames")),
                cells = cells,
            )
        }

        /** The cell to draw a piece at scale [z1000] from: its own, else the largest. */
        fun pick(cells: Array<Cell>, z1000: Int): Cell {
            for (c in cells) if (c.zc == z1000) return c
            return cells[cells.size - 1]
        }
    }
}
