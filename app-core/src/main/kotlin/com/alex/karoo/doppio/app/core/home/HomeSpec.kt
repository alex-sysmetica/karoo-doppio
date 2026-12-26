package com.alex.karoo.doppio.app.core.home

import com.alex.karoo.doppio.app.core.home.gen.HomeWorldGen
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The Home world's rules and tables ([HomeWorldGen.json]), read once. Everything the planner
 * reads is a whole number; a fraction where one is planned with stops the read. Maps keep the
 * order of the data, as the planner walks some of them.
 */
class HomeSpec private constructor(root: JsonObject) {
    val version: Int = root.int("version")
    val streams: List<String> = root.strings("streams")

    // ---- Numbers ----
    private val num = root.obj("numbers")
    val s: Int = num.int("S")
    val cx: Int = num.int("CX")
    val w: Int = num.int("W")
    val h: Int = num.int("H")
    val q: Int = num.int("Q")
    val ahead: Int = num.int("AHEAD")
    val due: Int = num.int("DUE")
    val duePrev: Int = num.int("DUE_PREV")
    val hard: Int = num.int("HARD")
    val hardPrev: Int = num.int("HARD_PREV")
    val budgetRoad: Int = num.int("BUDGET_ROAD")
    val lead: Int = num.int("LEAD")
    val lookback: Int = num.int("LOOKBACK")
    val localPlace: Int = num.int("LOCAL_PLACE")
    val townCooldown: Int = num.int("TOWN_COOLDOWN")
    val shareWindow: Int = num.int("SHARE_WINDOW")
    val quietMax: Int = num.int("QUIET_MAX")
    val cityFirst: Int = num.int("CITY_FIRST")
    val horizon: String = num.str("HORIZON")
    val hillsBand: Int = num.int("HILLS_BAND")
    val shares: List<Share> = num.arr("SHARES").map { e ->
        val a = e.jsonArray
        val o = a[1].jsonObject
        Share(
            kind = a[0].str(),
            steps = o.arr("steps").map { it.ints() },
            align = o.intOrNull("align"),
            lead = o.strOrNull("lead"),
            leadBelow = o.intOrNull("leadBelow") ?: 0,
            leadFrom = o.intOrNull("leadFrom") ?: 0,
        )
    }

    // ---- Rows ----
    private val rowsObj = root.obj("rows")
    val rows: Map<String, RowSpec> = rowsObj.arr("list").associate { e ->
        val o = e.jsonObject
        o.str("id") to RowSpec(
            id = o.str("id"),
            n = o.int("n"),
            stream = o.str("stream"),
            step = o.intOrNull("step") ?: 0,
            tries = o.intOrNull("tries") ?: 0,
            cands = o.intOrNull("cands") ?: 0,
            gap = o["gap"]?.jsonArray?.map { g -> g.jsonArray.let { it[0].str() to it[1].ints() } },
            maxEmpty = o.intOrNull("maxEmpty") ?: 0,
            y2 = o.intOrNull("y2") ?: 0,
            z = o.intOrNull("z") ?: 0,
            carZ = o.intOrNull("carZ") ?: 0,
            partGap = o.intOrNull("partGap") ?: 0,
            pitch = o["pitch"]?.ints(),
            skip = o.intOrNull("skip") ?: 0,
        )
    }
    val pools: List<Triple<String, String, List<String>>> = rowsObj.arr("pools").map {
        val a = it.jsonArray
        Triple(a[0].str(), a[1].str(), a[2].strings())
    }
    val fallback: List<Triple<String, String, List<String>>> = rowsObj.arr("fallback").map {
        val a = it.jsonArray
        Triple(a[0].str(), a[1].str(), a[2].strings())
    }
    val yard: List<Pair<String, List<YardEntry>>> = rowsObj.arr("yard").map { e ->
        val a = e.jsonArray
        a[0].str() to a[1].jsonArray.map { p ->
            val q = p.jsonArray
            YardEntry(q[0].str(), q[1].int())
        }
    }
    val near: List<String> = rowsObj.strings("near")
    val yardY2: IntArray = rowsObj.getValue("yardY2").ints()
    val treeY2: Map<String, IntArray> = rowsObj.pairs("treeY2") { it.ints() }
    val farStart: Int = rowsObj.int("farStart")

