package com.alex.karoo.doppio.app.core.home

/**
 * What the Home world shows at a moment: its draw list, in draw order. Each item draws the piece
 * [Item.frame] (its key, or the frame its table shows now) with its origin at ([Item.x], [Item.y])
 * in px at 1x, [Item.y] its ground line, scaled by [Item.z]; app cells (keys `app*`) are drawn with
 * their top at `y - h`. What lies flat in a city (layer `cityGround`) is bent by [Item.bend], and a
 * country's own ground (layer `land`) comes and goes with [Item.alpha]. Rotors turn about their hub
 * by [HomeSpec.RotorLaw], then the front is drawn.
 *
 * The list and its items are this frame's own and change at the next call: each placement keeps
 * its item, made the first time it is drawn; a frame only moves x and the frame keys, so drawing
 * allocates nothing once the pieces on screen have been seen. Main thread only.
 *
 * By day a piece is listed while its box is on the picture. At night its lamps light the ground
 * beside it as well, so a piece is listed from [reach] px before its box comes in until [reach] px
 * after it has gone: its light comes and goes with it, not in one frame (KE-176). In the sky no
 * light passes its piece's box, so the sky is listed as by day.
 */
class HomeFrame(private val world: HomeWorld, private val reach: Int = 0) {
    private val spec = world.spec
    private val q = spec.q
    private val w = spec.w

    /** One thing to draw. */
    class Item internal constructor(
        val layer: String,
        val key: String,
        val keyId: Int,
        var x: Double,
        var y: Double,
        val z: Double,
        val variant: Int,
        val tp: Int,
    ) {
        var flip = false
        var lift = 0.0

        /**
         * Layer `cityGround`: the ticks until its middle passes the middle of the ride. Its line d
         * px (2x) below the horizon is drawn `(n[d] - n[0]) * bend / 1000` px further right than
         * its horizon line ([HomeSpec.Land.n]).
         */
        var bend = 0.0

        /** Layer `land`: how much of it has come in, 0 to 1. */
        var alpha = 1.0

        /** The frame its table shows now; null: the piece itself. */
        var frameKey: String? = null
        var frameId = -1
        var rotors: Array<Rotor>? = null
        var front: Front? = null

        /** For a shadow: the piece it lies under. For a near pass's part: the building. */
        var shadowOf: String? = null
        var of: String? = null

        /** The piece to draw: its frame, else itself. */
        val frame: Int get() = if (frameId >= 0) frameId else keyId
    }

    /** A rotor of an item: its key, its hub (px at 1x) and its law. */
    class Rotor internal constructor(
        val key: String,
        val keyId: Int,
        var x: Double,
        val y: Double,
        val law: HomeSpec.RotorLaw,
    )

    /** What stands in front of an item's rotors, at its origin; a live front plays its frames. */
    class Front internal constructor(var key: String, var keyId: Int, var x: Double, val y: Double)

    private class RotorRec(
        val key: String,
        val keyId: Int,
        val dx: Double,
        val dy: Double,
        val law: HomeSpec.RotorLaw,
    )

    private class PartRec(
        val key: String,
        val keyId: Int,
        val d: Double,
        val z: Double,
        val anim: HomeSpec.Live?,
        val frames: Array<String>?,
        val rot: Array<RotorRec>?,
        val front: String?,
        val frontAnim: HomeSpec.Live?,
        val frontFrames: Array<String>?,
    )

    /** What never changes about a placement's drawing. */
    private class Rec(
        val z: Double,
        val y: Double,
        val anim: HomeSpec.Live?,
        var frames: Array<String>?,
        val rot: Array<RotorRec>?,
        val front: String?,
        val frontAnim: HomeSpec.Live?,
        val frontFrames: Array<String>?,
        val cloud: Int,
    ) {
        var k0: HomeSpec.Piece? = null
        var wing = false

        /** What flies by a table of its own (a balloon, a helicopter), not by the wings'. */
        var skyAnim: HomeSpec.Live? = null
        var skyY = 0.0
        var parts: Array<PartRec>? = null
        var it: Item? = null
        var shLayer: String? = null
        var shadows: List<HomeSpec.Shadow>? = null
        var shDy = 0.0
        var shItems: Array<Item>? = null
        var partItems: Array<Item>? = null
    }

