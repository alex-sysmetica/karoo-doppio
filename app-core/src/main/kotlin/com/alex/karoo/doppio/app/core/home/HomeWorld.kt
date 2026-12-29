package com.alex.karoo.doppio.app.core.home

import com.alex.karoo.doppio.app.core.home.WorldRandom.Bag
import com.alex.karoo.doppio.app.core.home.WorldRandom.Stream
import com.alex.karoo.doppio.app.core.home.WorldRandom.chance
import com.alex.karoo.doppio.app.core.home.WorldRandom.int
import com.alex.karoo.doppio.app.core.home.WorldRandom.range
import com.alex.karoo.doppio.app.core.home.WorldRandom.weighted

/**
 * The Home ride's world: an endless ride made by rules as the rider goes, not a loop. A port of
 * the design's world engine, step for step, so both build the very same world from one seed; the
 * digests in `gen/HomeWorldGen.kt` hold the two together.
 *
 * - A director commits biome stretches (village, farm, orchard, open, mountain, a city, a city's
 *   own country) at least 150 s ahead: weights, cooldowns, the city share; then each stretch's
 *   beats and features. Which city comes next is known before its time: one with a country of its
 *   own is that country, the city, that country again.
 * - The planner fills one stretch at a time in a fixed order: the next stretch's reservations and
 * town, hills, far, middle, the tree bands, yard, near, sky, then the previous stretch's roadside.
 * - One attempt takes the next piece from the row's shuffled bag for the local place and tests the
 *   rule blocks (apart, clear, gap, biome, phase, cooldown, depth); a failure moves on.
 * - The order of work never depends on time, only when it runs: the world is a function of the seed
 *   alone, whatever the per-frame budget, and a jump builds the world a ride does.
 *
 * Planning is whole numbers only: time in ticks (1 tick = 1 road px at 1x = 5 ms), x in
 * q = 1/4000 px at 1x, held in [Long] (q values pass 2^31 within the first hour). Main thread only.
 *
 * @param trace keep the trace (one line per stretch and placement), for the tests.
 * @param visit which cities come first and how much of each a passage shows.
 */