    // ---- Pieces ----
    /** The art packs a piece may lie in: a city's, a country's, a [turns] place's, or `more`. */
    val packs: List<String> = root.strings("packs")

    /** One row each: its key, w2, h2, ox2, oy2, base2, dw2, its pack (-1: none), what few have. */
    val pieces: List<Piece> = root.arr("pieces").mapIndexed { i, e ->
        val a = e.jsonArray
        val o = if (a.size > 8) a[8].jsonObject else null
        Piece(
            id = i,
            key = a[0].str(),
            w2 = a[1].int(),
            h2 = a[2].int(),
            ox2 = a[3].int(),
            oy2 = a[4].dbl(),
            base2d = a[5].dbl(),
            dw2 = a[6].int(),
            pack = a[7].int().let { if (it < 0) null else packs[it] },
            seat = o?.get("seat")?.jsonArray?.let { it[0].int() to it[1].jsonPrimitive.double },
            rel = o?.get("rel")?.jsonArray?.let { it[0].dbl() to it[1].dbl() },
            app = o?.strOrNull("app"),
            x1 = o?.intOrNull("x1") ?: 0,
        )
    }
    val piece: Map<String, Piece> = pieces.associateBy { it.key }

    // ---- Catalogue ----
    private val cat = root.obj("catalogue")

    /** The families of the pieces that share one; every other piece is its own. */
    val family: Map<String, String> = cat.pairs("family") { it.str() }
    val tags: Map<String, List<String>> = cat.pairs("tags") { it.strings() }
    val noBiome: Map<String, List<String>> = cat.pairs("noBiome") { it.strings() }
    val noCity: Map<String, String> = cat.pairs("noCity") { it.str() }
    val zOf: Map<String, Int> = cat.pairs("z") { it.int() }
    val size: Map<String, Int> = cat.pairs("size") { it.int() }
    val cls: Map<String, List<String>> = cat.pairs("cls") { it.strings() }
    val rotors: Map<String, List<Pair<String, Int>>> = cat.pairs("rotors") { l ->
        l.jsonArray.map { r -> r.jsonArray.let { it[0].str() to it[1].int() } }
    }
    val rotorLaw: Map<String, RotorLaw> = cat.arr("rotorLaw").associate { e ->
        val a = e.jsonArray
        "${a[0].str()}|${a[1].str()}|${a[2].int()}" to RotorLaw(a[3].dbl(), a[4].dbl(), a[5].dbl())
    }
    val front: Map<String, String> = cat.pairs("front") { it.str() }
    val live: Map<String, Live> = cat.pairs("live") { v ->
        val o = v.jsonObject
        Live(o.dbl("hz"), o.getValue("seq").ints(), o["loop"]?.jsonPrimitive?.booleanOrNull == true)
    }
    val wingSeq: IntArray = cat.getValue("wingSeq").ints()
    val places: List<Pair<String, List<String>>> = cat.list("places")
    val props: List<Pair<String, List<String>>> = cat.list("props")
    val nearBiome: List<Pair<String, List<String>>> = cat.list("nearBiome")
    val shadows: Map<String, List<Shadow>> = cat.pairs("shadows") { l ->
        l.jsonArray.map { s -> s.jsonArray.let { Shadow(it[0].dbl(), it[1].dbl(), it[2].str()) } }
    }
    val todayDrop: Int = cat.int("todayDrop")
    val marksT: Int = cat.int("marksT")
    val rider: Rider = cat.obj("rider").let {
        Rider(it.int("x"), it.int("y"), it.int("w"), it.int("h"))
    }

    // ---- Stretches ----
    private val st = root.obj("stretches")
    val kinds: List<String> = st.strings("kinds")

    /** The kinds that are a city's own country: they come only before and after it. */
    val country: Set<String> = st.strings("country").toSet()

