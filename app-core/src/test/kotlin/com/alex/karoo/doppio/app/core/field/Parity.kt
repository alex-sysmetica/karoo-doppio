package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.field.layout.BaselineLayout
import com.alex.karoo.doppio.app.core.field.layout.EmptyLayout
import com.alex.karoo.doppio.app.core.field.layout.FieldLayout
import com.alex.karoo.doppio.app.core.field.layout.GearLadder
import com.alex.karoo.doppio.app.core.field.layout.HeaderLayout
import com.alex.karoo.doppio.app.core.field.layout.SingleLayout
import com.alex.karoo.doppio.app.core.field.layout.WindDial
import kotlin.math.abs
import org.junit.Assert.fail
import org.junit.Assume

/** Whose cases they are: one group per layout object. */
internal enum class Group {
    EMPTY,
    BASELINE,
    SINGLE,
    HEADER,
    WIND_DIAL,
    GEAR_LADDER,
    ZONE_CHIP,
    ;

    companion object {
        /** The group of [spec], by the layout object the engine routes it to. */
        fun of(engine: FieldEngine, spec: FieldSpec): Group =
            when (val layout: FieldLayout = engine.layoutFor(spec)) {
                EmptyLayout -> EMPTY
                BaselineLayout -> BASELINE
                SingleLayout -> SINGLE
                HeaderLayout -> HEADER
                WindDial -> WIND_DIAL
                GearLadder -> GEAR_LADDER
                else -> error("no group for $layout")
            }
    }
}

/**
 * A recorded example field with an extra under a Header style. The example fields with an extra
 * stay a Baseline pair in every style, so the recorded Header drawing has no plan: the parity
 * tests of the plans and the fits leave these cases out. The invariants hold for them all the
 * same.
 */
internal val FixtureCase.extraInHeader: Boolean
    get() = env.extra != null && style.layout == Layout.HEADER

/**
 * Header under Main size Same for all. Header has no Same for all: the engine plans such a field
 * at Per field, so the recorded output, made at the Same size, is not its plan. The tests that
 * compare the recorded output leave these cases out before they look for a group, and count
 * them. The invariants hold for them all the same.
 */
internal val FieldStyle.sameInHeader: Boolean
    get() = layout == Layout.HEADER && mainSize == MainSize.SAME

/** A recorded case of Header under Main size Same for all: see [FieldStyle.sameInHeader]. */
internal val FixtureCase.sameInHeader: Boolean
    get() = style.sameInHeader

/**
 * Header recorded with a second value on the left: Secondary side Left, or Long names Wrap,
 * where the mock set it beside its icon. Header has no left since KE-114: the engine sets the
 * second value on the right in every style, so where `HeaderLayout` draws it the recorded output
 * is not its plan, and a measure of the right side may be missing from the recorded metrics. The
 * tests that compare the recorded output leave out such cases of [Group.HEADER], after
 * [sameInHeader], and count them.
 */
internal val FixtureCase.leftInHeader: Boolean
    get() = style.layout == Layout.HEADER &&
        (content as? FieldContent.Values)?.second != null &&
        (recordedSide == "left" || style.longNames == LongNames.WRAP)

/**
 * A Baseline pair whose second value has no number. The mock dropped it and gave the main its
 * room; the engine draws "--" and its icon there (KE-120), so the recorded output is not its
 * plan, and a measure may be missing from the recorded metrics. The tests that compare the
 * recorded output leave these cases of [Group.BASELINE] out and count them; [HoldLookTest] has
 * the look.
 */
internal val FixtureCase.dashedInBaseline: Boolean
    get() = style.layout == Layout.BASELINE &&
        (content as? FieldContent.Values)?.second.let { it is Second.Missing || it is Second.Held }

/**
 * A pair whose main shows words, where the mock dropped the second value with its icon: in
 * Baseline always, in Header without a number. The engine keeps both (KE-122), so the recorded
 * output is not its plan, and a measure may be missing from the recorded metrics. The tests that
 * compare the recorded output leave these cases out after [sameInHeader] and count them;
 * [WordsPairTest] has the look.
 */