    private val out = ArrayList<Item>(256)
    private var sc = arrayOfNulls<Placement>(256)
    private var scn = 0
    private var vRoad = 0.0

    /** How many placements the last [visible] looked at (a budget: at most 160). */
    var walked = 0
        private set
    private var vTsec = 0.0

    private fun id(k: String) = spec.piece[k]?.id ?: -1
    private fun slot(
        layer: String,
        key: String,
        x: Double,
        y: Double,
        z: Double,
        variant: Int,
        tp: Int,
    ) =
        Item(layer, key, id(key), x, y, z, variant, tp)

    private val ground = slot("ground", "ground", 0.0, spec.h.toDouble(), 1.0, -1, 0)
    private val rider = slot(
        "rider",
        "rider",
        spec.rider.x.toDouble(),
        (spec.rider.y + spec.rider.h).toDouble(),
        1.0,
        -1,
        0,
    )
    private val marks = spec.pieces.filter { it.app == "marks" }
    private val markItems = marks.map { m ->
        arrayOf(
            slot("marks", m.key, 0.0, m.base2d / 2, 1.0, -1, 0),
            slot("marks", m.key, 0.0, m.base2d / 2, 1.0, -1, 0),
        )
    }
    private val landItems = HashMap<String, Item>()
    private fun landItem(key: String) = landItems.getOrPut(key) {
        slot("land", key, 0.0, spec.land.horizon / 2.0, 1.0, -1, 0)
    }

    /** A country's own ground, coming in with the country and going with it. */
    private fun addLand() {
        val fade = spec.land.fade.toDouble()
        val runs = world.landRuns
        for (i in runs.indices) {
            val l = runs[i]
            val into = (vRoad - l.a) / fade + 0.5
            val outOf = l.b?.let { (it - vRoad) / fade + 0.5 } ?: 1.0
            val alpha = minOf(1.0, into, outOf)
            if (alpha <= 0) continue
            val it = landItem(l.key)
            it.alpha = alpha
            out.add(it)
        }
    }

    /** What lies flat in a city, then what stands on it behind its front houses, and its tracks. */
    private fun addCityGround() {
        scn = 0
        val flat = world.lanes.getValue("cityGround")
        for (i in flat.indices) {
            val p = flat[i]
            val wide = longer(p.n)
            if (p.visIn - wide <= vRoad && p.visOut + wide >= vRoad) keep(p)
        }
        sortSc(::byOrd)
        for (i in 0 until scn) {
            val p = sc[i]!!
            val it = pItem(p, "cityGround")
            it.bend = (p.x0q - spec.cx.toLong() * q).toDouble() / (4L * p.n) - vRoad
            out.add(it)
        }
        addCityOn(0)
        pLane("cityTrack", "cityTrack", false)
    }

    /** What stands on a city's ground: [sub] 0 behind its front houses, 1 before them. */
    private fun addCityOn(sub: Int) {
        scn = 0
        liveN("cityOn")
        sortSc(::byFoot)
        for (i in 0 until scn) {
            val p = sc[i]!!
            if (p.sub == sub) out.add(pItem(p, "cityOn"))
        }
    }

    private val framesCache = HashMap<String, Array<String>>()
    private val frameIds = HashMap<String, Int>()

    private fun framesOf(key: String, n: Int): Array<String> =
        framesCache.getOrPut("$key#$n") {
            Array(n) { "$key@$it" }.also { a -> for (f in a) frameIds[f] = id(f) }
        }

    private fun liveFrames(key: String, a: HomeSpec.Live) = framesOf(
        key,
        (a.seq.maxOrNull() ?: 0) + 1,
    )

    private fun liveFrame(a: HomeSpec.Live, frames: Array<String>): String? {
        val f = a.seq[(Math.floor(vTsec * a.hz).toLong() % a.seq.size).toInt()]
        return if (f != 0) frames[f] else null
    }

    private fun rotorsAt(key: String, z: Double): Array<RotorRec>? {
        val rot = spec.rotors[key] ?: return null
        return rot.map { (rk, n) ->
            val r = spec.piece.getValue(rk)
            val law = spec.rotorLaw.getValue("$key|$rk|$n")
            RotorRec(rk, r.id, (r.rel!!.first / 2) * z, (r.rel.second / 2) * z, law)
        }.toTypedArray()
    }