    /**
     * A kind whose stretches take turns between places: each its place and the bag its buildings
     * come from. The mountains do: today's, then the Dolomites (KE-190).
     */
    val turns: Map<String, List<Pair<String, String>>> = st.pairs("turns") { l ->
        l.jsonArray.map { t -> t.strings().let { it[0] to it[1] } }
    }
    val len: Map<String, IntArray> = st.pairs("len") { it.ints() }
    val base: Map<String, String> = st.pairs("base") { it.str() }
    val possible: Map<String, List<String>> = st.pairs("possible") { it.strings() }
    val next: Map<String, IntArray> = st.pairs("next") { it.ints() }
    val units: Map<String, TownUnit> = st.arr("units").associate { e ->
        val o = e.jsonObject
        o.str("id") to TownUnit(
            o.str("id"), o.strings("keys"), o.strings("tags"), o.str("place"),
            o["solo"]?.jsonPrimitive?.booleanOrNull == true,
        )
    }
    val bags: List<Pair<String, List<String>>> = st.list("bags")
    val grammar: Map<String, Grammar> = st.pairs("grammar") { v ->
        val o = v.jsonObject
        Grammar(
            bag = o.strOrNull("bag"),
            farmGroup = o.intOrNull("farmGroup") ?: 0,
            openGap = o.intOrNull("openGap") ?: 0,
            openGapS = o["openGapS"]?.ints(),
            empty = o["empty"]?.jsonPrimitive?.booleanOrNull == true,
            slots = o["slots"]?.jsonArray?.map { sl ->
                sl.jsonArray.let { Triple(it[0].int(), it[1].strings(), it[2].strings()) }
            },
            fiveFrom = o.intOrNull("fiveFrom") ?: 0,
            none = o["none"]?.jsonPrimitive?.booleanOrNull == true,
            spread = o.intOrNull("spread") ?: 0,
        )
    }
    val town: Town = st.obj("town").let {
        Town(it.int("pitch"), it.int("over"), it.int("jitter"), it.int("solo"), it.int("partGap"))
    }

    // ---- Features ----
    private val feat = root.obj("features")
    val city: CitySpec = feat.obj("city").let { c ->
        CitySpec(
            near = c.obj("near").let {
                CityNear(it.int("own"), it.int("edge"), it.getValue("in").ints(), it.int("cands"))
            },
            heli = c.obj("heli").let {
                Heli(it.strings("keys"), it.int("at"), it.int("n"), it.int("y2"), it.int("z"))
            },
        )
    }
    val train: LineSpec = line(feat.obj("train"))
    val viaduct: LineSpec = line(feat.obj("viaduct"))
    val castle: CastleSpec = feat.obj("castle").let {
        CastleSpec(
            it.strings("kinds"),
            it.int("p"),
            it.int("minLen"),
            it.str("unit"),
            it.int("cooldown"),
        )
    }
    val rail: RailSpec = feat.obj("rail").let { r ->
        val o = r.obj("open")
        RailSpec(
            mountain = r.arr("mountain")
                .map { m -> m.jsonArray.let { it[0].int() to it[1].str() } },
            openMinLen = o.int("minLen"),
            openP = o.int("p"),
            openAt = o.arr("at").map { m -> m.jsonArray.let { it[0].int() to it[1].str() } },
            segs = r.getValue("segs").ints(),
            span = r.int("span"),
            tries = r.int("tries"),
            step = r.int("step"),
        )
    }
    val anchors: Map<String, List<Anchor>> = feat.pairs("anchors") { l ->
        l.jsonArray.map { e ->
            val a = e.jsonArray
            Anchor(a[0].str(), a[1].strings(), a[2].str(), a[3].int(), a[4].int())
        }
    }
    val companions: List<CompanionSpec> = feat.arr("companions").map { e ->
        val a = e.jsonArray
        CompanionSpec(a[0].str(), a[1].str(), a[2].str(), a[3].int())
    }
    val companionDt: Int = feat.int("companionDt")