class HomeWorld(
    val spec: HomeSpec,
    val seed: Int,
    trace: Boolean = false,
    private val visit: Visit = Visit(),
    private val onPlace: ((Placement, Int) -> Unit)? = null,
) {
    /**
     * How the cities are visited: one district a passage, the next one the next time ([all] false),
     * or every district of a city in one long passage. [first] are the cities one of which opens
     * the ride; those in [seen] come after all the others in its first round.
     */
    class Visit(
        val all: Boolean = false,
        val first: List<String> = emptyList(),
        val seen: List<String> = emptyList(),
    )

    private val keepTrace = trace
    val trace: MutableList<String> = ArrayList()

    // ---- Numbers ----
    internal val S = spec.s
    internal val Q = spec.q
    private val CXQ = spec.cx.toLong() * Q
    private val WQ = spec.w.toLong() * Q

    init {
        // The design's other horizon, "always" (today's range repeated), is not ported: no digest
        // holds it. A twin that asks for it stops here rather than build another world.
        require(spec.horizon == "biome") { "world: the horizon '${spec.horizon}' is not ported" }
    }

    private fun has(k: String) = spec.piece.containsKey(k)
    private fun piece(k: String): HomeSpec.Piece = spec.piece[k] ?: error("world: no piece $k")

    // ---- Random streams ----
    private val streams = spec.streams.mapIndexed { i, id ->
        id to WorldRandom.stream(seed, i + 1)
    }.toMap()
    private fun rs(id: String): Stream = streams[id] ?: error("world: unknown stream $id")

    // ---- Geometry ----
    /**
     * A piece at a scale, relative to its origin, in q: footprint, extent on screen, footprint's
     * middle.
     */
    class Geo(val fl: Long, val fr: Long, val el: Long, val er: Long, val c: Long)

    private val geoCache = HashMap<String, HashMap<Int, Geo>>()
    private fun geoKey(k: String) = if (has(k)) k else "$k@0"
    private fun geo(key: String, z: Int, box: Boolean = false): Geo {
        val byZ = geoCache.getOrPut(key) { HashMap() }
        val id = if (box) -z else z
        byZ[id]?.let { return it }
        val p = spec.piece[geoKey(key)] ?: error("world: no piece $key")
        val bl = -2L * p.ox2 * z
        val br = (2L * p.w2 - 2L * p.ox2) * z
        var fl = bl
        var fr = br
        if (p.dw2 != 0 && !box) {
            fl = 0
            fr = 2L * p.dw2 * z
        }
        val gm = Geo(fl, fr, minOf(bl, fl), maxOf(br, fr), (fl + fr) / 2)
        byZ[id] = gm
        return gm
    }

    private fun rowOf(lane: String) = if (lane.startsWith("hills")) "hills" else lane

    /** A placement: from its [tp] (its origin follows), or from its origin [x0q] at road 0. */
    private fun mk(
        lane: String,
        key: String,
        tp: Int? = null,
        x0q: Long? = null,
        n: Int? = null,
        z: Int = 1000,
        geo: Geo? = null,
        box: Boolean = false,
        y2: Int = 0,
        variant: Int = -1,
        flags: String = "",
        pad: Int = 0,
    ): Placement {
        val row = rowOf(lane)
        val nn = n ?: spec.rows.getValue(row).n
        val gm = geo ?: geo(key, z, box)
        val x: Long
        val t: Int
        if (x0q != null) {
            x = x0q
            t = fdiv(x0q + gm.c - CXQ, 4L * nn).toInt()
        } else {
            t = tp!!
            x = CXQ + 4L * nn * t - gm.c
        }
        val pl = Placement(
            lane,
            row,
            key,
            nn,
            z,
            t,
            x,
            gm.fl,
            gm.fr,
            gm.el,
            gm.er,
            y2,
            variant,
            flags,
            pad,
        )
        pl.dp = spec.reach[key]
        vis(pl)
        return pl
    }

    /** When [pl] is on screen, in whole ticks (a little wide). */
    private fun vis(pl: Placement) {
        val (a, b) = visOf(pl.n, pl.x0q, pl.el, pl.er)
        pl.visIn = a
        pl.visOut = b
    }

    private fun visOf(n: Int, x0q: Long, el: Long, er: Long): Pair<Int, Int> =
        if (n > 0) {
            fdiv(x0q + el - WQ, 4L * n).toInt() to cdiv(x0q + er, 4L * n).toInt()
        } else {
            val m = -n
            fdiv(-(x0q + er), 4L * m).toInt() to cdiv(WQ - x0q - el, 4L * m).toInt()
        }

    // ---- Lanes ----
    internal val laneIds = listOf(
        "cityGround",
        "cityOn",
        "cityTrack",
        "hills1",
        "hills2",
        "hills3",
        "cityMid",
        "cityFront",
        "cityEdge",
        "far",
        "treesFar",
        "mid",
        "treesMid",
        "treesBetween", "sky", "trees", "yard", "town", "near", "posts", "signs",
    )
    internal val lanes: Map<String, ArrayList<Placement>> = laneIds.associateWith { ArrayList() }

    /** How far before and after its tp any piece of a lane can be on screen, in ticks. */
    internal class Span(var before: Int = 0, var after: Int = 0)

    internal val span: Map<String, Span> = laneIds.associateWith { Span() }
    private fun bsearch(arr: List<Placement>, tp: Int): Int {
        var lo = 0
        var hi = arr.size
        while (lo < hi) {
            val m = (lo + hi) ushr 1
            if (arr[m].tp <= tp) lo = m + 1 else hi = m
        }
        return lo
    }

    private var seq = 0
    private var curRoad = 0
    private var lanesAt = 0
    private var retireAt = Long.MIN_VALUE

    // ---- Rule registries ----
    private val famReg = LinkedHashMap<String, MutableList<Placement>>()
    private val reg = LinkedHashMap<String, MutableList<Placement>>()
    private val keyTimes = LinkedHashMap<String, MutableList<Int>>()
    private val castleTimes = ArrayList<Int>()
    private val lines = ArrayList<Line>()
    private val lineTimes = ArrayList<Pair<String, Int>>()
    private val cities = ArrayList<Stretch>()
    private val tagList = ArrayList<Tag>()

    /** What lies flat in a city: its middle's moment, its extra speed, its ends by depth. */
    private class Flat(
        val tp: Int,
        val shift: Int,
        val ends: List<IntArray?>,
        val visIn: Int,
        val visOut: Int,
    )

    private val flats = ArrayList<Flat>()

    /** What stands on that ground. */
    private val things = ArrayList<Placement>()

    /** Country with a ground of its own, from [a] to [b] (not yet known: null). */
    internal class LandRun(val key: String, val a: Int, var b: Int?)

    internal val landRuns = ArrayList<LandRun>()

    private class Tag(val tp: Int, val tag: String, val key: String)

    private val apart = spec.rules.filter { it.block == "apart" && it.a != "family" }
    private val familyRows =
        (spec.rules.firstOrNull { it.block == "apart" && it.a == "family" }?.rows ?: emptyList())
            .toSet()
    private val clearRules = spec.rules.filter { it.block == "clear" }
    private val phaseRules = spec.rules.filter { it.block == "phase" }
    private val gapRows = (spec.rules.firstOrNull { it.block == "gap" }?.rows ?: emptyList())
        .toSet()
    private val keyCdRule = spec.rules.firstOrNull { it.block == "cooldown" && it.what == "key" }
    private val keyCdRows = (keyCdRule?.rows ?: emptyList()).toSet()
    private val keyCd = keyCdRule?.s ?: 0
    private val castleCd = spec.cooldownOf("cls:castle")
    private val trainCd = spec.cooldownOf("line:train")
    private val tvCd = spec.cooldownOf("line:train|viaduct")

    /** With every district in one passage two cities, and two mountains, stand further apart. */
    private fun longer(v: Int): Int =
        if (visit.all) Math.round(v * spec.allLonger).toInt() else v
    private val cityCd = longer(spec.cooldownOf("kind:city"))
    private val mountainCd = longer(spec.cooldownOf("kind:mountain"))
    private val shareWindow = longer(spec.shareWindow)
    private val biomeMiddle = spec.rules.firstOrNull { it.block == "biome" }?.middle ?: 600
    private val apartKeys =
        apart.flatMap { listOf(it.a!!, it.b!!) }.filter { it.startsWith("key:") }.toSet()

    private fun clsOf(pl: Placement): List<String> {
        val c = spec.cls[pl.key] ?: emptyList()
        val own = pl.cls ?: return c
        return c + own
    }

    private fun familyOf(k: String): String = spec.family[k] ?: k
    private fun sortedInsert(arr: MutableList<Int>, v: Int) {
        var lo = 0
        var hi = arr.size
        while (lo < hi) {
            val m = (lo + hi) ushr 1
            if (arr[m] <= v) lo = m + 1 else hi = m
        }
        arr.add(lo, v)
    }

    private fun within(arr: List<Int>?, tp: Int, d: Int): Boolean {
        if (arr == null) return false
        for (t in arr) if (Math.abs(t - tp) < d) return true
        return false
    }

    private fun addTags(tp: Int, tags: List<String>?, key: String) {
        if (tags != null) for (tag in tags) tagList.add(Tag(tp, tag, key))
    }

    private fun register(pl: Placement) {
        if (pl.registered) return
        pl.registered = true
        if (pl.row in familyRows &&
            !pl.noFam) famReg.getOrPut(familyOf(pl.key)) { ArrayList() }.add(pl)
        for (c in clsOf(pl)) reg.getOrPut("cls:$c") { ArrayList() }.add(pl)
        if ("key:${pl.key}" in apartKeys) reg.getOrPut("key:${pl.key}") { ArrayList() }.add(pl)
        if (pl.row in keyCdRows &&
            pl.line == 0) sortedInsert(keyTimes.getOrPut(pl.key) { ArrayList() }, pl.tp)
        if ((spec.cls[pl.key] ?: emptyList()).contains("castle")) sortedInsert(castleTimes, pl.tp)
        if (pl.row == "far" || pl.row == "mid") addTags(pl.tp, spec.tags[pl.key], pl.key)
    }

    private fun insert(pl: Placement): Placement {
        pl.seq = seq++
        lanesAt++
        if (!pl.ordSet) {
            pl.ord = pl.tp.toLong()
            pl.ordSet = true
        }
        val lane = lanes.getValue(pl.lane)
        lane.add(bsearch(lane, pl.tp), pl)
        if (pl.visOut < retireAt) retireAt = pl.visOut.toLong()
        val sp = span.getValue(pl.lane)
        if (pl.tp - pl.visIn > sp.before) sp.before = pl.tp - pl.visIn
        if (pl.visOut - pl.tp > sp.after) sp.after = pl.visOut - pl.tp
        register(pl)
        if (keepTrace) {
            val v = if (pl.variant < 0) "-" else pl.variant.toString()
            trace.add(
                "P ${pl.row} ${pl.key} ${pl.tp} ${pl.y2} ${pl.z} $v ${pl.flags.ifEmpty { "-" }}",
            )
        }
        onPlace?.invoke(pl, curRoad)
        return pl
    }

    private fun trimAt(t: Int) {
        for (arr in famReg.values) arr.removeAll { it.visOut < t }
        for (arr in reg.values) arr.removeAll { it.visOut < t }
        for (arr in keyTimes.values) arr.removeAll { it < t }
        castleTimes.removeAll { it < t }
        lines.removeAll { it.visOut < t }
        lineTimes.removeAll { it.second < t }
        cities.removeAll { it.winB < t }
        flats.removeAll { it.visOut < t }
        things.removeAll { it.visOut < t }
        landRuns.removeAll { l -> l.b?.let { it + spec.land.fade < t } == true }
    }

    // ---- Stretches and places ----
    internal val stretches = ArrayList<Stretch>()

    /**
     * Changes whenever a stretch does (committed, its places worked out, a line that found no
     * room).
     */
    var version: Int = 0
        private set

    private fun changed() {
        version++
    }

    private fun stretchIndexAt(t: Int): Int {
        var lo = 0
        var hi = stretches.size
        while (lo < hi) {
            val m = (lo + hi) ushr 1
            if (stretches[m].start <= t) lo = m + 1 else hi = m
        }
        return maxOf(0, lo - 1)
    }

    private fun stretchAt(t: Int): Stretch? {
        val s = stretches.getOrNull(stretchIndexAt(t)) ?: return null
        return if (t >= s.start && t < s.end) s else null
    }

    private fun beatOf(s: Stretch, name: String): Int? = when (name) {
        "start" -> s.start
        "end" -> s.end
        else -> s.beats.firstOrNull { it.first == name }?.second
    }

    /**
     * The place at a tick: the nearest town slot of its stretch within 12 s, else the stretch's
     * own.
     */
    internal fun placeAt(t: Int): String {
        val s = stretchAt(t)
            ?: return if (t < 0 && stretches.isNotEmpty()) stretches[0].place else "open"
        val segs = s.segs ?: return s.place
        for (g in segs) if (t >= g.a && t < g.b) return g.place
        return s.place
    }

    /** Every place that may stand in [a, b]. */
    private fun placesIn(a: Int, b: Int): Set<String> {
        val out = LinkedHashSet<String>()
        for (i in stretchIndexAt(a) until stretches.size) {
            val s = stretches[i]
            if (s.start > b) break
            if (s.end <= a) continue
            val segs = s.segs
            if (segs != null) {
                for (g in segs) if (g.a <= b && g.b > a) out.add(g.place)
            } else {
                out.addAll(s.possible)
            }
        }
        if (out.isEmpty()) out.add(
            if (stretches.isNotEmpty() && a < 0) stretches[0].place else "open",
        )
        return out
    }

    private fun computePlaces(s: Stretch) {
        val l = spec.localPlace
        val sl = s.slots.filter { it.tp >= s.start && it.tp < s.end }.sortedBy { it.tp }
        val cuts = ArrayList<Seg>()
        for (i in sl.indices) {
            val c = sl[i].tp
            val lo = if (i > 0) fdiv(sl[i - 1].tp.toLong() + c, 2).toInt() + 1 else Int.MIN_VALUE
            val hi = if (i + 1 < sl.size) fdiv(
                c.toLong() + sl[i + 1].tp,
                2,
            ).toInt() + 1 else Int.MAX_VALUE
            val a = maxOf(lo, c - l, s.start)
            val b = minOf(hi, c + l + 1, s.end)
            if (a < b) cuts.add(Seg(a, b, sl[i].place))
        }
        val segs = ArrayList<Seg>()
        var t = s.start
        for (c in cuts) {
            if (c.a > t) segs.add(Seg(t, c.a, s.place))
            segs.add(c)
            t = c.b
        }
        if (t < s.end) segs.add(Seg(t, s.end, s.place))
        val merged = ArrayList<Seg>()
        for (x in segs) {
            val last = merged.lastOrNull()
            if (last != null && last.place == x.place &&
                last.b == x.a) last.b = x.b else merged.add(Seg(x.a, x.b, x.place))
        }
        s.segs = merged
        changed()
    }

    private fun inMountain(t: Int): Boolean {
        var i = maxOf(0, stretchIndexAt(t) - 1)
        while (i < stretches.size && stretches[i].start <= t + spec.stonePad) {
            val s = stretches[i]
            val ch = s.chalets
            if (s.kind == "mountain" && ch != null && t > ch.first().first - spec.stonePad &&
                t < ch.last().first + spec.stonePad) {
                return true
            }
            i++
        }
        return false
    }

    // ---- The director ----

    // Which city comes next: every one once in a random order, then again in another; the first of
    // all one of visit.first, and those just seen only after the rest. Drawn before its time with
    // its district and the lengths of its own country, so what comes before can end where that
    // begins.
    private class NextCity(
        val c: HomeSpec.City,
        val lead: Int,
        val tail: Int,
        val districts: List<Int>,
    )

    private val cityR = rs("cities")
    private val cityById = spec.cities.associateBy { it.id }
    private var round: MutableList<String>? = null
    private var lastCity: String? = null
    private var nextCity: NextCity? = null
    private var cityCount = 0

    /** How many of a city's districts have passed, from a random one on. */
    private val visits = HashMap<String, Int>()

    /** Which place comes next where a kind of stretch has several ([HomeSpec.turns]). */
    private val turnAt = HashMap<String, Int>()

    private fun drawCity(): NextCity {
        val old = round
        if (old.isNullOrEmpty()) {
            val all = spec.cities.map { it.id }
            val seen = if (old != null) emptyList() else visit.seen
            val ids = all.filter { it !in seen }.ifEmpty { all }.toMutableList()
            WorldRandom.shuffle(cityR, ids)
            if (old == null && visit.first.isNotEmpty()) {
                val f = visit.first[int(cityR, visit.first.size)]
                ids.remove(f)
                ids.add(0, f)
            } else if (ids.size > 1 && ids[0] == lastCity) {
                val j = 1 + int(cityR, ids.size - 1)
                ids[0] = ids[j]
                ids[j] = lastCity!!
            }
            round = ids
        }
        val c = cityById.getValue(round!!.removeAt(0))
        lastCity = c.id
        val len = c.own?.let { spec.len.getValue(it) } ?: intArrayOf(0, 0)
        val n = c.districts.size
        val turn = visits[c.id]?.let { it + 1 } ?: int(cityR, n)
        visits[c.id] = turn
        val lead = range(cityR, len[0], len[1]) * S
        val tail = range(cityR, len[0], len[1]) * S
        val districts = if (visit.all) c.districts.indices.toList() else listOf(turn % n)
        return NextCity(c, lead, tail, districts)
    }

    /**
     * A passage, from its first edge piece's left end to its last one's right end: how long each
     * takes to reach the middle of the screen from the city's own middle, and how far the first and
     * the last district stand out from it, in ticks.
     */
    class Passage(val out: Int, val before: Int, val after: Int)

    private val edgeN = spec.edgeN
    private fun passageOf(v: NextCity): Passage {
        val out = if (v.districts.size > 1) spec.apart else 0
        return Passage(
            out,
            cdiv(-v.c.left * 2000L, 4L * edgeN).toInt() + out,
            cdiv(v.c.right * 2000L, 4L * edgeN).toInt() + out,
        )
    }

    private var lastCityEnd: Int? = null
    private var lastMountainEnd: Int? = null

    private fun share1000(kind: String, start: Int): Int {
        val w0 = start - shareWindow
        var sum = 0L
        for (i in stretches.size - 1 downTo 0) {
            val s = stretches[i]
            if (s.end <= w0) break
            if (s.kind != kind) continue
            // A city counts for as long as it is seen.
            val a = if (s.city != null) s.winA else s.start
            val b = if (s.city != null) s.winB else s.end
            sum += maxOf(0, minOf(b, start) - maxOf(a, w0))
        }
        return fdiv(sum * 1000, shareWindow.toLong()).toInt()
    }

    /** Open land without the stone tower, or an orchard: no buildings in its town row. */
    private fun quietKind(s: Stretch) =
        s.kind == "orchard" || (s.kind == "open" && s.castleBeat == null)

    private fun commitNext() {
        val d = rs("dir")
        val prev = stretches.lastOrNull()
        val start = prev?.end ?: 0
        val cityRule = spec.shares.firstOrNull { it.kind == "city" }
        val nx = nextCity ?: drawCity().also { nextCity = it }
        // The first moment the next city may come, or its own country that leads to it.
        val gate = maxOf(spec.cityFirst, lastCityEnd?.let { it + cityCd } ?: 0) - nx.lead
        val after = maxOf(0, spec.cityAfter - (if (nx.lead != 0) 1 else 0))
        var kind = "village"
        var role: String? = null
        if (prev != null && prev.role == "lead") {
            kind = "city"
        } else if (prev != null && prev.kind == "city" && prev.own != null) {
            kind = prev.own!!
            role = "tail"
        } else if (prev != null) {
            kind = nextKind(d, prev, start, gate, after)
            if (kind == "city" && nx.lead != 0) {
                kind = nx.c.own!!
                role = "lead"
            }
        }
        val passage = if (role == null && kind == "city") passageOf(nx) else null
        val len = when {
            role == "lead" -> nx.lead
            role == "tail" -> prev!!.tail
            passage != null -> passage.before + passage.after
            else -> lengthOf(d, kind, prev, start, gate, after, cityRule)
        }
        val own = if (kind == "city") nx.c.own else null
        val turn = takeTurn(kind)
        val place = when {
            kind == "city" -> if (own != null) "city:$own" else "city"
            turn != null -> turn.first
            else -> spec.base.getValue(kind)
        }
        val s = Stretch(
            stretches.size,
            kind,
            start,
            start + len,
            place,
            if (kind == "city" || turn != null) listOf(place) else spec.possible.getValue(kind),
        )
        s.bag = turn?.second
        s.own = own
        s.role = role
        if (s.i == 0) s.slots = openingSlots
        if (kind == "city") {
            s.city = nx.c.id
            s.visit = nx.districts
            s.tail = nx.tail
            s.passage = passage
        }
        layBeats(s, d)
        rollFeatures(s)
        stretches.add(s)
        changed()
        if (kind == "city") {
            lastCityEnd = s.end
            cityCount++
            nextCity = null
            commitCity(s)
        }
        if (kind == "mountain") lastMountainEnd = s.end
        // Its own ground comes in with the country before the city and goes with the one after it.
        val land = spec.land.own[kind]
        if (land != null && role == "lead") landRuns.add(LandRun(land, s.start, null))
        if (land != null && role == "tail") landRuns.last().b = s.end
        if (keepTrace) {
            val beats = s.beats.joinToString(",") { "${it.first}=${it.second}" }.ifEmpty { "-" }
            val feats = s.features.joinToString(",") { "${it.first}=${it.second}" }.ifEmpty { "-" }
            trace.add("S ${s.i} $kind ${s.start} ${s.end} $beats $feats")
        }
    }

    /** The place and the bag of [kind]'s next stretch: the first drawn, then one after another. */
    private fun takeTurn(kind: String): Pair<String, String>? {
        val l = spec.turns[kind] ?: return null
        val k = turnAt[kind] ?: int(rs("turns"), l.size)
        turnAt[kind] = (k + 1) % l.size
        return l[k]
    }

    /** What follows [prev] where the weights decide: the kind of the stretch from [start]. */
    private fun nextKind(d: Stream, prev: Stretch, start: Int, gate: Int, after: Int): String {
        val kinds = spec.kinds
        val ci = kinds.indexOf("city")
        val mi = kinds.indexOf("mountain")
        val lm = lastMountainEnd
        // After the opening some stretches of country, then the first city.
        val wait = if (cityCount != 0) 0 else after - (stretches.size - 1)
        val w = spec.next.getValue(if (prev.kind in spec.country) "city" else prev.kind).copyOf()
        if (start < gate || wait > 0) w[ci] = 0
        if (prev.kind != "open" || wait == 1 ||
            (lm != null && start - lm < mountainCd)) w[mi] = 0
        for (sh in spec.shares) {
            val ki = kinds.indexOf(sh.kind)
            val x = share1000(sh.kind, start)
            val step = sh.steps.firstOrNull { x < it[0] }
            w[ki] = if (step != null) w[ki] * step[1] else 0
            val last = if (sh.kind == "city") lastCityEnd else lm
            if (sh.lead != null && x < sh.leadBelow && prev.kind != sh.lead &&
                (last == null || start - last >= sh.leadFrom)) {
                w[kinds.indexOf(sh.lead)] *= step!![1]
            }
        }
        var quiet = 0
        var j = stretches.size - 1
        while (j >= 0 && quietKind(stretches[j])) {
            quiet += stretches[j].end - stretches[j].start
            j--
        }
        if (quiet >= spec.quietMax) {
            w[kinds.indexOf("orchard")] = 0
            w[kinds.indexOf("open")] = 0
        }
        val cityRule = spec.shares.firstOrNull { it.kind == "city" }
        if (w[ci] > 0 && cityRule != null && lastCityEnd != null &&
            share1000("city", start) < cityRule.align!!) w[mi] = 0
        if (cityCount == 0 && wait <= 0 && start >= gate && w[ci] > 0) return "city"
        val i = weighted(d, w)
        return kinds[if (i < 0) 0 else i]
    }

    /** A stretch's length in ticks, drawn, then fitted to where the next city may come. */
    private fun lengthOf(
        d: Stream,
        kind: String,
        prev: Stretch?,
        start: Int,
        gate: Int,
        after: Int,
        cityRule: HomeSpec.Share?,
    ): Int {
        val (lo, hi) = spec.len.getValue(kind).let { it[0] to it[1] }
        var len = range(d, lo, hi) * S
        // The last stretch before the first city is long enough for it.
        if (cityCount == 0 && stretches.size >= maxOf(1, after) &&
            start + len < gate) len = cdiv((gate - start).toLong(), S.toLong()).toInt() * S
        // A city due: this stretch ends right when the city gap is over, if its own length allows;
        // as short as it may be when the gap is over already.
        if (prev != null && kind != "mountain" && cityRule != null && lastCityEnd != null &&
            share1000("city", start) < cityRule.align!!) {
            val need = cdiv((gate - start).toLong(), S.toLong()).toInt()
            if (need in lo..hi) {
                len = need * S
            } else if (need < lo) {
                len = lo * S
            } else if (need - 40 >= lo && need - 40 <= hi) {
                len = (need - 40) * S
            }
        }
        return len
    }

    private fun layBeats(s: Stretch, d: Stream) {
        val len = s.end - s.start
        when (s.kind) {
            "mountain" -> {
                val gr = spec.grammar.getValue("mountain")
                val n = if (len >= gr.fiveFrom * S) 4 + int(d, 2) else 4
                val (_, tags, names) = gr.slots!!.first { it.first == n }
                val j = fdiv(len.toLong(), 8L * n).toInt()
                val ch = ArrayList<Pair<Int, String>>()
                for (i in 0 until n) {
                    val t = s.start + fdiv((2L * i + 1) * len, 2L * n).toInt() + range(d, -j, j)
                    ch.add(t to tags[i])
                    s.beats.add(names[i] to t)
                }
                s.chalets = ch
            }
            "city" -> s.beats.add("centre" to s.start + s.passage!!.before)
            "orchard" -> s.beats.add("orchard" to s.start + fdiv(len.toLong(), 2).toInt())
        }
    }

    private fun rollFeatures(s: Stretch) {
        val f = rs("feat")
        val len = s.end - s.start
        if (s.kind == "city") {
            s.features.add("city" to s.city!!)
            s.features.add("district" to s.visit.joinToString("+") { "${it + 1}" })
        }
        s.role?.let { s.features.add("country" to it) }
        if (s.bag != null) s.features.add("place" to s.place)
        val v = spec.viaduct
        if (s.place in v.kinds && chance(f, v.p)) {
            val mid = beatOf(s, v.beat!!)!! + v.dt
            if (!lineTimes.any { it.first == "train" && Math.abs(it.second - mid) < tvCd }) {
                val sv = v.start[int(f, v.start.size)]
                val ev = v.end[int(f, v.end.size)]
                val a = range(f, v.a[0], v.a[1])
                val c = range(f, v.c[0], v.c[1])
                val train = chance(f, v.trainP)
                val trees = arrayOfNulls<String>(2)
                for ((side, shape, key) in v.spruces) {
                    val i = if (side == "start") 0 else 1
                    val sh = if (i == 0) sv.first else ev.first
                    if (shape == sh && trees[i] == null && has(key) &&
                        chance(f, v.spruceP)) trees[i] = key
                }
                // KE-139: the steel span, from a stream of its own after the viaduct's other rolls:
                // one plain part of run a or c, as [run, index], or none.
                val span = v.bridge
                val bs = if (span != null) rs("bridge") else null
                val bridge = if (bs != null && has(span!!) && chance(bs, v.bridgeP)) {
                    if (int(bs, 2) != 0) "c" to int(bs, c) else "a" to int(bs, a)
                } else {
                    null
                }
                s.viaduct = LinePlan(mid, sv, ev, a, c, train, trees, bridge)
                s.beats.add("viaduct" to mid)
                val tr = trees.joinToString("/") { it?.replaceFirst("far-viaduct-", "") ?: "-" }
                val carries = if (train) "train" else "none"
                val br = bridge?.let { "${it.first}${it.second}" } ?: "-"
                s.features.add("viaduct" to "${sv.first}.$a.$carries.$c.${ev.first}.$tr.$br")
                lineTimes.add("viaduct" to mid)
            }
        }
        val t = spec.train
        if (s.kind in t.kinds && chance(f, t.p)) {
            val at = s.start + fdiv(len.toLong() * range(f, t.at!![0], t.at[1]), 1000).toInt()
            val ok = !lineTimes.any {
                (it.first == "train" && Math.abs(it.second - at) < trainCd) ||
                    (it.first == "viaduct" && Math.abs(it.second - at) < tvCd)
            }
            if (ok) {
                val st = t.start[int(f, t.start.size)]
                val en = t.end[int(f, t.end.size)]
                val a = range(f, t.a[0], t.a[1])
                val c = range(f, t.c[0], t.c[1])
                val train = chance(f, t.trainP)
                s.train = LinePlan(at, st, en, a, c, train, arrayOfNulls(2))
                s.beats.add("railway" to at)
                s.features.add(
                    "train" to "${st.first}.$a.${if (train) "train" else "none"}.$c.${en.first}",
                )
                lineTimes.add("train" to at)
            }
        }
        val k = spec.castle
        if (s.kind in k.kinds && len >= k.minLen && chance(f, k.p)) {
            val at = s.start + fdiv(len.toLong(), 2).toInt()
            if (!within(castleTimes, at, castleCd)) {
                s.castleBeat = at
                s.beats.add("castle" to at)
                s.features.add("castle" to k.unit)
                sortedInsert(castleTimes, at)
            }
        }
        if (s.kind == "mountain") {
            s.features.add("rail" to "mountain")
        } else if (s.kind == "open" && len >= spec.rail.openMinLen && chance(f, spec.rail.openP)) {
            s.rail = true
            s.features.add("rail" to "open")
        }
        val horizon = when {
            s.place == "mountain" -> "range"
            s.kind == "city" || s.kind == "polder" -> "open"
            else -> "low"
        }
        s.features.add("horizon" to horizon)
    }

    private val heliBag = Bag(cityR, spec.city.heli.keys.filter { has("$it@0") })

    /**
     * A city, the moment it is committed: its passage (a line the country keeps clear of, as it
     * does of a railway), its skyline and its helicopter, known to the rows and the sky before they
     * are placed. Its window is as long as any of it can be on screen.
     */
    private fun commitCity(s: Stretch) {
        val c = cityById.getValue(s.city!!)
        val centre = beatOf(s, "centre")!!
        val out = s.passage!!.out
        val sky = mk("hills3", c.sky, tp = centre, y2 = piece(c.sky).base2, flags = "s3")
        sky.sub = 3
        sky.ord = sky.tp.toLong()
        sky.ordSet = true
        val lq = CXQ + 4L * edgeN * (centre - out) + c.left * 2000L
        val rq = CXQ + 4L * edgeN * (centre + out) + c.right * 2000L
        val (vIn, vOut) = visOf(edgeN, lq, 0, rq - lq)
        lines.add(Line("passage", edgeN, lq, rq, centre, vIn, vOut))
        s.skyline = sky
        s.centre = centre
        s.winA = minOf(sky.visIn, vIn)
        s.winB = maxOf(sky.visOut, vOut)
        // Its pictures are needed longer than that: its ground and its water, bent, come in before
        // its houses and go after them.
        s.artA = s.winA
        s.artB = s.winB
        fun flat(key: String, tp: Int, shift: Int) {
            val (a, b) = flatShown(spec.groundEnds.getValue(key), shift, tp)
            s.artA = minOf(s.artA, a)
            s.artB = maxOf(s.artB, b)
        }
        s.visit.forEachIndexed { j, v ->
            c.districts[v].ground?.let { flat(it, districtAt(s, j), 0) }
        }
        for ((k, m) in c.seas) flat(k, seaAt(s, m), spec.land.edgeShift)
        // So are the pieces of its outskirts: a drawing reaches a little further than the ground it
        // takes up.
        for ((k, x) in c.edges) {
            val pl = mk("cityEdge", k, x0q = CXQ + 4L * edgeN * atEdge(s, x) + x * 2000L)
            s.artA = minOf(s.artA, pl.visIn)
            s.artB = maxOf(s.artB, pl.visOut)
        }
        cities.add(s)
        val h = spec.city.heli
        val key = if (c.heli) heliBag.next() else null
        if (key != null) {
            val heli = mkFlight(key, h.n, centre + h.at, h.y2, h.z, false)
            s.heli = heli
            register(heli)
        }
    }

    // ---- The rule blocks ----
    private var blockRight = 0L
    private var apartBlocker: Placement? = null

    /** The margin of the apart rule that met [apartBlocker] (0: a family's). */
    private var apartMargin = 0

    private fun noBiomeOf(pl: Placement): List<String>? =
        if (pl.row == "near") (if (pl.cls == "cityNear") null else nearNoBiome[pl.key]) else spec
            .noBiome[pl.key]

    private class Who(val kind: String, val value: String?)

    private fun whoOf(who: String): Who {
        val i = who.indexOf(':')
        return if (i < 0) Who(who, null) else Who(
            who.substring(0, i),
            who.substring(i + 1).split(':')[0],
        )
    }

    private fun matches(w: Who, pl: Placement, cls: List<String>): Boolean = when (w.kind) {
        "row" -> pl.row == w.value
        "noCity" -> spec.noCity[pl.key] == w.value
        "cls" -> w.value in cls
        "key" -> pl.key == w.value
        else -> false
    }

    private class PhaseRule(val r: HomeSpec.Rule, val who: Who, val unless: Who?)

    private val phaseList = phaseRules.map {
        PhaseRule(it, whoOf(it.who!!), it.unless?.let { u -> whoOf(u) })
    }

    private fun phaseFails(pl: Placement, cls: List<String>): Boolean {
        for (pr in phaseList) {
            if (!matches(pr.who, pl, cls) ||
                (pr.unless != null && matches(pr.unless, pl, cls))) continue
            when (pr.r.window) {
                "city.window" -> for (c in cities) {
                    if (pl.tp >= c.winA && pl.tp <= c.winB) return true
                }
                "train.middle" -> for (l in lines) {
                    if (l.kind == "train" && pl.tp >= l.mid + pr.r.aInt &&
                        pl.tp <= l.mid + pr.r.bInt) return true
                }
            }
        }
        return false
    }

    private fun overlap(a: Placement, b: Placement, m: Int) = a.visIn < b.visOut + m &&
        b.visIn < a.visOut + m

    private class ApartSide(
        val mineCls: String?,
        val mineKey: String?,
        val other: String,
        val margin: Int,
    )

    private val apartSides = apart.flatMap { r ->
        listOf(r.a!! to r.b!!, r.b to r.a).map { (mine, other) ->
            ApartSide(
                if (mine.startsWith("cls:")) mine.substring(4) else null,
                if (mine.startsWith("key:")) mine.substring(4) else null,
                other,
                r.margin,
            )
        }
    }

    private fun apartFails(pl: Placement, cls: List<String>): Boolean {
        apartBlocker = null
        apartMargin = 0
        if (pl.row in familyRows && !pl.noFam) {
            val fam = famReg[familyOf(pl.key)]
            if (fam != null) {
                for (e in fam) {
                    if (e.row != pl.row && e !== pl && overlap(pl, e, 0)) {
                        apartBlocker = e
                        return true
                    }
                }
            }
        }
        for (side in apartSides) {
            if (if (side.mineCls != null) side.mineCls !in cls else side.mineKey != pl.key) continue
            val list = reg[side.other] ?: continue
            for (e in list) {
                if (e !== pl && overlap(pl, e, side.margin)) {
                    apartBlocker = e
                    apartMargin = side.margin
                    return true
                }
            }
        }
        return false
    }

    /**
     * Do two things overlap in x at some moment both are on screen? Each by its speed, its left and
     * right end at road 0 and its time on screen; [pad] apart still counts.
     */
    @Suppress("LongParameterList")
    private fun meet(
        n1: Int, l1: Long, r1: Long, in1: Int, out1: Int,
        n2: Int, l2: Long, r2: Long, in2: Int, out2: Int,
        pad: Long,
    ): Boolean {
        val lo = maxOf(in1, in2).toLong()
        val hi = minOf(out1, out2).toLong()
        if (lo > hi) return false
        val d = 4L * (n2 - n1)
        val b1 = r2 + pad - l1
        val b2 = r1 + pad - l2
        if (d == 0L) return b1 > 0 && b2 > 0
        val dp = Math.abs(d)
        val a = if (d > 0) -b2 else -b1
        val b = if (d > 0) b1 else b2
        return a < b && a < dp * hi && dp * lo < b
    }

    private fun movingOverlap(pl: Placement, ln: Line, pad: Long): Boolean = meet(
        pl.n, pl.x0q + pl.fl, pl.x0q + pl.fr, pl.visIn, pl.visOut,
        ln.n, ln.lq, ln.rq, ln.visIn, ln.visOut, pad,
    )

    /**
     * Does [pl] run into a city's passage? Both are taken as the Karoo's own width shows them,
     * whatever the width of this world.
     */
    private fun passageMeets(pl: Placement, pad: Long): Boolean {
        val vIn = fdiv(pl.x0q + pl.el - KAROO_W * Q, 4L * pl.n).toInt()
        val vOut = cdiv(pl.x0q + pl.er, 4L * pl.n).toInt()
        for (ln in lines) {
            if (ln.kind == "passage" && vIn <= ln.visOut && meet(
                    pl.n, pl.x0q + pl.fl, pl.x0q + pl.fr, vIn, vOut,
                    ln.n, ln.lq, ln.rq, ln.visIn, ln.visOut, pad,
                )
            ) return true
        }
        return false
    }

    private class ClearRule(val r: HomeSpec.Rule, val unless: Who?)

    private val clearList = clearRules.map { ClearRule(it, it.unless?.let { u -> whoOf(u) }) }

    private fun clearFails(pl: Placement): Boolean {
        for (cr in clearList) {
            val r = cr.r
            if (pl.row !in r.rows || (cr.unless != null && matches(cr.unless, pl, clsOf(pl)))) {
                continue
            }
            val pad = r.pad.toLong() * Q
            if (r.line == "passage") {
                if (passageMeets(pl, pad)) return true
            } else {
                for (ln in lines) if (ln.kind == r.line && movingOverlap(pl, ln, pad)) return true
            }
        }
        return false
    }

    private val groundRows =
        (spec.rules.firstOrNull { it.block == "ground" }?.rows ?: emptyList()).toSet()

    /**
     * A tree where a city's ground or water lies: at the tree's own depth, that line of the picture
     * moving at that line's speed against the middle half of the tree; and a tree before something
     * that stands nearer on that ground.
     */
    private fun groundFails(pl: Placement): Boolean {
        if (pl.row !in groundRows) return false
        val d = pl.y2 - spec.land.horizon
        val i = fdiv(d.toLong(), spec.groundStep.toLong()).toInt()
        val slim = -fdiv(pl.fr - pl.fl, 4)
        val l = pl.x0q + pl.fl
        val r = pl.x0q + pl.fr
        for (f in flats) {
            val e = f.ends.getOrNull(i) ?: continue
            if (pl.visOut < f.visIn || pl.visIn > f.visOut) continue
            val n = spec.land.n[d] + f.shift
            val o = CXQ + 4L * n * f.tp
            val lq = o + e[0] * 2000L
            val rq = o + e[1] * 2000L
            val vIn = fdiv(lq - WQ, 4L * n).toInt()
            val vOut = cdiv(rq, 4L * n).toInt()
            if (meet(pl.n, l, r, pl.visIn, pl.visOut, n, lq, rq, vIn, vOut, slim)) return true
        }
        for (o in things) {
            if (o.y2 < pl.y2 || pl.visOut < o.visIn || pl.visIn > o.visOut) continue
            if (meet(
                    pl.n, l, r, pl.visIn, pl.visOut,
                    o.n, o.x0q + o.el, o.x0q + o.er, o.visIn, o.visOut, 0,
                )
            ) return true
        }
        return false
    }

    // ---- Depth ----
    private val dRank = spec.depthRows.withIndex().associate { it.value to it.index }
    private val dBand = spec.band
    private val dLanes = laneIds.filter { dRank.containsKey(rowOf(it)) }
    private val treeRows = spec.treeRows
    private val deepRows = spec.deepRows

    private class PlanEntry(
        val arr: ArrayList<Placement>,
        val sp: Span,
        val ork: Int,
        val t: Long,
        val land: Boolean,
    )

    private val dPlan: Map<String, List<PlanEntry>> = spec.depthRows.associateWith { row ->
        val rk = dRank.getValue(row)
        dLanes.mapNotNull { lane ->
            val orow = rowOf(lane)
            val ork = dRank.getValue(orow)
            if (ork == rk || (row in spec.oneSet && orow in spec.oneSet)) return@mapNotNull null
            val t = (if (row in spec.clearRows && orow in spec.clearRows) -spec.clear else spec.tol)
                .toLong() * 1000
            PlanEntry(lanes.getValue(lane), span.getValue(lane), ork, t, t < 0)
        }
    }

    private fun depthRange(pl: Placement): LongArray {
        if (pl.drAt == lanesAt) return pl.dr!!
        val r = depthRangeOf(pl)
        pl.dr = r
        pl.drAt = lanesAt
        return r
    }

    private fun depthRangeOf(pl: Placement): LongArray {
        val out = longArrayOf(Long.MIN_VALUE, Long.MAX_VALUE)
        val rk = dRank[pl.row]
        val me = if (rk == null || pl.lift != 0.0) null else pl.dp
        if (me == null) return out
        val pIn = pl.visIn
        val pOut = pl.visOut
        val pL = pl.x0q + pl.el
        val pR = pl.x0q + pl.er
        val pn = pl.n
        val meLand = me.back.toLong() * pl.z
        val meTop = me.gtop.toLong() * pl.z
        val meBot = me.bot.toLong() * pl.z
        var loN = Long.MIN_VALUE
        var hiN = Long.MAX_VALUE
        for (e in dPlan.getValue(pl.row)) {
            val arr = e.arr
            val tEnd = pOut + e.sp.before + 1
            var i = bsearch(arr, pIn - e.sp.after - 1)
            while (i < arr.size) {
                val o = arr[i++]
                if (o.tp > tEnd) break
                if (o.lift != 0.0 || o.visOut < pIn || o.visIn > pOut) continue
                val od = o.dp ?: continue
                val lo2 = (if (pIn > o.visIn) pIn else o.visIn).toLong()
                val hi2 = (if (pOut < o.visOut) pOut else o.visOut).toLong()
                val b1 = o.x0q + o.er - pL
                val b2 = pR - (o.x0q + o.el)
                val d = 4L * (o.n - pn)
                if (d == 0L) {
                    if (!(b1 > 0 && b2 > 0)) continue
                } else {
                    val dp = if (d > 0) d else -d
                    val a = if (d > 0) -b2 else -b1
                    val b = if (d > 0) b1 else b2
                    if (!(a < b && a < dp * hi2 && dp * lo2 < b)) continue
                }
                if (e.ork < rk!!) {
                    val v = o.y2.toLong() * 1000 + od.bot.toLong() * o.z - e
                        .t - (if (e.land) meLand else meTop)
                    if (v > loN) loN = v
                } else {
                    val v = o.y2.toLong() * 1000 + (if (e.land) od.back else od.gtop).toLong() * o
                        .z + e.t - meBot
                    if (v < hiN) hiN = v
                }
            }
        }
        if (loN != Long.MIN_VALUE) out[0] = cdiv(loN, 1000)
        if (hiN != Long.MAX_VALUE) out[1] = fdiv(hiN, 1000)
        return out
    }

    private fun depthFit(pl: Placement): Boolean {
        if (!dRank.containsKey(pl.row)) return true
        val r = depthRange(pl)
        val b0 = (if (!pl.fixedY) dBand[pl.row] else null) ?: intArrayOf(pl.y2, pl.y2)
        val low = spec.minY2[pl.key]
        val b0lo = if (low != null && pl.row !in treeRows) maxOf(b0[0], low) else b0[0]
        val l = maxOf(r[0], b0lo.toLong())
        val h = minOf(r[1], b0[1].toLong())
        if (l > h) return false
        pl.y2 = minOf(maxOf(pl.y2.toLong(), l), h).toInt()
        return true
    }

    private fun gapCheck(pl: Placement, gapPx: Int): String? {
        val lane = lanes.getValue(pl.lane)
        val g0 = gapPx.toLong() * Q
        val l = pl.x0q + pl.fl
        val r = pl.x0q + pl.fr
        val i = bsearch(lane, pl.tp)
        var j = i - 1
        var k = 0
        while (j >= 0 && k < 5) {
            val o = lane[j--]
            if (o.nogap) continue
            k++
            val gq = maxOf(g0, o.pad.toLong() * Q, pl.pad.toLong() * Q)
            if (o.x0q + o.fr + gq > l && o.x0q + o.fl - gq < r) return "gap"
        }
        j = i
        k = 0
        while (j < lane.size && k < 5) {
            val o = lane[j++]
            if (o.nogap) continue
            k++
            val gq = maxOf(g0, o.pad.toLong() * Q, pl.pad.toLong() * Q)
            if (o.x0q + o.fr + gq > l && o.x0q + o.fl - gq < r) {
                blockRight = o.x0q + o.fr + o.pad.toLong() * Q
                return "gap>"
            }
        }
        return null
    }

    private fun biomeFails(pl: Placement): Boolean {
        val nb = noBiomeOf(pl)
        if (nb.isNullOrEmpty()) return false
        val cut = fdiv((pl.visOut - pl.visIn).toLong() * (1000 - biomeMiddle), 2000).toInt()
        val places = placesIn(pl.visIn + cut, pl.visOut - cut)
        for (p in nb) if (p in places) return true
        return false
    }

    private class Opts(
        val noGap: Boolean = false,
        val gapPx: Int? = null,
        val noCooldown: Boolean = false,
    )

    private val noOpts = Opts()

    /** Every block for one candidate: null when it may stand, else why not. */
    private fun blockOf(pl: Placement, o: Opts = noOpts): String? {
        if (pl.visIn < 1) return "opening"
        if (pl.row in gapRows && !o.noGap) {
            val r = gapCheck(pl, o.gapPx ?: gapAt(pl.row, placeAt(pl.tp))[0])
            if (r != null) return r
        }
        val cls = clsOf(pl)
        if (!o.noCooldown) {
            if (pl.row in keyCdRows && within(keyTimes[pl.key], pl.tp, keyCd)) return "cooldown"
            if ("castle" in cls && within(castleTimes, pl.tp, castleCd)) return "cooldown"
        }
        if (biomeFails(pl)) return "biome"
        if (pl.fixedY && !depthFit(pl)) return "depth"
        if (phaseFails(pl, cls)) return "phase"
        if (apartFails(pl, cls)) return "apart"
        if (clearFails(pl)) return "clear"
        if (groundFails(pl)) return "ground"
        if (!depthFit(pl)) return "depth"
        return null
    }

    private fun HomeSpec.gapOf(row: String, place: String): IntArray {
        val r = rows.getValue(row)
        val g = r.gap ?: return intArrayOf(0, 0)
        return (g.firstOrNull { it.first == place } ?: g[0]).second
    }

    // ---- Pools ----
    private val poolBags = HashMap<String, Bag<String>>()

    // A city's place: its trees are the village's or its own country's, set as far apart as a
    // city's are.
    private fun inTown(place: String) = place.startsWith("city")
    private fun poolPlace(place: String) = when {
        place == "city" -> "village"
        place.startsWith("city:") -> place.substring(5)
        else -> place
    }

    private fun gapAt(row: String, place: String): IntArray =
        spec.gapOf(row, if (inTown(place)) "city" else place)

    private fun poolFor(row: String, place: String) =
        spec.pools.firstOrNull { it.first == row && it.second == place }
            ?: spec.pools.firstOrNull { it.first == row && it.second == "open" }

    private fun poolOf(row: String, at: String): List<String> =
        poolFor(row, poolPlace(at))?.third ?: emptyList()

    private fun poolBag(row: String, at: String): Bag<String> = poolPlace(at).let { place ->
        poolBags.getOrPut("$row:$place") {
            val e = poolFor(row, place)
            Bag(rs(spec.rows.getValue(row).stream), e?.third?.filter { has(it) } ?: emptyList())
        }
    }

    private fun fallbackKey(row: String, at: String, c: Int): String? {
        val place = poolPlace(at)
        val e = spec.fallback.firstOrNull { it.first == row && it.second == place }
            ?: spec.fallback.firstOrNull { it.first == row && it.second == "default" }
        val keys = e?.third?.filter { has(it) } ?: emptyList()
        return if (keys.isNotEmpty()) keys[c % keys.size] else null
    }

    private fun zOf(row: String, key: String): Int =
        if ((row == "far" || row == "mid") &&
            spec.zOf.containsKey(key)) spec.zOf.getValue(key) else 1000

    private fun sized(z: Int, key: String): Int {
        val f = spec.size[key] ?: return z
        return Math.round((z.toDouble() * f) / 1000).toInt()
    }

    private fun zAt(row: String, key: String, y2: Int): Int = sized(
        if (row in treeRows) spec.treeZOf(y2) else spec.zAtDepth(
            zOf(row, key),
            spec.deepHome[row] ?: piece(key).base2,
            y2,
        ),
        key,
    )

    private fun fitDepth(
        pl0: Placement,
        row: String,
        key: String,
        at: (Int) -> Placement,
    ): Placement {
        var pl = pl0
        val b0 = dBand.getValue(row)
        val low = if (row !in treeRows) spec.minY2[key] else null
        val bandLo = if (low != null) maxOf(b0[0], low) else b0[0]
        for (i in 0 until 3) {
            val r = depthRange(pl)
            val l = maxOf(r[0], bandLo.toLong())
            val h = minOf(r[1], b0[1].toLong())
            if (l > h) break
            val y = minOf(maxOf(pl.y2.toLong(), l), h).toInt()
            if (y == pl.y2) break
            pl = at(y)
        }
        pl.fixedY = true
        return pl
    }

    private fun y2Of(row: String, key: String, r: Stream): Int {
        val p = piece(key)
        val low = spec.minY2[key]
        if (low != null && p.app == null &&
            !spec.treeY2.containsKey(row)) return maxOf(p.base2, low)
        if (p.app != null) return p.base2 + (if (row == "trees") 2 * spec.todayDrop else 0)
        spec.treeY2[row]?.let { return range(r, it[0], it[1]) }
        return p.base2
    }

    // ---- The opening (the approved still; the same for every seed) ----
    private val openingSlots = ArrayList<Slot>()
    private val townUsed = HashMap<String, Int>()
    private val postsAt = ArrayList<Int>()
    private val signs = ArrayList<Sign>()
    private val railSpans = ArrayList<LongArray>()
    private val signUsed = HashMap<String, Int>()

    private class Sign(val t: Int, val key: String)

    private fun placeUnit(
        slots: MutableList<Slot>,
        u: HomeSpec.TownUnit,
        tags: List<String>,
        left2: Int,
        flags: String,
        place: String = u.place,
    ): Slot {
        var px = left2
        u.keys.forEachIndexed { i, k ->
            if (i > 0) px += spec.town.partGap
            val p = piece(k)
            insert(mk("town", k, x0q = (px + p.ox2).toLong() * 2000, y2 = p.base2, flags = flags))
            px += p.w2
        }
        val w2 = px - left2
        val tp = left2 + fdiv(w2.toLong(), 2).toInt() - 600
        val unit = Slot(
            u.id,
            false,
            u.keys,
            tags,
            place,
            left2,
            w2,
            tp,
            u.keys.size > 1,
            u.solo,
            flags == "open",
        )
        slots.add(unit)
        addTags(tp, tags, u.keys[0])
        for (k in u.keys) townUsed[k] = tp
        return unit
    }

    init {
        for (h in spec.openHills) {
            val pl = mk(
                "hills${h.sub}",
                h.key,
                x0q = h.x.toLong() * Q,
                y2 = piece(h.key).base2,
                flags = "open,s${h.sub}",
            )
            pl.sub = h.sub
            pl.ord = h.idx.toLong()
            pl.ordSet = true
            insert(pl)
        }
        for (t in spec.openTrees) {
            insert(
                mk(
                    t.row,
                    t.key,
                    x0q = t.x.toLong() * Q,
                    y2 = t.y2,
                    z = spec.treeZOf(t.y2),
                    flags = "open",
                ),
            )
        }
        for ((key, x) in spec.openYard) {
            val pl = mk("yard", key, x0q = x.toLong() * Q, y2 = piece(key).base2, flags = "open")
            pl.opening = true
            insert(pl)
        }
        for ((unit, key, x) in spec.openTown) {
            val u = spec.units.getValue(unit)
            placeUnit(openingSlots, u, u.tags, 2 * x - piece(key).ox2, "open")
        }
        // KE-139: the still's near pieces, each a near pass of one part where the still has it
        // (the row spec read here: the near row's own field is set later in this class).
        val near = spec.rows.getValue("near")
        for (t in spec.openNear) {
            val z = sized(near.z, t.key)
            val p = piece(t.key)
            val w = 2L * p.w2 * z
            val pl = mk(
                "near", t.key, x0q = t.x.toLong() * Q - 2L * p.ox2 * z, z = near.z, y2 = t.y2,
                geo = Geo(0, w, 0, w, w / 2), flags = "open",
            )
            pl.parts = listOf(NearPart(t.key, z, 2L * p.ox2 * z))
            insert(pl)
        }
        for ((key, x) in spec.openPosts) {
            insert(mk("posts", key, x0q = x.toLong() * Q, y2 = piece(key).base2, flags = "open"))
            postsAt.add(x - spec.cx)
        }
    }

    // ---- Row cursors ----
    private val cursor = HashMap<String, Long>().apply {
        put("far", spec.farStart.toLong() * Q)
        put("mid", spec.farStart.toLong() * Q)
        for (r in listOf(
            "trees",
            "treesFar",
            "treesMid",
            "treesBetween",
        )) put(r, (spec.treesFrom - 10).toLong() * Q)
    }
    private val lastPlaced = HashMap<String, Int>().apply {
        for (r in listOf("far", "mid", "trees", "treesFar", "treesMid", "treesBetween")) put(r, 0)
    }
    private var townCursor = 0
    private var nearNext = spec.nearFrom
    private var flightNext = spec.skyFirst
    private var cloudNext: Int? = null
    private var postM = spec.postFromM
    private var lineId = 0
    private val hillNext = HashMap<Int, Int>().apply {
        fun lastOf(sub: Int) = lanes.getValue("hills$sub").maxOf { it.tp }
        put(1, lastOf(1) + 180 * 1000 / 70)
        put(2, lastOf(2) + 280 * 1000 / 70)
    }
    private val hillBags = mapOf(
        1 to Bag(rs("hills"), spec.shapes.filter { it.sub == 1 }.map { it.key }.filter { has(it) }),
        2 to Bag(rs("hills"), spec.shapes.filter { it.sub == 2 }.map { it.key }.filter { has(it) }),
    )

    // ---- Town ----
    private val townBags = spec.bags.associate { (id, list) ->
        id to Bag(rs("town"), list.filter { u -> spec.units.getValue(u).keys.all { has(it) } })
    }

    private fun unitW2(keys: List<String>): Int {
        var w = 0
        keys.forEachIndexed { i, k -> w += (if (i > 0) spec.town.partGap else 0) + piece(k).w2 }
        return w
    }

    private fun pitch2(w2: Int, spread: Int, solo: Boolean): Int {
        val t = spec.town
        val r = int(rs("town"), 1001)
        var p = fdiv(
            maxOf(t.pitch, w2 + t.over).toLong() * (1000 + fdiv(t.jitter.toLong() * r, 1000)),
            1000,
        ).toInt()
        if (spread != 0) p = fdiv(p.toLong() * spread, 1000).toInt()
        return p + (if (solo) t.solo else 0)
    }

    /** The next unit of a bag; [always]: also one whose buildings stood in the town just now. */
    private fun drawUnit(
        bagId: String,
        tpGuess: Int,
        always: Boolean = false,
    ): HomeSpec.TownUnit {
        val bag = townBags.getValue(bagId)
        fun lastUse(u: HomeSpec.TownUnit): Int {
            var m = Int.MIN_VALUE
            for (k in u.keys) townUsed[k]?.let { if (it > m) m = it }
            return m
        }
        var best: HomeSpec.TownUnit? = null
        for (i in 0 until 4) {
            val u = spec.units.getValue(bag.next()!!)
            if (always || tpGuess.toLong() - lastUse(u) >= spec.townCooldown) return u
            if (best == null || lastUse(u) < lastUse(best)) best = u
        }
        return best!!
    }

    private fun tpOfLeft(left2: Int, w2: Int) = left2 + fdiv(w2.toLong(), 2).toInt() - 600

    private fun fitUnit(u: HomeSpec.TownUnit, left2From: Int, must: Boolean = false): Int? {
        var left2 = left2From
        for (t in 0 until 10) {
            var px = left2
            var ok = true
            for ((i, k) in u.keys.withIndex()) {
                if (i > 0) px += spec.town.partGap
                val p = piece(k)
                val pl = mk("town", k, x0q = (px + p.ox2).toLong() * 2000, y2 = p.base2)
                if (apartFails(pl, clsOf(pl)) || clearFails(pl)) {
                    ok = false
                    break
                }
                px += p.w2
            }
            if (ok) return left2
            left2 += S
        }
        return if (must) left2From else null
    }

    private suspend fun SequenceScope<Unit>.townPhase(s: Stretch) {
        val t = spec.town
        val gr = spec.grammar.getValue(s.kind)
        // The first edge piece of a city shows 7 s before the city's own stretch.
        val until = if (stretches.getOrNull(s.i + 1)?.kind == "city") s.end - 5 * S else s.end
        if (s.i == 0) {
            val cafe = s.slots[0]
            townCursor = cafe.left2 + pitch2(cafe.w2, 0, false)
        }
        if (s.kind == "mountain") {
            for ((beat, tag) in s.chalets!!) {
                val u = drawUnit(s.bag!!, beat, always = true)
                val tags = listOf(tag)
                val w2 = unitW2(u.keys)
                val left2 = fitUnit(
                    u,
                    maxOf(beat + 600 - fdiv(w2.toLong(), 2).toInt(), townCursor),
                    true,
                )!!
                placeUnit(s.slots, u, tags, left2, "", s.place)
                townCursor = left2 + pitch2(w2, gr.spread, false)
                yield(Unit)
            }
        } else if (gr.none) {
            // The last edge piece is out of the way by then.
            townCursor = maxOf(townCursor, s.end + 600 + 8 * S)
        } else if (gr.empty) {
            if (s.castleBeat != null && has("tower-ruin")) {
                val u = spec.units.getValue(spec.castle.unit)
                val w2 = unitW2(u.keys)
                val left2 = fitUnit(
                    u,
                    maxOf(s.castleBeat!! + 600 - fdiv(w2.toLong(), 2).toInt(), townCursor + t.solo),
                    true,
                )!!
                placeUnit(s.slots, u, u.tags, left2, "")
                townCursor = left2 + pitch2(w2, gr.spread, true)
                yield(Unit)
            } else {
                val mid = s.start + fdiv((s.end - s.start).toLong(), 2).toInt()
                s.slots.add(
                    Slot("open", true, emptyList(), emptyList(), s.place, s.start + 600,
                        s.end - s.start, mid),
                )
            }
            townCursor = maxOf(townCursor, s.end + 600)
        } else {
            val r = rs("town")
            val farmAt = if (gr.farmGroup != 0 && chance(r, gr.farmGroup)) range(r, 1, 3) else -1
            val openAt = if (gr.openGap != 0 && chance(r, gr.openGap)) range(r, 1, 3) else -1
            val openLen = if (openAt >= 0) range(r, gr.openGapS!![0], gr.openGapS[1]) * S else 0
            val openPlace = if (s.kind in spec.country) s.kind else "open"
            var i = if (s.i == 0) 1 else 0
            while (true) {
                if (i == openAt) {
                    if (townCursor - 600 + openLen >= until) break
                    s.slots.add(
                        Slot("open", true, emptyList(), emptyList(), openPlace, townCursor, openLen,
                            townCursor + fdiv(openLen.toLong(), 2).toInt() - 600),
                    )
                    townCursor += openLen
                    yield(Unit)
                    i++
                    continue
                }
                val u = drawUnit(if (i == farmAt) "farm" else gr.bag!!, townCursor - 600)
                val w2 = unitW2(u.keys)
                val lead = if (u.solo) t.solo else 0
                val left2 = fitUnit(u, townCursor + lead)
                if (left2 == null) {
                    townCursor += S
                    if (tpOfLeft(townCursor, w2) >= until) break
                    yield(Unit)
                    i++
                    continue
                }
                if (tpOfLeft(left2, w2) >= until) break
                placeUnit(s.slots, u, u.tags, left2, "")
                townCursor = left2 + pitch2(w2, gr.spread, u.solo)
                yield(Unit)
                i++
            }
        }
    }

    // ---- Reservations ----
    private suspend fun SequenceScope<Unit>.reserve(s: Stretch?) {
        if (s == null || s.reserved) return
        s.reserved = true
        if (s.city != null) reserveCity(s)
        if (s.viaduct != null) reserveLine(s, false)
        if (s.train != null) reserveLine(s, true)
    }

    // Where a city's district and its water pass: the pieces before the city with its first
    // district, those behind it with its last.
    private fun districtAt(s: Stretch, j: Int) =
        s.centre + (j - fdiv(s.visit.size - 1L, 2).toInt()) * spec.apart

    private fun atEdge(s: Stretch, x: Int) =
        if (x < 0) s.centre - s.passage!!.out else s.centre + s.passage!!.out

    private fun seaAt(s: Stretch, m: Int) =
        atEdge(s, m) + fdiv(m * 2000L, 4L * edgeN).toInt()

    /** When a flat picture with these [ends] is on screen, its middle passing at [tp]. */
    private fun flatShown(ends: List<IntArray?>, shift: Int, tp: Int): Pair<Int, Int> {
        var a = Long.MAX_VALUE
        var b = Long.MIN_VALUE
        ends.forEachIndexed { i, e ->
            if (e == null) return@forEachIndexed
            val m = 4L * (spec.land.n[i * spec.groundStep] + shift)
            a = minOf(a, tp - cdiv(WQ - CXQ - e[0] * 2000L, m))
            b = maxOf(b, tp + cdiv(CXQ + e[1] * 2000L, m))
        }
        return a.toInt() to b.toInt()
    }

    /**
     * Lays what is flat, bent by its depth ([HomeSpec.Land]), by its middle's moment [tp]; its
     * speed is its horizon line's, [shift] thousandths more for what goes with the edge row.
     */
    private fun layFlat(key: String, tp: Int, shift: Int, flags: String) {
        val land = spec.land
        val n = land.n[0] + shift
        val p = piece(key)
        val ends = spec.groundEnds.getValue(key)
        val pl = mk(
            "cityGround", key, x0q = CXQ + 4L * n * tp, n = n, y2 = land.horizon, flags = flags,
            geo = Geo(0, 0, -2000L * p.ox2, 2000L * (p.w2 - p.ox2), 0),
        )
        val (a, b) = flatShown(ends, shift, tp)
        pl.visIn = a
        pl.visOut = b
        pl.sub = if (shift != 0) 1 else 0
        insert(pl)
        flats.add(Flat(tp, shift, ends, pl.visIn, pl.visOut))
    }

    private suspend fun SequenceScope<Unit>.reserveCity(s: Stretch) {
        val c = cityById.getValue(s.city!!)
        val centre = s.centre
        val out = s.passage!!.out
        val land = spec.land
        insert(s.skyline!!)
        yield(Unit)
        s.visit.forEachIndexed { j, v ->
            val d = c.districts[v]
            val at = districtAt(s, j)
            if (d.ground != null) layFlat(d.ground, at, 0, "d${v + 1}")
            for ((k, y) in d.on) {
                val n = land.n[y]
                val pl = mk("cityOn", k, x0q = CXQ + 4L * n * at, n = n, y2 = land.horizon + y)
                pl.sub = if (y <= land.front) 0 else 1
                insert(pl)
                things.add(pl)
            }
            insert(mk("cityMid", d.mid, tp = at, y2 = piece(d.mid).base2, box = true))
            insert(mk("cityFront", d.front, tp = at, y2 = piece(d.front).base2, box = true))
            yield(Unit)
        }
        for ((k, x) in c.rails) {
            val x0q = CXQ + 4L * edgeN * (centre + out) + x * 2000L
            insert(mk("cityTrack", k, x0q = x0q, y2 = piece(k).base2))
        }
        for ((k, m) in c.seas) {
            layFlat(k, seaAt(s, m), land.edgeShift, "sea")
        }
        for ((k, x) in c.edges) {
            val x0q = CXQ + 4L * edgeN * atEdge(s, x) + x * 2000L
            insert(mk("cityEdge", k, x0q = x0q, y2 = piece(k).base2))
        }
        yield(Unit)
        val heli = s.heli
        if (heli != null) {
            insert(heli)
            yield(Unit)
        }
        cityNear(s, c)
    }

    private val nearOwn = HashMap<String, Bag<String>>()
    private val nearAny = HashMap<String, Bag<String>>()

    /**
     * Two to four near things a passage, its own and generic ones that suit it, one at least its
     * own, each in its share of the passage so there is clear road between two.
     */
    private suspend fun SequenceScope<Unit>.cityNear(s: Stretch, c: HomeSpec.City) {
        val r = rs("city")
        val nc = spec.city.near
        val own = nearOwn.getOrPut(c.id) { Bag(r, c.near.filter { has(it) }) }
        val any = nearAny.getOrPut(c.id) { Bag(r, c.nearAny.filter { has(it) }) }
        val n = range(r, spec.cityNearCount[0], spec.cityNearCount[1])
        val sure = int(r, n)
        val a = s.start + nc.edge
        val part = fdiv((s.end - s.start - 2 * nc.edge).toLong(), n.toLong()).toInt()
        val used = HashSet<String>()
        for (i in 0 until n) {
            val at = range(r, nc.inside[0], nc.inside[1])
            val tp = a + i * part + fdiv(part.toLong() * at, 1000).toInt()
            val its = i == sure || any.size == 0 || chance(r, nc.own)
            for (j in 0 until nc.cands) {
                val key = (if (its || j > 2) own else any).next() ?: break
                if (key in used) continue
                val pl = mkNear(key, variantBag(key).next()!!, tp, "cityNear")
                if (blockOf(pl) != null) continue
                insert(pl)
                used.add(key)
                break
            }
            yield(Unit)
        }
    }

    private suspend fun SequenceScope<Unit>.reserveLine(s: Stretch, isTrain: Boolean) {
        val d = if (isTrain) spec.train else spec.viaduct
        val f = (if (isTrain) s.train else s.viaduct)!!
        val kind = if (isTrain) "train" else "viaduct"
        val row = d.row
        val n = spec.rows.getValue(row).n
        val keys = ArrayList<String>()
        keys.add(f.start.second)
        // A run's plain parts; the viaduct's steel span stands in for one of them (KE-139).
        fun plainRun(count: Int, side: String) = repeat(count) { i ->
            val b = f.bridge
            keys.add(if (b != null && b.first == side && b.second == i) d.bridge!! else d.plain)
        }
        plainRun(f.a, "a")
        if (f.train) keys.addAll(d.train)
        plainRun(f.c, "c")
        keys.add(f.end.second)
        if (!keys.all { has(it) }) return
        val widths = keys.map { 2L * piece(it).dw2 * 1000 }
        val wq = widths.sum()
        val other = if (isTrain) "far" else "mid"
        val pad = (if (isTrain) d.farPad else d.midPad).toLong() * Q
        for (t in 0 until d.tries) {
            val mid = f.at + t * d.step
            val left = CXQ + 4L * n * mid - wq / 2
            val (vIn, vOut) = visOf(n, left, 0, wq)
            val ln = Line(kind, n, left, left + wq, mid, vIn, vOut)
            var ok = ln.visIn >= 1
            if (ok) {
                for (o in lanes.getValue(row)) {
                    if (o.nogap) continue
                    val gq = maxOf(d.clear.toLong() * Q, o.pad.toLong() * Q)
                    if (o.x0q + o.fr + gq > ln.lq && o.x0q + o.fl - gq < ln.rq) {
                        ok = false
                        break
                    }
                }
            }
            if (ok) for (o in lanes.getValue(other)) if (movingOverlap(
                o,
                ln,
                pad,
            )) { ok = false; break }
            if (ok) {
                for (o in lines) {
                    if (o.kind == "passage" && meet(
                            n, ln.lq, ln.rq, ln.visIn, ln.visOut,
                            o.n, o.lq, o.rq, o.visIn, o.visOut, d.clear.toLong() * Q,
                        )
                    ) {
                        ok = false
                        break
                    }
                }
            }
            if (ok &&
                isTrain) for (o in lanes.getValue("near")) if (Math.abs(o.tp - mid) <= d
                    .nearBand) { ok = false; break }
            if (ok) {
                for (o in lines) {
                    val need = when (o.kind) {
                        "passage" -> 0
                        kind -> if (isTrain) trainCd else 0
                        else -> tvCd
                    }
                    if (need != 0 && Math.abs(o.mid - mid) < need) {
                        ok = false
                        break
                    }
                }
            }
            if (ok) {
                var o = left
                for (i in keys.indices) {
                    if (!ok) break
                    val pl = mk(row, keys[i], x0q = o, y2 = piece(keys[i]).base2)
                    val r = depthRange(pl)
                    if (pl.y2 < r[0] || pl.y2 > r[1]) ok = false
                    o += widths[i]
                }
            }
            if (!ok) {
                yield(Unit)
                continue
            }
            ln.id = ++lineId
            var o = left
            val parts = ArrayList<Placement>()
            keys.forEachIndexed { i, k ->
                val pl = mk(
                    row,
                    k,
                    x0q = o,
                    y2 = piece(k).base2,
                    flags = "L${ln.id}",
                    pad = d.clear,
                )
                pl.line = ln.id
                pl.noFam = true
                parts.add(insert(pl))
                o += widths[i]
            }
            if (!isTrain) {
                for ((i, tk) in listOf(0 to f.trees[0], keys.size - 1 to f.trees[1])) {
                    if (tk == null || !has(tk)) continue
                    val seat = piece(tk).seat ?: continue
                    val (u, h) = seat
                    val end = parts[i]
                    val mid0 = end.x0q + (if (i == 0) u else d.endW2 - u).toLong() * 2000
                    val pl = mk(
                        row,
                        tk,
                        x0q = mid0 - 12L * Q,
                        y2 = piece(tk).base2,
                        flags = "L${ln.id},sp",
                    )
                    pl.lift = (h - 1) / 2
                    pl.nogap = true
                    pl.line = ln.id
                    pl.noFam = true
                    pl.ord = end.tp.toLong()
                    pl.ordSet = true
                    insert(pl)
                }
                addTags(mid, d.tags, "far-viaduct")
            }
            lines.add(ln)
            yield(Unit)
            return
        }
        s.features.add("${kind}Lost" to "1")
        changed()
    }

    private suspend fun SequenceScope<Unit>.anchorPlace(
        row: String,
        key: String,
        tp: Int,
        flags: String,
    ): Placement? {
        val rw = spec.rows.getValue(row)
        val deep = row in deepRows
        val y0 = y2Of(row, key, rs(rw.stream))
        val tries = if (rw.tries != 0) rw.tries else 8
        val step = if (rw.step != 0) rw.step else S
        for (t in 0 until tries) {
            val at = { y: Int ->
                val z = if (deep) zAt(row, key, y) else zOf(row, key)
                mk(row, key, tp = tp + t * step, z = z, y2 = y, flags = flags)
            }
            val pl = if (deep) fitDepth(at(y0), row, key, at) else at(y0)
            val why = blockOf(pl)
            if (why == null) {
                insert(pl)
                if (pl.tp > lastPlaced.getValue(row)) lastPlaced[row] = pl.tp
                yield(Unit)
                return pl
            }
            if (why == "biome" || why == "cooldown") break
        }
        yield(Unit)
        return null
    }

    // ---- Hills ----
    private val hillN = spec.rows.getValue("hills").n

    private fun bandAt(t: Int): String {
        var i = maxOf(0, stretchIndexAt(t) - 1)
        while (i < stretches.size && stretches[i].start <= t + spec.hillsBand) {
            val s = stretches[i]
            if (s.place == "mountain" && t >= s.start - spec.hillsBand &&
                t < s.end + spec.hillsBand) return "range"
            i++
        }
        val kind = stretchAt(t)?.kind
        return if (kind == "city" || kind == "polder") "open" else "low"
    }

    private val pitch = mapOf(
        "range" to mapOf(1 to intArrayOf(180, 260), 2 to intArrayOf(300, 450)),
        "low" to mapOf(2 to intArrayOf(280, 520)),
        "open" to emptyMap(),
    )

    private suspend fun SequenceScope<Unit>.hillsPhase(s: Stretch) {
        for (sub in intArrayOf(1, 2)) {
            while (hillNext.getValue(sub) < s.end) {
                val t = hillNext.getValue(sub)
                val pr = pitch.getValue(bandAt(t))[sub]
                if (pr == null) {
                    hillNext[sub] = t + S
                    yield(Unit)
                    continue
                }
                val key = hillBags.getValue(sub).next()
                if (key != null) {
                    val pl = mk("hills$sub", key, tp = t, y2 = piece(key).base2, flags = "s$sub")
                    if (!clearFails(pl) && pl.visIn >= 1 && depthFit(pl)) {
                        pl.sub = sub
                        pl.ord = 1_000_000_000_000L + pl.tp
                        pl.ordSet = true
                        insert(pl)
                    }
                }
                hillNext[sub] = t + fdiv(
                    range(rs("hills"), pr[0], pr[1]).toLong() * 1000,
                    hillN.toLong(),
                ).toInt()
                yield(Unit)
            }
        }
    }

    // ---- Far, middle, trees ----
    private fun attemptRow(row: String) {
        val rw = spec.rows.getValue(row)
        val r = rs(rw.stream)
        val n = rw.n
        val cur0 = cursor.getValue(row)
        val tpc = fdiv(cur0 - CXQ, 4L * n).toInt()
        val here = placeAt(tpc)
        val g = gapAt(row, here)
        val gmin = g[0]
        val gap = range(r, g[0], g[1]).toLong() * Q
        val stepQ = 4L * n * rw.step
        val fallback = !inTown(here) && tpc - lastPlaced.getValue(row) > rw.maxEmpty
        var place = placeAt(fdiv(cur0 + gap - CXQ, 4L * n).toInt())
        val opts = Opts(noCooldown = fallback, gapPx = gmin)
        val flags = if (fallback) "fb" else ""
        for (c in 0 until rw.cands) {
            val key = (if (fallback) fallbackKey(
                row,
                place,
                c,
            ) else poolBag(row, place).next()) ?: break
            val y2 = y2Of(row, key, r)
            val deep = if (row in treeRows) piece(key).app == null else row in deepRows
            val z = if (deep) zAt(row, key, y2) else zOf(row, key)
            val gm = geo(key, z)
            var nextCand = false
            for (t in 0 until rw.tries) {
                val left = cur0 + gap + t * stepQ
                val tp = cdiv(left - gm.fl + gm.c - CXQ, 4L * n).toInt()
                var pl = mk(row, key, tp = tp, z = z, y2 = y2, geo = gm, flags = flags)
                if (deep) {
                    pl = fitDepth(pl, row, key) { y ->
                        val z2 = zAt(row, key, y)
                        val g2 = geo(key, z2)
                        mk(
                            row,
                            key,
                            tp = cdiv(left - g2.fl + g2.c - CXQ, 4L * n).toInt(),
                            z = z2,
                            y2 = y,
                            geo = g2,
                            flags = flags,
                        )
                    }
                }
                val there = placeAt(pl.tp)
                if (!fallback && there != place && key !in poolOf(row, there)) {
                    place = there
                    nextCand = true
                    break
                }
                val why = blockOf(pl, opts)
                if (why == null) {
                    if (row == "trees" && piece(key).app != null) {
                        pl.drop = true
                        pl.flags = if (pl.flags.isNotEmpty()) "${pl.flags},drop" else "drop"
                    }
                    insert(pl)
                    cursor[row] = pl.x0q + pl.fr
                    lastPlaced[row] = maxOf(lastPlaced.getValue(row), pl.tp)
                    return
                }
                if (why == "gap>") {
                    cursor[row] = maxOf(cur0 + stepQ, blockRight)
                    return
                }
                if (why == "biome" || why == "cooldown") break
            }
            if (nextCand) continue
        }
        cursor[row] = cur0 + gmin.toLong() * Q + stepQ
    }

    private suspend fun SequenceScope<Unit>.rowPhase(row: String, s: Stretch) {
        val rw = spec.rows.getValue(row)
        val r = rs(rw.stream)
        if (row == "far" || row == "mid") {
            if (s.kind == "city") {
                // Nothing of the country in a passage: it goes on behind it.
                cursor[row] = maxOf(cursor.getValue(row), CXQ + 4L * rw.n * s.end)
                lastPlaced[row] = maxOf(lastPlaced.getValue(row), s.end)
                return
            }
            for (a in spec.anchors[s.place] ?: emptyList()) {
                if (a.row != row) continue
                val t = beatOf(s, a.beat)
                if (t == null || !chance(r, a.p)) continue
                val key = if (a.keys.size > 1) a.keys[int(r, a.keys.size)] else a.keys[0]
                if (has(key)) anchorPlace(row, key, t + a.dt, "a")
            }
            for (u in s.slots) {
                for (k in u.keys) {
                    for (c in spec.companions) {
                        if (c.townKey != k || c.row != row) continue
                        if (chance(r, c.p) &&
                            has(c.piece)) anchorPlace(row, c.piece, u.tp + spec.companionDt, "c")
                    }
                }
            }
        }
        while (fdiv(cursor.getValue(row) - CXQ, 4L * rw.n) < s.end) {
            attemptRow(row)
            yield(Unit)
        }
    }

    // ---- Yard ----
    private val yardBags = HashMap<String, Bag<HomeSpec.YardEntry>>()
    private fun yardBag(place: String): Bag<HomeSpec.YardEntry> = yardBags.getOrPut(place) {
        val e = spec.yard.firstOrNull { it.first == place } ?: spec.yard
            .first { it.first == "open" }
        Bag(rs("yard"), e.second.filter { has(it.key) }) { a, b -> a === b }
    }

    private suspend fun SequenceScope<Unit>.yardPhase(s: Stretch) {
        val r = rs("yard")
        var si = 0
        while (si < s.slots.size) {
            val sl = s.slots[si++]
            if (sl.opening) continue
            val spots = if (sl.open) {
                listOf(
                    sl.left2 + fdiv(3L * sl.w2, 10).toInt(),
                    sl.left2 + fdiv(7L * sl.w2, 10).toInt(),
                )
            } else {
                val a = sl.left2 - 40 - 2 * int(r, 31)
                val b = sl.left2 + sl.w2 + 20 + 2 * int(r, 31)
                if (sl.group) listOf(
                    a,
                    b,
                    sl.left2 + fdiv(sl.w2.toLong(), 2).toInt(),
                ) else listOf(a, b)
            }
            for (at in spots) {
                if (chance(r, 250)) continue
                for (tries in 0 until 3) {
                    val e = yardBag(sl.place).next() ?: break
                    val p = piece(e.key)
                    val y2 = if (p.app != null) p.base2 else range(
                        r,
                        spec.yardY2[0],
                        spec.yardY2[1],
                    )
                    val pl = mk("yard", e.key, tp = at - 600, z = e.z, y2 = y2, box = true)
                    if (pl.visIn < 1 || clearFails(pl)) break
                    if (biomeFails(pl)) continue
                    if (!depthFit(pl)) continue
                    insert(pl)
                    break
                }
            }
            yield(Unit)
        }
    }

    // ---- Near ----
    private val nr = spec.rows.getValue("near")
    private val placesOfNear = spec.places.toMap()
    private val nearBiomeOf = spec.nearBiome.toMap()
    private val propPlaces = spec.props.toMap()
    private val allPlaces = spec.nearBiome.map { it.first }
    private fun nearOk(k: String, place: String): Boolean {
        val nb = nearBiomeOf[place] ?: emptyList()
        return (placesOfNear[k] ?: emptyList()).any { it in nb }
    }

    private val nearNoBiome: Map<String, List<String>> =
        spec.near.filter { has(it) }.associateWith { k -> allPlaces.filter { !nearOk(k, it) } }
    private val nearBags = HashMap<String, Bag<String>>()
    private fun nearBag(place: String) = nearBags.getOrPut(place) {
        Bag(rs("near"), spec.near.filter { has(it) && nearOk(it, place) })
    }

    /** One of a near building's variants: props left and right of it. */
    class Variant(val l: List<String>, val r: List<String>)

    private val variantCache = HashMap<String, List<Variant>>()
    private fun isCar(k: String) = k.startsWith("car-")

    private fun variantsOf(b: String): List<Variant> {
        variantCache[b]?.let { return it }
        var h = 7
        for (ch in b) h = h * 31 + ch.code
        val r = Stream(WorldRandom.fmix32(h))
        val bPlaces = placesOfNear[b] ?: emptyList()
        fun fits(k: String) = (propPlaces[k] ?: emptyList()).any { it in bPlaces }
        val ok = spec.props.map { it.first }.filter { has(it) && fits(it) }
        val cars = ok.filter { isCar(it) }
        val other = ok.filter { !isCar(it) }
        val out = ArrayList<Variant>()
        val sigs = ArrayList<String>()
        val uses = HashMap<String, Int>()
        fun pick(arr: List<String>): String? {
            class R(val k: String, val u: Int, val x: Int, val i: Int)
            val ranked = arr.mapIndexed { i, k -> R(k, uses[k] ?: 0, int(r, 1000), i) }
                .sortedWith(compareBy({ it.u }, { it.x }, { it.i }))
            return ranked.firstOrNull()?.k
        }
        val want = minOf(4, maxOf(1, ok.size))
        var i = 0
        var tries = 0
        while (out.size < want && tries < 40) {
            tries++
            val vl = ArrayList<String>()
            val vr = ArrayList<String>()
            val car = if (cars.isNotEmpty() && i % 2 == 0) pick(cars) else null
            if (car != null) vr.add(car)
            val nn = if (car != null) int(r, 2) else 1 + int(r, 2)
            var j = 0
            while (j < nn && other.isNotEmpty()) {
                val p = pick(other.filter { it !in vl && it !in vr })
                if (p != null) (if (car != null || int(r, 2) == 0) vl else vr).add(p)
                j++
            }
            val sig = (vl + "|" + vr).joinToString(",")
            if (vl.size + vr.size == 0 || sig in sigs) continue
            for (p in vl + vr) uses[p] = (uses[p] ?: 0) + 1
            sigs.add(sig)
            out.add(Variant(vl, vr))
            i++
        }
        if (out.isEmpty()) out.add(Variant(emptyList(), emptyList()))
        variantCache[b] = out
        return out
    }

    internal fun variantOf(key: String, i: Int): Variant = variantsOf(key)[i]

    private val variantBags = HashMap<String, Bag<Int>>()
    private fun variantBag(k: String) =
        variantBags.getOrPut(k) { Bag(rs("near"), variantsOf(k).indices.toList()) }

    private fun mkNear(key: String, vi: Int, tp: Int, cls: String?): Placement {
        val v = variantsOf(key)[vi]
        val gapQ = nr.partGap.toLong() * nr.z * 4
        val parts = ArrayList<NearPart>()
        var dx = 0L
        fun add(k: String, z0: Int) {
            val p = piece(k)
            val z = sized(z0, k)
            parts.add(NearPart(k, z, dx + 2L * p.ox2 * z))
            dx += 2L * p.w2 * z + gapQ
        }
        for (p in v.l) if (has(p)) add(p, if (isCar(p)) nr.carZ else nr.z)
        add(key, nr.z)
        for (p in v.r) if (has(p)) add(p, if (isCar(p)) nr.carZ else nr.z)
        check(dx % 2 == 0L) { "a near pass of odd width" }
        val pl = mk("near", key, tp = tp, z = nr.z, y2 = nr.y2, variant = vi, geo = Geo(
            0,
            dx,
            0,
            dx,
            dx / 2,
        ),
            flags = if (cls != null) "city" else "")
        pl.parts = parts
        pl.cls = cls
        return pl
    }

    private suspend fun SequenceScope<Unit>.nearPhase(s: Stretch) {
        val r = rs("near")
        while (nearNext < s.end) {
            val t = nearNext
            nearNext = t + range(r, nr.pitch!![0], nr.pitch[1])
            if (chance(r, nr.skip)) {
                yield(Unit)
                continue
            }
            val bag = nearBag(placeAt(t))
            for (c in 0 until 6) {
                val key = bag.next() ?: break
                val pl = mkNear(key, variantBag(key).next()!!, t, null)
                if (blockOf(pl) == null) {
                    insert(pl)
                    break
                }
            }
            yield(Unit)
        }
    }

    // ---- Sky ----
    private fun mkFlight(key: String, n: Int, t0: Int, y2: Int, z: Int, flip: Boolean): Placement {
        val p = piece(geoKey(key))
        val gm = geo(key, z)
        val originAtT0 = if (n < 0) -2L * p.w2 * z + 2L * p.ox2 * z else WQ + 2L * p.ox2 * z
        val pl = mk("sky", key, x0q = originAtT0 + 4L * n * t0, n = n, z = z, y2 = y2, geo = gm,
            flags = if (flip) "n$n,flip" else "n$n")
        pl.flip = flip
        return pl
    }

    private fun fly(key: String, n: Int, t0: Int, y2: Int, z: Int, flip: Boolean): Placement? {
        var t = t0
        val flight = "flight" in (spec.cls[key] ?: emptyList())
        val until = stretches.last().end + spec.city.heli.at - spec.waitAfter
        for (i in 0..spec.waitTries) {
            val pl = mkFlight(key, n, t, y2, z, flip)
            if (flight && pl.visOut > until) return null
            val why = blockOf(pl, Opts(noGap = true)) ?: return insert(pl)
            val blocker = apartBlocker
            if (why != "apart" || blocker == null) return null
            // Until 3 s after the other has gone, or as long as the rule that met it keeps them
            // apart (clouds: 10 s), so it does not meet the same one again on every try.
            t = blocker.visOut + maxOf(spec.waitAfter, apartMargin)
        }
        return null
    }

    private fun launch(key: String, k: HomeSpec.SkyKind, t0: Int, r: Stream) {
        val left = k.dir == "left" || (k.dir == "both" && chance(r, 500))
        val n = (if (left) 1 else -1) * range(r, k.n[0], k.n[1])
        val y2 = range(r, k.y2[0], k.y2[1])
        val flip = k.faces != null && k.faces != (if (left) "left" else "right")
        fly(key, n, t0, y2, k.z, flip)
    }

    private val skyR = rs("sky")
    private val flightBag = Bag(skyR, spec.skyBag.filter { it == "birds" || has("$it@0") })
    private val birdBag = Bag(skyR, spec.birds.filter { has("$it@0") })
    private val cloudBag = Bag(skyR, spec.cloudKeys.filter { has("$it@0") })

    private suspend fun SequenceScope<Unit>.skyPhase(s: Stretch) {
        val r = skyR
        while (flightNext < s.end) {
            val t0 = flightNext
            flightNext = t0 + range(r, spec.skyEvery[0], spec.skyEvery[1])
            val kind = flightBag.next()
            val key = if (kind == "birds") birdBag.next() else kind
            val k = key?.let { spec.skyKinds[it] }
            if (key != null && k != null &&
                (k.places == null || placeAt(t0) in k.places)) launch(key, k, t0, r)
            yield(Unit)
        }
        if (cloudNext == null) cloudNext = range(r, spec.cloudFirst[0], spec.cloudFirst[1])
        while (cloudNext!! < s.end) {
            val t0 = cloudNext!!
            cloudNext = t0 + range(r, spec.cloudEvery[0], spec.cloudEvery[1])
            val key = cloudBag.next()
            if (key != null) {
                val kind = spec.cloudOwnY2[key]?.let { spec.clouds.withY2(it) } ?: spec.clouds
                launch(key, kind, t0, r)
            }
            yield(Unit)
        }
    }

    // ---- Roadside ----
    private fun signIdx(t: Int): Int {
        var lo = 0
        var hi = signs.size
        while (lo < hi) {
            val m = (lo + hi) ushr 1
            if (signs[m].t <= t) lo = m + 1 else hi = m
        }
        return lo
    }

    private fun free(t: Int): Boolean {
        if (t <= spec.signFirst) return false
        val i = signIdx(t)
        if ((i > 0 && t - signs[i - 1].t < spec.signMin) ||
            (i < signs.size && signs[i].t - t < spec.signMin)) return false
        for (sp in railSpans) if (4L * t > sp[0] - 80 && 4L * t < sp[1] + 80) return false
        for (p in postsAt) if (Math.abs(p - t) < spec.postSign) return false
        return true
    }

    private fun placeSign(key: String, t: Int, why: String) {
        insert(
            mk(
                "signs",
                key,
                x0q = (spec.cx + t).toLong() * Q,
                y2 = piece(key).base2,
                z = sized(1000, key),
                flags = why,
            ),
        )
        signs.add(signIdx(t), Sign(t, key))
        signUsed[key] = (signUsed[key] ?: 0) + 1
    }

    /**
     * A sign at t or the nearest free offset; [key] says which sign where it lands (null: not
     * there).
     */
    private fun put(key: (Int) -> String?, t: Int, why: String): Int? {
        for (d in spec.offsets) {
            if (!free(t + d)) continue
            val k = key(t + d)
            if (k == null || !has(k)) continue
            placeSign(k, t + d, why)
            return t + d
        }
        return null
    }

    private fun inCity(a4: Long, b4: Long): Boolean {
        for (c in cities) if (a4 <= 4L * c.winB && b4 >= 4L * c.winA) return true
        return false
    }

    private suspend fun SequenceScope<Unit>.railsFor(s: Stretch) {
        val list = ArrayList<Pair<Int, String>>()
        val ch = s.chalets
        if (s.kind == "mountain" && ch != null) {
            val a = ch.first().first
            val b = ch.last().first
            for ((pm, what) in spec.rail.mountain) list.add(
                a + fdiv((b - a).toLong() * pm, 1000).toInt() to what,
            )
        } else if (s.rail) {
            for ((pm, what) in spec.rail.openAt) list.add(
                s.start + fdiv((s.end - s.start).toLong() * pm, 1000).toInt() to what,
            )
        }
        val rr = rs("rails")
        for ((t0, what) in list) {
            val n = if (what == "timber") 0 else range(rr, spec.rail.segs[0], spec.rail.segs[1]) + 1
            for (tr in 0 until spec.rail.tries) {
                val t = t0 + tr * spec.rail.step
                val a4: Long
                val b4: Long
                val pieces = ArrayList<Pair<String, Long>>()
                if (what == "timber") {
                    if (!has(spec.timber)) break
                    val p = piece(spec.timber)
                    a4 = 4L * t - p.w2
                    b4 = 4L * t + p.w2
                    pieces.add(spec.timber to (4L * spec.cx + a4) * (Q / 4) + p.ox2.toLong() * 2000)
                } else {
                    val x0 = t - fdiv(n.toLong() * spec.rail.span, 2).toInt()
                    a4 = 4L * x0
                    b4 = 4L * (x0 + n * spec.rail.span)
                    for (i in 0 until n) {
                        val k = if (i == 0) spec.railPieces[0] else if (i == n - 1) spec
                            .railPieces[2] else spec.railPieces[1]
                        pieces.add(k to (spec.cx + x0 + i * spec.rail.span).toLong() * Q)
                    }
                }
                if (inCity(a4, b4)) break
                if (signs.any { 4L * it.t > a4 - 80 && 4L * it.t < b4 + 80 }) continue
                for ((k, x0q) in pieces) {
                    if (!has(k)) continue
                    val pl = mk("posts", k, x0q = x0q, y2 = piece(k).base2, flags = "rail")
                    pl.cls = "rail"
                    insert(pl)
                }
                railSpans.add(longArrayOf(a4, b4))
                break
            }
            yield(Unit)
        }
    }

    private suspend fun SequenceScope<Unit>.roadPhase(s: Stretch) {
        val r = rs("road")
        val winA = if (s.i == 0) spec.signFirst else s.start - spec.edge
        val winB = s.end - spec.edge
        railsFor(s)
        val src = tagList.filter { it.tp >= s.start && it.tp < s.end }
            .sortedWith(compareBy<Tag>({ it.tp }, { it.key }, { it.tag }))
        val must = tagList.filter { it.tp >= s.end }
            .flatMap { e ->
                (spec.tie[e.tag] ?: emptyList()).filter { it.p >= 1000 }.map { e.tp + it.dt }
            }
        fun clearOfMust(u: Int) = must.none { Math.abs(it - u) < spec.signMin }
        for (always in booleanArrayOf(true, false)) {
            for (e in src) {
                for (tie in spec.tie[e.tag] ?: emptyList()) {
                    if ((tie.p >= 1000) != always || !chance(r, tie.p)) continue
                    val key = if (tie.alt != null && int(r, 2) == 1) tie.alt else tie.key
                    val cd = spec.cooldownOf("sign:${tie.key}")
                    put({ u ->
                        val cooling = cd != 0 &&
                            signs.any { it.key == tie.key && Math.abs(it.t - u) <= cd }
                        if (cooling || (!always && !clearOfMust(u))) null else key
                    }, e.tp + tie.dt, "tie")
                }
                yield(Unit)
            }
        }
        var a = winA
        run {
            val i = signIdx(winA)
            if (i > 0) a = signs[i - 1].t
        }
        while (a < winB) {
            val j = signIdx(a)
            val nb = if (j < signs.size) signs[j].t.toLong() else Long.MAX_VALUE
            val b = minOf(nb, winB.toLong()).toInt()
            val thr = range(r, spec.fillGap[0], spec.fillGap[1])
            if (b - a > thr) {
                val a2 = maxOf(a, winA)
                val at = a2 + fdiv(
                    (b - a2).toLong() * range(r, spec.fillAt[0], spec.fillAt[1]),
                    1000,
                ).toInt()
                if (at >= winA && at < winB) {
                    val filler = { u: Int ->
                        if (!clearOfMust(u)) {
                            null
                        } else {
                            val pool = (if (inMountain(u)) spec.mfill else spec.fill)
                                .filter { has(it) }
                            class R(val k: String, val n: Int, val x: Int, val i: Int)
                            pool.mapIndexed { i, k -> R(k, signUsed[k] ?: 0, int(r, 1000), i) }
                                .sortedWith(
                                    compareBy({ it.n }, { it.x }, { it.i }),
                                ).firstOrNull()?.k
                        }
                    }
                    if (put(filler, at, "fill") != null) {
                        yield(Unit)
                        continue
                    }
                }
            }
            a = b
            yield(Unit)
        }
        while (true) {
            val t = spec.postFrom - spec.cx + spec.postEvery * postM
            if (t >= winB) break
            val m = postM++
            val pad = 4L * spec.postRail
            if (signs.any { Math.abs(it.t - t) < spec.postSign } ||
                railSpans.any { 4L * t > it[0] - pad && 4L * t < it[1] + pad }
            ) {
                continue
            }
            val key = if (inMountain(t) && spec.stone.all { has(it) }) {
                spec.stone[m % spec.stone.size]
            } else if (placeAt(t) == "farm" && has(spec.wood)) {
                spec.wood
            } else {
                spec.post
            }
            insert(mk("posts", key, x0q = (spec.cx + t).toLong() * Q, y2 = piece(key).base2))
            postsAt.add(t)
            yield(Unit)
        }
        val cut = s.start - 60 * S
        tagList.removeAll { it.tp < cut }
        while (signs.isNotEmpty() && signs[0].t < cut) signs.removeAt(0)
        while (postsAt.isNotEmpty() && postsAt[0] < cut) postsAt.removeAt(0)
        for (i in railSpans.size - 1 downTo 0) if (railSpans[i][1] < 4L * cut) railSpans.removeAt(i)
    }

    // ---- The step machine ----
    private var curK = 0

    /** Ticks fully planned: the roadside is planned up to here. */
    var frontier: Int = 0
        private set

    /** The stretch being planned. */
    val planning: Int get() = curK

    private suspend fun SequenceScope<Unit>.run() {
        commitNext()
        yield(Unit)
        var k = 0
        while (true) {
            curK = k
            // At least three ahead, however long they are: what is reserved two ahead must know a
            // city behind it.
            while (stretches.last().end < stretches[k].end + spec.ahead ||
                stretches.size < k + 4) {
                commitNext()
                yield(Unit)
            }
            val s = stretches[k]
            trimAt(s.start - 600 * S)
            if (k == 0) {
                reserve(s)
                townPhase(s)
                computePlaces(s)
            }
            reserve(stretches.getOrNull(k + 1))
            stretches.getOrNull(k + 2)?.let { reserve(it) }
            townPhase(stretches[k + 1])
            computePlaces(stretches[k + 1])
            hillsPhase(s)
            rowPhase("far", s)
            rowPhase("treesFar", s)
            rowPhase("mid", s)
            rowPhase("treesMid", s)
            rowPhase("treesBetween", s)
            rowPhase("trees", s)
            yardPhase(s)
            nearPhase(s)
            skyPhase(s)
            if (k >= 1) roadPhase(stretches[k - 1])
            frontier = s.start - spec.edge
            k++
        }
    }

    private val gen: Iterator<Unit> = sequence { run() }.iterator()

    private fun dueAt(k: Int): Long {
        if (k == 0 || k >= stretches.size) return Long.MIN_VALUE
        return minOf(stretches[k].start - spec.due, stretches[k - 1].start - spec.duePrev).toLong()
    }

    private fun hardAt(k: Int): Long {
        if (k == 0 || k >= stretches.size) return Long.MIN_VALUE
        return minOf(
            stretches[k].start - spec.hard,
            stretches[k - 1].start - spec.hardPrev,
        ).toLong()
    }

    private fun retire(ticks: Int) {
        val s = stretches.getOrNull(maxOf(0, curK - 1))
        val cut = minOf(ticks, s?.start ?: 0).toLong() - spec.lookback
        if (cut <= retireAt) return
        var m = Long.MAX_VALUE
        var dropped = false
        for (id in laneIds) {
            val lane = lanes.getValue(id)
            var n = 0
            while (n < lane.size && lane[n].visOut < cut) n++
            if (n > 0) {
                lane.subList(0, n).clear()
                dropped = true
            }
            if (lane.isNotEmpty() && lane[0].visOut < m) m = lane[0].visOut.toLong()
        }
        retireAt = m
        if (dropped) lanesAt++
    }

    private var lastTicks = -1
    private var credit = 0.0

    /**
     * Plans for the road at [road] px: without a [budget], as many attempts as the road moved since
     * the last call (60 a second of road, at least one; the first call plans everything due); with
     * one, up to that many, more only when a deadline is near ([Int.MAX_VALUE]: everything due, a
     * jump). Returns the attempts made.
     */
    fun advance(road: Double, budget: Int? = null): Int {
        val ticks = Math.floor(road).toInt()
        val b: Int = budget ?: if (lastTicks < 0) {
            Int.MAX_VALUE
        } else {
            credit += (maxOf(0, ticks - lastTicks).toDouble() * spec.budgetRoad) / S
            val n = maxOf(1, Math.floor(credit).toInt())
            credit = maxOf(0.0, credit - n)
            n
        }
        lastTicks = ticks
        curRoad = ticks
        var used = 0
        while (true) {
            val k = curK
            if (ticks < dueAt(k)) break
            if (ticks < hardAt(k) && used >= b) break
            gen.next()
            used++
        }
        retire(ticks)
        return used
    }

    /**
     * The art packs that may be on screen between [road] and [seconds] later: each city's, each
     * country's and each place's that takes turns ([HomeSpec.Piece.pack]). It reads the stretches,
     * not the lanes; main thread, as the rest.
     */
    fun packsFor(road: Double, seconds: Int): Set<String> {
        val to = road + seconds.toDouble() * S
        val ahead = cdiv((spec.w - spec.cx + 400) * 1000L, 150)
        val behind = cdiv((spec.cx + 400) * 1000L, 150)
        val out = LinkedHashSet<String>()
        for (s in stretches) {
            val near = s.start - ahead <= to && s.end + behind >= road
            val city = s.city
            if (city != null) {
                if (s.artA <= to && s.artB >= road) out.add(city)
            } else if ((s.role != null || s.place != s.kind) && near) {
                out.add(s.place)
            }
            s.own?.let { if (near) out.add(it) }
        }
        return out
    }

    /** The city whose middle the ride has come to and that is still in view; `null`: none. */
    fun cityAt(road: Double): String? =
        cities.firstOrNull { road >= it.centre && road <= it.winB }?.city

    /** How many placements the lanes hold now. */
    val live: Int get() = lanes.values.sumOf { it.size }

    // ---- Types ----
    class Seg(val a: Int, var b: Int, val place: String)

    class Slot(
        val id: String,
        val open: Boolean,
        val keys: List<String>,
        val tags: List<String>,
        val place: String,
        val left2: Int,
        val w2: Int,
        val tp: Int,
        val group: Boolean = false,
        val solo: Boolean = false,
        val opening: Boolean = false,
    )

    class LinePlan(
        val at: Int,
        val start: Pair<String,
        String>,
        val end: Pair<String,
        String>,
        val a: Int,
        val c: Int,
        val train: Boolean, val trees: Array<String?>,
        val bridge: Pair<String, Int>? = null,
    )

    internal class Line(
        val kind: String,
        val n: Int,
        val lq: Long,
        val rq: Long,
        val mid: Int,
        val visIn: Int,
        val visOut: Int,
    ) {
        var id = 0
    }

    /** A committed stretch of the ride. */
    class Stretch(
        val i: Int,
        val kind: String,
        val start: Int,
        val end: Int,
        val place: String,
        val possible: List<String>,
    ) {
        val beats = ArrayList<Pair<String, Int>>()
        val features = ArrayList<Pair<String, String>>()
        var city: String? = null

        /** Which districts of the city pass, by index. */
        var visit: List<Int> = emptyList()

        /** The bag its buildings come from, where a kind of stretch has several places in turn. */
        var bag: String? = null

        /** A city's own country, when it stands in one; it comes before it and after it. */
        var own: String? = null

        /** A city's country: "lead" before it, "tail" behind it. */
        var role: String? = null
        internal var tail = 0
        internal var passage: Passage? = null
        var slots: MutableList<Slot> = ArrayList()
        var segs: List<Seg>? = null
        var chalets: List<Pair<Int, String>>? = null
        var reserved = false
        var castleBeat: Int? = null
        var viaduct: LinePlan? = null
        var train: LinePlan? = null
        var rail = false
        var skyline: Placement? = null
        var centre = 0
        var winA = 0
        var winB = 0

        /** How long its pictures are needed: longer than its window, by its ground and water. */
        internal var artA = 0
        internal var artB = 0
        var heli: Placement? = null
    }

    /** One part of a near pass: its key, its scale and its origin from the pass's origin, in q. */
    class NearPart(val key: String, val z: Int, val oq: Long)

    private companion object {
        /** The Karoo's own width, px at 1x. */
        const val KAROO_W = 480L
        fun fdiv(a: Long, b: Long): Long = Math.floorDiv(a, b)
        fun cdiv(a: Long, b: Long): Long = -Math.floorDiv(-a, b)
    }
}

/**
 * One piece the world placed: its lane and row, its key, its row's speed [n] (thousandths of the
 * road's), its scale [z] (thousandths), its middle's moment [tp] and its origin [x0q] at road 0,
 * its footprint and extent from the origin, its ground line [y2] at 2x, and when it is on screen.
 */
class Placement internal constructor(
    val lane: String,
    val row: String,
    val key: String,
    val n: Int,
    val z: Int,
    val tp: Int,
    val x0q: Long,
    val fl: Long,
    val fr: Long,
    val el: Long,
    val er: Long,
    var y2: Int,
    val variant: Int,
    var flags: String,
    val pad: Int,
) {
    var seq = -1
    var ord = 0L
    internal var ordSet = false
    var visIn = 0
    var visOut = 0
    var sub = 0
    var cls: String? = null
    internal var registered = false
    internal var noFam = false
    var line = 0
    var lift = 0.0
    internal var nogap = false
    internal var fixedY = false
    var opening = false
    var flip = false
    var drop = false
    var parts: List<HomeWorld.NearPart>? = null
    internal var dp: HomeSpec.Reach? = null
    internal var dr: LongArray? = null
    internal var drAt = -1

    /** What the frame keeps of it, made the first time it is drawn. */
    internal var draw: Any? = null
}