    private fun frontAnimOf(f: String?) = f?.let { spec.live[it] }

    private fun recOf(p: Placement): Rec {
        (p.draw as Rec?)?.let { return it }
        val key = p.key
        val z = p.z / 1000.0
        val y = p.y2 / 2.0 - p.lift
        val anim = spec.live[key]
        val front = spec.front[key]
        val fa = frontAnimOf(front)
        val d = Rec(
            z, y, anim, anim?.let { liveFrames(key, it) }, rotorsAt(key, z), front, fa,
            if (fa != null) liveFrames(front!!, fa) else null,
            if ("cloud" in (spec.cls[key] ?: emptyList())) 1 else 0,
        )
        if (p.lane == "sky") {
            val k0 = spec.piece.getValue("$key@0")
            d.k0 = k0
            d.wing = spec.piece.containsKey("$key@2")
            val own = spec.live["$key@0"]
            d.skyAnim = own
            d.frames = when {
                own != null -> liveFrames(key, own)
                d.wing -> framesOf(key, (spec.wingSeq.maxOrNull() ?: 0) + 1)
                else -> framesOf(key, 1)
            }
            d.skyY = p.y2 / 2.0 + (k0.oy2 / 2) * z
        }
        p.parts?.let { parts ->
            d.parts = parts.map { part ->
                val a = spec.live[part.key]
                val pz = part.z / 1000.0
                val pf = spec.front[part.key]
                val pfa = frontAnimOf(pf)
                PartRec(
                    part.key, id(part.key), part.oq.toDouble() / q, pz, a,
                    a?.let { liveFrames(part.key, it) }, rotorsAt(part.key, pz),
                    pf, pfa, if (pfa != null) liveFrames(pf!!, pfa) else null,
                )
            }.toTypedArray()
        }
        p.draw = d
        return d
    }

    private fun dress(it: Item, rot: Array<RotorRec>?, front: String?) {
        if (rot != null) {
            it.rotors = Array(rot.size) { i ->
                Rotor(rot[i].key, rot[i].keyId, 0.0, it.y + rot[i].dy, rot[i].law)
            }
        }
        if (front != null) it.front = Front(front, id(front), it.x, it.y)
    }

    private fun move(
        it: Item,
        rot: Array<RotorRec>?,
        front: String?,
        frontAnim: HomeSpec.Live?,
        frontFrames: Array<String>?,
    ) {
        if (rot != null) {
            val rs = it.rotors!!
            for (i in rot.indices) rs[i].x = it.x + rot[i].dx
        }
        if (front != null) {
            val f = it.front!!
            f.x = it.x
            if (frontAnim != null) {
                val k = liveFrame(frontAnim, frontFrames!!) ?: front
                if (k != f.key) {
                    f.key = k
                    f.keyId = frameIds[k] ?: id(k)
                }
            }
        }
    }

    private fun setFrame(it: Item, k: String?) {
        if (k == it.frameKey) return
        it.frameKey = k
        it.frameId = if (k == null) -1 else frameIds[k] ?: id(k)
    }

    private fun xOf(p: Placement): Double = (p.x0q - 4 * p.n * vRoad) / q

    private fun pItem(p: Placement, layer: String): Item {
        val d = recOf(p)
        val x = xOf(p)
        var it = d.it
        if (it == null) {
            it = slot(layer, p.key, x, d.y, d.z, p.variant, p.tp)
            it.lift = p.lift
            dress(it, d.rot, d.front)
            d.it = it
        }
        it.x = x
        if (d.anim != null) setFrame(it, liveFrame(d.anim, d.frames!!))
        move(it, d.rot, d.front, d.frontAnim, d.frontFrames)
        return it
    }