    // ---- Cities ----
    private val ct = root.obj("cities")
    val cities: List<City> = ct.arr("list").map { e ->
        val o = e.jsonObject
        City(
            id = o.str("id"),
            sky = o.str("sky"),
            left = o.int("left"),
            right = o.int("right"),
            districts = o.arr("districts").map { d ->
                val x = d.jsonObject
                District(x.str("mid"), x.str("front"), x.strOrNull("ground"), x.placed("on"))
            },
            edges = o.placed("edges"),
            rails = o.placed("rails"),
            seas = o.placed("seas"),
            near = o.strings("near"),
            nearAny = o.strings("nearAny"),
            own = o.strOrNull("own"),
            heli = o["heli"]?.jsonPrimitive?.booleanOrNull == true,
        )
    }

    /** The speed of a city's edge row, in thousandths of the road's. */
    val edgeN: Int = ct.int("edgeN")

    /** How long after one district of a passage the next one passes, in ticks. */
    val apart: Int = ct.int("apart")

    /** Near things in a passage, from and to. */
    val cityNearCount: IntArray = ct.obj("settings").getValue("near").ints()

    /** Stretches of country before the first city. */
    val cityAfter: Int = ct.obj("settings").int("after")

    /** How much longer two cities stand apart when a passage has every district. */
    val allLonger: Double = ct.dbl("allLonger")

    /** What lies flat, bent by its depth: see [Land]. */
    val land: Land = root.obj("land").let {
        Land(
            it.int("horizon"),
            it.getValue("n").ints(),
            it.int("edgeShift"),
            it.int("front"),
            it.pairs("own") { k -> k.str() },
            it.int("fade"),
        )
    }

    /** Each flat picture's left and right end every [groundStep] px of depth, from its middle. */
    val groundStep: Int = root.obj("grounds").int("step")
    val groundEnds: Map<String, List<IntArray?>> = root.obj("grounds").pairs("by") { l ->
        l.jsonArray.map { e -> if (e is JsonNull) null else e.ints() }
    }

    // ---- Rules ----
    val rules: List<Rule> = root.arr("rules").map { e ->
        val o = e.jsonObject
        val a = o["a"]
        val b = o["b"]
        Rule(
            block = o.str("block"),
            a = (a as? JsonPrimitive)?.takeIf { it.isString }?.content,
            b = (b as? JsonPrimitive)?.takeIf { it.isString }?.content,
            aInt = (a as? JsonPrimitive)?.takeIf { !it.isString }?.int() ?: 0,
            bInt = (b as? JsonPrimitive)?.takeIf { !it.isString }?.int() ?: 0,
            rows = o["rows"]?.strings() ?: emptyList(),
            margin = o.intOrNull("margin") ?: 0,
            line = o.strOrNull("line"),
            pad = o.intOrNull("pad") ?: 0,
            who = o.strOrNull("who"),
            window = o.strOrNull("window"),
            unless = o.strOrNull("unless"),
            what = o.strOrNull("what"),
            s = o.intOrNull("s") ?: 0,
            middle = o.intOrNull("middle") ?: 0,
        )
    }

    /** The cooldown named [what] in ticks; 0 when there is none. */
    fun cooldownOf(what: String): Int = rules
        .firstOrNull { it.block == "cooldown" && it.what == what }?.s ?: 0

    // ---- Signs ----
    private val sg = root.obj("signs")
    val tie: Map<String, List<Tie>> = sg.pairs("TIE") { l ->
        l.jsonArray.map { e ->
            val a = e.jsonArray
            Tie(
                a[0].str(),
                a[1].int(),
                (a[2] as? JsonPrimitive)?.takeIf { it.isString }?.content,
                a[3].int(),
            )
        }
    }
    val fill: List<String> = sg.strings("FILL")
    val mfill: List<String> = sg.strings("MFILL")
    val signMin: Int = sg.int("MIN")
    val signFirst: Int = sg.int("FIRST")
    val offsets: IntArray = sg.getValue("OFFSETS").ints()
    val fillGap: IntArray = sg.getValue("FILL_GAP").ints()
    val fillAt: IntArray = sg.getValue("FILL_AT").ints()
    val edge: Int = sg.int("EDGE")
    val postFrom: Int = sg.int("POST_FROM")
    val postEvery: Int = sg.int("POST_EVERY")
    val postSign: Int = sg.int("POST_SIGN")
    val postRail: Int = sg.int("POST_RAIL")
    val stone: List<String> = sg.strings("STONE")
    val stonePad: Int = sg.int("STONE_PAD")
    val wood: String = sg.str("WOOD")
    val post: String = sg.str("POST")
    val railPieces: List<String> = sg.strings("RAIL_PIECES")
    val timber: String = sg.str("TIMBER")