internal val FixtureCase.wordsKeepSecond: Boolean
    get() {
        val values = content as? FieldContent.Values ?: return false
        val second = values.second ?: return false
        val dropped = second is Second.Missing || second is Second.Held
        return values.main is MainText.Words && (style.layout == Layout.BASELINE || dropped)
    }

/** What a test counts beside its groups' cases. */
internal enum class Counted {
    /** Left out: Header under Main size Same for all ([sameInHeader]). */
    SAME_IN_HEADER,

    /** Left out: Header recorded with its second value on the left ([leftInHeader]). */
    LEFT_IN_HEADER,

    /** Left out: a pair whose words keep the second value the mock dropped ([wordsKeepSecond]). */
    WORDS_KEEP_SECOND,

    /** Left out: a Baseline pair whose second value has no number ([dashedInBaseline]). */
    DASHED_IN_BASELINE,

    /** Run, under a Header style. */
    HEADER_RUN,

    /** Run, under a Baseline style. */
    BASELINE_RUN,
}

/**
 * The outcome of one fixture file's cases, per [Group]. A file is read once for a test class, and
 * each test of the class [check]s one group.
 *
 * A case whose layout object still throws [NotImplementedError] (a stub) is skipped, not failed.
 * Under `doppio.strictGen` it fails. Any other exception is a failed case.
 */
internal class Parity(private val test: String) {
    private class Tally {
        var passed = 0
        var skipped = 0
        var failed = 0
        val shown = mutableListOf<String>()
    }

    private val tallies = sortedMapOf<Group, Tally>()
    private val counts = sortedMapOf<Counted, Int>()

    /** The groups that had a case. */
    val groups: Set<Group> get() = tallies.keys

    /**
     * Counts one case as [what], apart from the groups. A case left out goes here, never to a
     * group's skips: one skip skips the whole group ([check]).
     */
    fun count(what: Counted) {
        counts[what] = counted(what) + 1
    }

    /** Counts a case that runs, by the layout of its [style]. */
    fun ran(style: FieldStyle) {
        count(if (style.layout == Layout.HEADER) Counted.HEADER_RUN else Counted.BASELINE_RUN)
    }

    /** How many cases were counted as [what]. */
    fun counted(what: Counted): Int = counts[what] ?: 0

    /** Runs one case. [diffs] gives a line per difference, none for a case that holds. */
    fun case(group: Group, id: String, diffs: () -> List<String>) {
        val tally = tallies.getOrPut(group) { Tally() }
        val found = try {
            diffs()
        } catch (_: NotImplementedError) {
            tally.skipped++
            return
        } catch (e: Exception) {
            val at = e.stackTrace.firstOrNull { "app.core.field" in it.className }
            listOf("threw $e at $at")
        }
        if (found.isEmpty()) {
            tally.passed++
            return
        }
        tally.failed++
        if (tally.shown.size < SHOWN) tally.shown += "$id\n    " + found.joinToString("\n    ")
    }

    /**
     * The verdict on [group]: fails with the first differences, skips when a case was a stub's. One
     * is enough: a layout object that leaves a part to do must not look done beside the cases that
     * passed. It prints the group's counts, so a report can quote them.
     */
    fun check(group: Group) {
        val tally = tallies[group] ?: return fail("$test: no case of $group in the fixtures")
        val counts = "$test $group: ${tally.passed} passed, ${tally.skipped} skipped (stub), " +
            "${tally.failed} failed"
        println(counts)
        if (tally.failed > 0) {
            val more = tally.failed - tally.shown.size
            val rest = if (more > 0) "\n  and $more more" else ""
            fail("$counts\n  " + tally.shown.joinToString("\n  ") + rest)
        }
        if (tally.skipped > 0) {
            if (FieldFixtures.strict) fail("$counts. A stub is left under doppio.strictGen")
            Assume.assumeTrue(counts, false)
        }
    }

    private companion object {
        /** How many failed cases a message shows. */
        const val SHOWN = 12
    }
}