    private fun pShadows(p: Placement, it: Item, layer: String) {
        val d = p.draw as Rec
        if (d.shadows == null || d.shLayer != layer) {
            val drop = if (layer == "trees") 2 * spec.todayDrop else 0
            val dy = (p.y2 - spec.piece.getValue(p.key).base2 - drop) / 2.0
            val sh = spec.shadows[p.key] ?: emptyList()
            d.shadows = sh
            d.shDy = dy
            d.shLayer = layer
            d.shItems = Array(sh.size) { i ->
                slot(
                    layer,
                    sh[i].key,
                    0.0,
                    sh[i].fy + dy,
                    1.0,
                    -1,
                    p.tp,
                ).also { s2 -> s2.shadowOf = p.key }
            }
        }
        val sh = d.shadows!!
        val items = d.shItems!!
        for (i in sh.indices) {
            items[i].x = it.x + sh[i].dx
            out.add(items[i])
        }
    }

    /** Adds the pieces of lane [laneId] on screen at the frame's road, or [reach] px beside it. */
    private fun liveN(laneId: String) {
        val arr = world.lanes.getValue(laneId)
        val sp = world.span.getValue(laneId)
        val road = vRoad
        val beside = if (laneId == "sky") 0 else reach
        val wide = if (beside == 0) 0 else longer(slowest(arr))
        var lo = 0
        var hi = arr.size
        val from = road - sp.after - 1 - wide
        while (lo < hi) {
            val m = (lo + hi) ushr 1
            if (arr[m].tp < from) lo = m + 1 else hi = m
        }
        val to = road + sp.before + 1 + wide
        for (i in lo until arr.size) {
            val p = arr[i]
            walked++
            if (p.tp > to) break
            val x = xOf(p)
            val left = x + p.el.toDouble() / q - beside
            val right = x + p.er.toDouble() / q + beside
            if (left < w && right > 0) keep(p)
        }
    }

    /**
     * How many px of road what goes by at [n] thousandths of the road's speed is listed longer on
     * either side, for its light: [reach] in px of the picture.
     */
    private fun longer(n: Int) = if (reach == 0) 0 else reach * q / (4 * n) + 1

    /** A lane has one speed, but what stands on a city's ground goes by as fast as it is near. */
    private fun slowest(arr: List<Placement>): Int {
        var n = 1000
        for (i in arr.indices) if (arr[i].n < n) n = arr[i].n
        return n
    }

    private fun keep(p: Placement) {
        if (scn == sc.size) sc = sc.copyOf(scn * 2)
        sc[scn++] = p
    }

    private fun byOrd(a: Placement, b: Placement): Int =
        if (a.sub != b.sub) a.sub.compareTo(b.sub) else if (a.ord != b.ord) a.ord
            .compareTo(b.ord) else a.seq.compareTo(b.seq)

    private fun byFoot(a: Placement, b: Placement): Int =
        if (a.y2 != b.y2) a.y2.compareTo(b.y2) else if (a.ord != b.ord) a.ord
            .compareTo(b.ord) else a.seq.compareTo(b.seq)

    private fun bySky(a: Placement, b: Placement): Int {
        val ca = (a.draw as Rec).cloud
        val cb = (b.draw as Rec).cloud
        return if (ca != cb) cb.compareTo(ca) else byOrd(a, b)
    }

    private inline fun sortSc(cmp: (Placement, Placement) -> Int) {
        for (i in 1 until scn) {
            val v = sc[i]!!
            var j = i - 1
            while (j >= 0 && cmp(sc[j]!!, v) > 0) {
                sc[j + 1] = sc[j]
                j--
            }
            sc[j + 1] = v
        }
    }

    private fun pLane(laneId: String, layer: String, foot: Boolean) {
        scn = 0
        liveN(laneId)
        if (foot) sortSc(::byFoot) else sortSc(::byOrd)
        for (i in 0 until scn) out.add(pItem(sc[i]!!, layer))
    }