    // ---- Sky ----
    private val sky = root.obj("sky")
    val skyFirst: Int = sky.int("first")
    val skyEvery: IntArray = sky.getValue("every").ints()
    val skyBag: List<String> = sky.strings("bag")
    val birds: List<String> = sky.strings("birds")
    val skyKinds: Map<String, SkyKind> = sky.obj("kinds")
        .mapValues { (_, v) -> skyKind(v.jsonObject) }
    val clouds: SkyKind = skyKind(sky.obj("clouds"))
    val cloudKeys: List<String> = sky.obj("clouds").strings("keys")

    /** A cloud's own band for its top, where the common one would take it too low. */
    val cloudOwnY2: Map<String, IntArray> =
        sky.obj("clouds")["ownY2"]?.jsonObject?.mapValues { (_, v) -> v.ints() } ?: emptyMap()
    val cloudFirst: IntArray = sky.obj("clouds").getValue("first").ints()
    val cloudEvery: IntArray = sky.obj("clouds").getValue("every").ints()
    val waitTries: Int = sky.obj("wait").int("tries")
    val waitAfter: Int = sky.obj("wait").int("after")

    // ---- Opening ----
    private val op = root.obj("opening")
    val openHills: List<OpenHill> = op.arr("hills").map {
        val o = it.jsonObject
        OpenHill(o.str("key"), o.int("x"), o.int("sub"), o.int("idx"))
    }
    val openTrees: List<OpenTree> = op.arr("trees").map {
        val o = it.jsonObject
        OpenTree(o.str("key"), o.int("x"), o.int("y2"), o.str("row"))
    }
    val openYard: List<Pair<String, Int>> = op.arr("yard")
        .map { it.jsonObject.let { o -> o.str("key") to o.int("x") } }
    val openTown: List<Triple<String, String, Int>> = op.arr("town").map {
        val o = it.jsonObject
        Triple(o.str("unit"), o.str("key"), o.int("x"))
    }
    val openPosts: List<Pair<String, Int>> = op.arr("posts")
        .map { it.jsonObject.let { o -> o.str("key") to o.int("x") } }

    /**
     * The still's near pieces (KE-139): each a near pass of one part, drawn with its origin at x on
     * ground line y2.
     */
    val openNear: List<OpenNear> = (op["near"]?.jsonArray ?: emptyList()).map {
        val o = it.jsonObject
        OpenNear(o.str("key"), o.int("x"), o.int("y2"))
    }
    val shapes: List<Shape> = op.arr("SHAPES").map {
        val o = it.jsonObject
        Shape(
            o.str("key"),
            o.int("sub"),
            o.int("idx"),
            o.int("left"),
            o.int("peak"),
            o.int("right"),
        )
    }
    val strip: Int = op.int("STRIP")
    val stripLo: Int = op.int("LO")
    val treesFrom: Int = op.int("TREES_FROM")
    val nearFrom: Int = op.int("NEAR_FROM")
    val postFromM: Int = op.int("POST_FROM_M")

    // ---- Depth ----
    private val dp = root.obj("depth")
    val depthRows: List<String> = dp.strings("rows")
    val treeRows: Set<String> = dp.strings("treeRows").toSet()
    val oneSet: Set<String> = dp.strings("oneSet").toSet()
    val tol: Int = dp.int("tol")
    val clear: Int = dp.int("clear")
    val clearRows: Set<String> = dp.strings("clearRows").toSet()
    val band: Map<String, IntArray> = dp.list2("band") { it.ints() }
    val deepRows: Set<String> = dp.strings("deepRows").toSet()
    val deepHome: Map<String, Int> = dp.pairs("deepHome") { it.int() }
    val minY2: Map<String, Int> = dp.pairs("minY2") { it.int() }
    val treeZTable: IntArray = dp.getValue("treeZ").ints()