/** Compares two values field by field and collects a line per difference. */
internal class Diff {
    val lines = mutableListOf<String>()

    /** Sizes, texts, counts and roles are equal. */
    fun same(what: String, expected: Any?, actual: Any?) {
        if (expected != actual) lines += "$what: expected $expected, was $actual"
    }

    /** A coordinate is equal within [PX]. */
    fun near(what: String, expected: Double?, actual: Double?) {
        val equal = if (expected == null || actual == null) expected == actual
        else abs(expected - actual) <= PX
        if (!equal) lines += "$what: expected $expected, was $actual"
    }

    /** Two display lists, op by op. */
    fun ops(expected: List<DrawOp>, actual: List<DrawOp>) {
        same("count of ops", expected.size, actual.size)
        expected.zip(actual).forEachIndexed { i, (e, a) -> op("ops[$i]", e, a) }
        if (expected.size > actual.size) lines += "missing: ${expected.drop(actual.size)}"
        if (expected.size < actual.size) lines += "too many: ${actual.drop(expected.size)}"
    }

    private fun op(at: String, e: DrawOp, a: DrawOp) {
        val before = lines.size
        when {
            e is DrawOp.Glyph && a is DrawOp.Glyph -> {
                same("$at.ch", e.ch, a.ch)
                near("$at.x", e.x, a.x)
                near("$at.baseline", e.baseline, a.baseline)
                same("$at.size", e.size, a.size)
                near("$at.scaleY", e.scaleY, a.scaleY)
                same("$at.role", e.role, a.role)
                same("$at.face", e.face, a.face)
                near("$at.stroke", e.stroke, a.stroke)
            }
            e is DrawOp.Line && a is DrawOp.Line -> {
                same("$at.text", e.text, a.text)
                near("$at.x", e.x, a.x)
                near("$at.baseline", e.baseline, a.baseline)
                same("$at.size", e.size, a.size)
                same("$at.face", e.face, a.face)
                near("$at.outline", e.outline, a.outline)
                same("$at.role", e.role, a.role)
            }
            e is DrawOp.Box && a is DrawOp.Box -> {
                near("$at.l", e.l, a.l)
                near("$at.t", e.t, a.t)
                near("$at.r", e.r, a.r)
                near("$at.b", e.b, a.b)
                near("$at.radius", e.radius, a.radius)
                same("$at.alpha", e.alpha, a.alpha)
                same("$at.role", e.role, a.role)
            }
            e is DrawOp.Icon && a is DrawOp.Icon -> {
                same("$at.id", e.id, a.id)
                near("$at.x", e.x, a.x)
                near("$at.y", e.y, a.y)
                same("$at.box", e.box, a.box)
                same("$at.role", e.role, a.role)
            }
            e is DrawOp.Poly && a is DrawOp.Poly -> {
                points("$at.pts", e.pts, a.pts)
                same("$at.role", e.role, a.role)
            }
            e is DrawOp.Arc && a is DrawOp.Arc -> {
                near("$at.cx", e.cx, a.cx)
                near("$at.cy", e.cy, a.cy)
                near("$at.r", e.r, a.r)
                near("$at.startDeg", e.startDeg, a.startDeg)
                near("$at.sweepDeg", e.sweepDeg, a.sweepDeg)
                near("$at.width", e.width, a.width)
                same("$at.role", e.role, a.role)
            }
            e is DrawOp.Stroke && a is DrawOp.Stroke -> {
                points("$at.pts", e.pts, a.pts)
                near("$at.width", e.width, a.width)
                same("$at.round", e.round, a.round)
                same("$at.role", e.role, a.role)
            }
            else -> lines += "$at: expected $e, was $a"
        }
        if (lines.size > before) lines += "  $at expected $e"
    }

    private fun points(at: String, e: List<Double>, a: List<Double>) {
        same("$at.size", e.size, a.size)
        e.zip(a).forEachIndexed { i, (x, y) -> near("$at[$i]", x, y) }
    }

    companion object {
        /** How close a coordinate must come to the recorded one, in px. */
        const val PX = 0.001
    }
}