    /**
     * The draw list at [road] px (as far as the world is planned: advance it to this road first).
     */
    fun visible(road: Double): List<Item> {
        out.clear()
        walked = 0
        vRoad = road
        vTsec = road / world.S
        out.add(ground)
        addLand()
        addCityGround()
        scn = 0
        liveN("hills1")
        liveN("hills2")
        liveN("hills3")
        sortSc(::byOrd)
        for (i in 0 until scn) out.add(pItem(sc[i]!!, "hills"))
        pLane("cityMid", "cityMid", false)
        // The front houses stand nearer than the edge.
        pLane("cityEdge", "cityEdge", false)
        pLane("cityFront", "cityFront", false)
        addCityOn(1)
        scn = 0
        liveN("far")
        sortSc(::byOrd)
        for (i in 0 until scn) {
            val p = sc[i]!!
            val it = pItem(p, "far")
            if (spec.piece.getValue(p.key).app != null) pShadows(p, it, "far")
            out.add(it)
        }
        pLane("treesFar", "treesFar", true)
        pLane("mid", "mid", false)
        pLane("treesMid", "treesMid", true)
        pLane("treesBetween", "treesBetween", true)
        scn = 0
        liveN("sky")
        for (i in 0 until scn) recOf(sc[i]!!)
        sortSc(::bySky)
        for (i in 0 until scn) {
            val p = sc[i]!!
            val it = pItem(p, "sky")
            val d = p.draw as Rec
            val z = d.z
            val k0 = d.k0!!
            val ws = spec.wingSeq
            val own = d.skyAnim
            val beat = when {
                own != null -> own.seq[(Math.floor(vTsec * own.hz).toLong() % own.seq.size).toInt()]
                d.wing -> ws[(Math.floor(vTsec * 8).toLong() % ws.size).toInt()]
                else -> 0
            }
            setFrame(it, d.frames!![beat])
            it.y = d.skyY
            if (p.flip) {
                it.flip = true
                it.x = 2 * (it.x - (k0.ox2 / 2.0) * z + (k0.w2 / 4.0) * z) - it.x
            }
            out.add(it)
        }
        scn = 0
        liveN("trees")
        sortSc(::byFoot)
        for (i in 0 until scn) {
            val p = sc[i]!!
            val it = pItem(p, "trees")
            if (p.drop) pShadows(p, it, "trees")
            out.add(it)
        }
        scn = 0
        liveN("yard")
        sortSc(::byFoot)
        for (i in 0 until scn) {
            val p = sc[i]!!
            val it = pItem(p, "yard")
            if (spec.piece.getValue(p.key).app != null && !p.opening) pShadows(p, it, "yard")
            out.add(it)
        }
        pLane("town", "town", false)
        scn = 0
        liveN("near")
        sortSc(::byOrd)
        for (i in 0 until scn) {
            val p = sc[i]!!
            val d = recOf(p)
            val x = xOf(p)
            val parts = d.parts!!
            val items = d.partItems ?: Array(parts.size) { j ->
                val pt = parts[j]
                slot("near", pt.key, 0.0, p.y2 / 2.0, pt.z, p.variant, p.tp).also { s2 ->
                    s2.of = p.key
                    dress(s2, pt.rot, pt.front)
                }
            }.also { d.partItems = it }
            for (j in parts.indices) {
                val s2 = items[j]
                val pt = parts[j]
                s2.x = x + pt.d
                if (pt.anim != null) setFrame(s2, liveFrame(pt.anim, pt.frames!!))
                move(s2, pt.rot, pt.front, pt.frontAnim, pt.frontFrames)
                out.add(s2)
            }
        }
        val t = spec.marksT
        for (i in marks.indices) {
            val m = marks[i]
            val mw = m.w2 / 2.0
            val x = m.x1 - road - Math.floor((m.x1 - road) / t) * t
            val two = markItems[i]
            if (x < w) {
                two[0].x = x
                out.add(two[0])
            }
            if (x + mw > t) {
                two[1].x = x - t
                out.add(two[1])
            }
        }
        pLane("posts", "road", false)
        pLane("signs", "road", false)
        out.add(rider)
        return out
    }

    companion object {
        /**
         * A rotor's angle in radians at [seconds] into the ride: a turning rotor's
         * `rate * t + phase`, a swinging sign's `amp * sin(rate * t + phase)`. Every period divides
         * 36 s, so a renderer may pass `seconds mod 36` and a ride of hours does not jitter.
         */
        fun angle(law: HomeSpec.RotorLaw, seconds: Double): Double =
            if (law.amp != 0.0) law.amp * Math.sin(
                law.angleRate * seconds + law.phase,
            ) else law.angleRate * seconds + law.phase
    }
}