    /**
     * What each picture reaches, 2x px from its ground line at scale 1000; rotors (never placed)
     * left out.
     */
    val reach: Map<String, Reach> = dp.arr("reach").mapNotNull { e ->
        val a = e.jsonArray
        val v = (1..3).map { a[it].jsonPrimitive.double }
        val key = a[0].str()
        if (v.any { it != Math.floor(it) }) {
            // Only a rotor (key~rN, turned by the renderer, never placed) may reach a fraction.
            require(key.contains("~r")) { "$key: its reach $v is not whole; the world places it" }
            null
        } else {
            key to Reach(v[0].toInt(), v[1].toInt(), v[2].toInt())
        }
    }.toMap()

    /**
     * A tree's scale (thousandths) at ground line [y2]: as far from the horizon as the square root
     * of its distance.
     */
    fun treeZOf(y2: Int): Int = Math.round(1000 * Math.sqrt(maxOf(1, y2 - 292) / 35.0)).toInt()

    /** A far or middle piece's scale at [y2], from its scale [z0] at its [home] depth. */
    fun zAtDepth(z0: Int, home: Int, y2: Int): Int =
        Math.round((z0.toDouble() * treeZOf(y2)) / treeZOf(home)).toInt()

    private fun line(o: JsonObject) = LineSpec(
        row = o.str("row"),
        kinds = o.strings("kinds"),
        p = o.int("p"),
        at = o["at"]?.ints(),
        beat = o.strOrNull("beat"),
        dt = o.intOrNull("dt") ?: 0,
        start = o.arr("start").map { s -> s.jsonArray.let { it[0].str() to it[1].str() } },
        end = o.arr("end").map { s -> s.jsonArray.let { it[0].str() to it[1].str() } },
        plain = o.str("plain"),
        train = o.strings("train"),
        a = o.getValue("a").ints(),
        c = o.getValue("c").ints(),
        trainP = o.int("trainP"),
        spruces = o["spruces"]?.jsonArray?.map { s ->
            val a = s.jsonArray
            Triple(a[0].str(), a[1].str(), a[2].str())
        } ?: emptyList(),
        spruceP = o.intOrNull("spruceP") ?: 0,
        bridge = o.strOrNull("bridge"),
        bridgeP = o.intOrNull("bridgeP") ?: 0,
        endW2 = o.intOrNull("endW2") ?: 0,
        clear = o.int("clear"),
        farPad = o.intOrNull("farPad") ?: 0,
        midPad = o.intOrNull("midPad") ?: 0,
        nearBand = o.intOrNull("nearBand") ?: 0,
        tags = o["tags"]?.strings() ?: emptyList(),
        tries = o.int("tries"),
        step = o.int("step"),
    )

    private fun skyKind(o: JsonObject) = SkyKind(
        dir = o.str("dir"),
        faces = (o["faces"] as? JsonPrimitive)?.takeIf { it.isString }?.content,
        n = o.getValue("n").ints(),
        y2 = o.getValue("y2").ints(),
        z = o.int("z"),
        places = o["places"]?.strings(),
    )

    class Share(
        val kind: String,
        val steps: List<IntArray>,
        val align: Int?,
        val lead: String?,
        val leadBelow: Int,
        val leadFrom: Int,
    )

    class RowSpec(
        val id: String,
        val n: Int,
        val stream: String,
        val step: Int,
        val tries: Int,
        val cands: Int,
        val gap: List<Pair<String,
        IntArray>>?,
        val maxEmpty: Int,
        val y2: Int,
        val z: Int,
        val carZ: Int,
        val partGap: Int, val pitch: IntArray?, val skip: Int,
    )

    /**
     * A yard plant at its scale. Not a data class: two entries alike are still two (see
     * [WorldRandom.Bag]).
     */
    class YardEntry(val key: String, val z: Int)

