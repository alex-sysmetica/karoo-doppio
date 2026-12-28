package com.alex.karoo.doppio.app.ui

import com.alex.karoo.doppio.app.core.home.HomeSpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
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
 *
 * The night has a table and pages of its own, `pic_home_art_night` and `pic_home_…_night`
 * (KE-176): the same pieces at the same scales, in larger cells where a window or a lamp throws
 * light round its piece, and [night], what only the night draws.
 */
internal class HomeArt(
    val pages: List<Page>,
    val rider: Rider,
    private val cells: Map<String, List<Cell>>,
    val night: Night? = null,
) {
    /**
     * A page; [pack]: the city, country or place it belongs to, `null` for one all rides need.
     *
     * @param look the end of its picture's name. The night's cells lie elsewhere than the day's, so
     *   a night page goes by its whole name: were it missing, the day's would show wrong pieces.
     */
    class Page(val index: Int, val w: Int, val h: Int, val pack: String?, look: String = "") {
        /** Its picture's name, without `pic_home_`. */
        val name: String = (if (pack != null) "pack_$pack" else "world_$index") + look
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

    /**
     * What the night adds to the picture. A lamp's light ends at most [reach] px beside its piece's
     * box, at the scales the world draws.
     */
    class Night(
        val reach: Int,
        val glow: Glow,
        val beam: Light,
        val under: Light,
        val over: Light,
    )

    /**
     * The light a city leaves in the sky: the cells [cells], drawn behind the middle of each piece
     * whose key begins with [behind], at its scale, on the ground line [ground].
     */
    class Glow(val cells: Array<Cell>, val behind: String, val ground: Double)

    /**
     * A light of the bike: its box on the picture `home_lights` and its corner ([left], [top]) on
     * the Home picture, where it stays.
     */
    class Light(val x: Int, val y: Int, val w: Int, val h: Int, val left: Int, val top: Int)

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
            val night = root["night"]?.jsonObject?.let { night(it, cells) }
            val look = if (night == null) "" else "_night"
            return HomeArt(
                pages = root.getValue("pages").jsonArray.mapIndexed { i, e ->
                    val p = e.jsonArray
                    val pack = p.getOrNull(2)?.jsonPrimitive?.content
                    Page(i, p[0].jsonPrimitive.int, p[1].jsonPrimitive.int, pack, look)
                },
                rider = Rider(ri("x"), ri("y"), ri("w"), ri("h"), ri("cols"), ri("frames")),
                cells = cells,
                night = night,
            )
        }

        private fun night(o: JsonObject, cells: Map<String, List<Cell>>): Night {
            val g = o.getValue("glow").jsonObject
            val lights = o.getValue("lights").jsonObject
            fun light(key: String): Light {
                val n = lights.getValue(key).jsonArray.map { it.jsonPrimitive.int }
                return Light(n[0], n[1], n[2], n[3], n[4], n[5])
            }
            return Night(
                reach = o.getValue("reach").jsonPrimitive.int,
                glow = Glow(
                    cells = cells.getValue(g.getValue("key").jsonPrimitive.content).toTypedArray(),
                    behind = g.getValue("behind").jsonPrimitive.content,
                    ground = g.getValue("y").jsonPrimitive.double,
                ),
                beam = light("beam"),
                under = light("under"),
                over = light("over"),
            )
        }

        /** The middle of [piece], px from its origin at scale 1: a city's glow lies behind it. */
        fun middleOf(piece: HomeSpec.Piece): Double = (piece.w2 / 2.0 - piece.ox2) / 2

        /** The cell to draw a piece at scale [z1000] from: its own, else the largest. */
        fun pick(cells: Array<Cell>, z1000: Int): Cell {
            for (c in cells) if (c.zc == z1000) return c
            return cells[cells.size - 1]
        }
    }
}