    /**
     * A piece: sizes at 2x, its origin in its box, its ground line ([base2d]; a whole number for
     * every piece the world places), the width of its drawing from its origin ([dw2], 0: its box).
     */
    class Piece(
        val id: Int,
        val key: String,
        val w2: Int,
        val h2: Int,
        val ox2: Int,
        val oy2: Double,
        val base2d: Double,
        val dw2: Int,
        val seat: Pair<Int,
        Double>?,
        val rel: Pair<Double,
        Double>?,
        val app: String?,
        val x1: Int,
        val pack: String? = null,
    ) {
        val base2: Int
            get() {
                check(
                    base2d == Math.floor(base2d),
                ) { "$key: its ground line ${base2d} is not whole" }
                return base2d.toInt()
            }
    }

    class RotorLaw(val angleRate: Double, val phase: Double, val amp: Double)
    class Live(val hz: Double, val seq: IntArray, val loop: Boolean)
    class Shadow(val dx: Double, val fy: Double, val key: String)
    class Rider(val x: Int, val y: Int, val w: Int, val h: Int)
    class TownUnit(
        val id: String,
        val keys: List<String>,
        val tags: List<String>,
        val place: String,
        val solo: Boolean,
    )
    class Grammar(
        val bag: String?,
        val farmGroup: Int,
        val openGap: Int,
        val openGapS: IntArray?,
        val empty: Boolean,
        val slots: List<Triple<Int,
        List<String>,
        List<String>>>?,
        val fiveFrom: Int,
        val none: Boolean,
        val spread: Int,
    )
    class Town(val pitch: Int, val over: Int, val jitter: Int, val solo: Int, val partGap: Int)
    class Heli(val keys: List<String>, val at: Int, val n: Int, val y2: Int, val z: Int)

    /**
     * How a passage's near things are drawn: the odds of one of its own ([own], thousandths), how
     * far they keep from its ends ([edge], ticks), where in its share one stands ([inside]).
     */
    class CityNear(val own: Int, val edge: Int, val inside: IntArray, val cands: Int)
    class CitySpec(val near: CityNear, val heli: Heli)

    /** One district: its two house rows, its ground, and what stands on it with its depth. */
    class District(
        val mid: String,
        val front: String,
        val ground: String?,
        val on: List<Pair<String, Int>>,
    )

    /**
     * A city: its skyline, its districts, its edge pieces, railway ends and water, each with its
     * place from the city's middle (px at 2x), and the country it stands in ([own], when it has
     * one of its own).
     */
    class City(
        val id: String,
        val sky: String,
        val left: Int,
        val right: Int,
        val districts: List<District>,
        val edges: List<Pair<String, Int>>,
        val rails: List<Pair<String, Int>>,
        val seas: List<Pair<String, Int>>,
        val near: List<String>,
        val nearAny: List<String>,
        val own: String?,
        val heli: Boolean,
    )

    /**
     * The ground seen from the road: a line d px (2x) below the [horizon] passes at [n]`[d]`
     * thousandths of the road's speed, so what lies flat bends as it goes by. [own] names the
     * ground picture of a country that has one; it comes and goes over [fade] ticks.
     */
    class Land(
        val horizon: Int,
        val n: IntArray,
        val edgeShift: Int,
        val front: Int,
        val own: Map<String, String>,
        val fade: Int,
    )
    class LineSpec(
        val row: String,
        val kinds: List<String>,
        val p: Int,
        val at: IntArray?,
        val beat: String?,
        val dt: Int,
        val start: List<Pair<String,
        String>>,
        val end: List<Pair<String,
        String>>,
        val plain: String,
        val train: List<String>,
        val a: IntArray,
        val c: IntArray,
        val trainP: Int,
        val spruces: List<Triple<String,
        String,
        String>>,
        val spruceP: Int,
        val bridge: String?,
        val bridgeP: Int,
        val endW2: Int,
        val clear: Int,
        val farPad: Int,
        val midPad: Int,
        val nearBand: Int,
        val tags: List<String>,
        val tries: Int, val step: Int,
    )
    class CastleSpec(
        val kinds: List<String>,
        val p: Int,
        val minLen: Int,
        val unit: String,
        val cooldown: Int,
    )
    class RailSpec(
        val mountain: List<Pair<Int,
        String>>,
        val openMinLen: Int,
        val openP: Int,
        val openAt: List<Pair<Int,
        String>>,
        val segs: IntArray, val span: Int, val tries: Int, val step: Int,
    )
    class Anchor(val row: String, val keys: List<String>, val beat: String, val dt: Int, val p: Int)
    class CompanionSpec(val townKey: String, val row: String, val piece: String, val p: Int)
    class Rule(
        val block: String,
        val a: String?,
        val b: String?,
        val aInt: Int,
        val bInt: Int,
        val rows: List<String>,
        val margin: Int,
        val line: String?,
        val pad: Int,
        val who: String?,
        val window: String?,
        val unless: String?,
        val what: String?,
        val s: Int, val middle: Int,
    )
    class Tie(val key: String, val dt: Int, val alt: String?, val p: Int)
    class SkyKind(
        val dir: String,
        val faces: String?,
        val n: IntArray,
        val y2: IntArray,
        val z: Int,
        val places: List<String>?,
    ) {
        /** The same kind with its top in [band]. */
        fun withY2(band: IntArray) = SkyKind(dir, faces, n, band, z, places)
    }

    class OpenHill(val key: String, val x: Int, val sub: Int, val idx: Int)
    class OpenTree(val key: String, val x: Int, val y2: Int, val row: String)
    class OpenNear(val key: String, val x: Int, val y2: Int)
    class Shape(
        val key: String,
        val sub: Int,
        val idx: Int,
        val left: Int,
        val peak: Int,
        val right: Int,
    )
    class Reach(val bot: Int, val gtop: Int, val back: Int)

    companion object {
        /** The twin this version of the app ships, read once. */
        val shipped: HomeSpec by lazy { parse(HomeWorldGen.json()) }

        fun parse(json: String): HomeSpec = HomeSpec(Json.parseToJsonElement(json).jsonObject)

        private fun JsonElement.str(): String = jsonPrimitive.content
        private fun JsonElement.dbl(): Double = jsonPrimitive.double
        private fun JsonElement.int(): Int {
            val d = jsonPrimitive.double
            require(
                d == Math.floor(d) && d >= Int.MIN_VALUE && d <= Int.MAX_VALUE,
            ) { "not a whole number: $d" }
            return d.toInt()
        }
        private fun JsonElement.ints(): IntArray = jsonArray.map { it.int() }.toIntArray()
        private fun JsonElement.strings(): List<String> = jsonArray.map { it.str() }
        private fun JsonObject.placed(k: String): List<Pair<String, Int>> =
            arr(k).map { e -> e.jsonArray.let { it[0].str() to it[1].int() } }
        private fun JsonObject.obj(k: String): JsonObject = getValue(k).jsonObject
        private fun JsonObject.arr(k: String): JsonArray = getValue(k).jsonArray
        private fun JsonObject.str(k: String): String = getValue(k).str()
        private fun JsonObject.int(k: String): Int = getValue(k).int()
        private fun JsonObject.dbl(k: String): Double = getValue(k).dbl()
        private fun JsonObject.strings(k: String): List<String> = getValue(k).strings()
        private fun JsonObject
            .intOrNull(k: String): Int? = this[k]?.takeIf { it !is JsonNull }?.int()
        private fun JsonObject.strOrNull(k: String): String? =
            (this[k] as? JsonPrimitive)?.takeIf { it.isString }?.content
        private fun <V> JsonObject.pairs(k: String, value: (JsonElement) -> V): Map<String, V> {
            val out = LinkedHashMap<String, V>()
            for (e in arr(k)) e.jsonArray.let { out[it[0].str()] = value(it[1]) }
            return out
        }
        private fun <V> JsonObject.list2(
            k: String,
            value: (JsonElement) -> V,
        ): Map<String, V> = pairs(k, value)
        private fun JsonObject.list(k: String): List<Pair<String, List<String>>> =
            arr(k).map { e -> e.jsonArray.let { it[0].str() to it[1].strings() } }
    }
}
