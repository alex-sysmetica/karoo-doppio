package com.alex.karoo.doppio.app.ride

// The ride side's device unknowns as data. Each default is what is built until the device
// check that settles it has run; an answer changes one default here. This file is the one home
// of these numbers and choices: no other file holds a copy.

/**
 * The ride policies: one instance in the graph, read-only. Plain data, so a test passes another
 * instance.
 *
 * [standInAfterMs]: a ride field that is on screen this long, in ms, with no frame shows its
 * stand-in. Four first frames in five are there sooner, with no other picture before them.
 * [firstWaitMs]: a Blend that is new on its field waits this long for its numbers, in ms, before
 * it is drawn without them. On the Karoo they come 0.06 s after the view as a rule, and within
 * 0.24 s: a first frame that does not wait shows `--` until the pacing lets the next one out.
 * [drawWhenPageUnknown]: a view draws while the active page is not known. [maxSendFailures]:
 * that many failed sends in a row end the session.
 * [viewsApartMs]: the views of all pages start closer together than this, in ms: thirty take
 * 0.4 s. [pagesStartMs]: the views of the pages start within this after the Karoo tells the page:
 * the first ones after 0.3 s. [drawerAfterMs]: how long a later view of a field that started then
 * waits before it counts as one of a drawer. The views of a ride the rider has left run on for
 * 2.5 s. [lapStartMs]: a view of a drawer that starts within this after a lap is in the drawer of
 * the lap, unless that one is open already (KE-230).
 */
data class RidePolicies(
    val pacing: Pacing = Pacing(
        minGapMs = 920, idleMs = 5_300, secondLagMs = 800,
        pairMs = 70, pairMisses = 3, beatMs = 900, idleStepMs = 4_000,
    ),
    val standInAfterMs: Long = 100,
    val firstWaitMs: Long = 250,
    val shortRow: ShortRow = ShortRow.SPLIT_FIT_END,
    val ownStream: OwnStream = OwnStream.STREAMING_EMPTY,
    val preview: Preview = Preview.STILL,
    val drawWhenPageUnknown: Boolean = true,
    val maxSendFailures: Int = 5,
    val clock24h: Clock24h = Clock24h.SYSTEM,
    val viewsApartMs: Long = 1_500,
    val pagesStartMs: Long = 2_000,
    val drawerAfterMs: Long = 3_000,
    val lapStartMs: Long = 3_000,
)

/**
 * The send rhythm's numbers, in ms. [minGapMs]: never two sends closer than this.
 * [idleMs]: resend while visible, to repair a dropped frame. It holds back what comes within
 * [minGapMs] after it. So where numbers come, it goes right after one of them, once [idleStepMs]
 * have passed. [secondLagMs]: a change of the second value alone
 * waits for the next main frame, at most this long. It stays well under a second: at a whole one
 * the next second of a running time overtakes the one that waits.
 *
 * The next three bring a number and its average or its zone into one frame. [pairMs]: how long
 * one waits for the other. An average comes 10 to 50 ms after its number, a zone up to 65 ms.
 * [pairMisses]: that many main numbers in a row may come without the second one before
 * they stop waiting for it. [beatMs]: the numbers of one sensor are never closer than this.
 */
data class Pacing(
    val minGapMs: Long,
    val idleMs: Long,
    val secondLagMs: Long,
    val pairMs: Long,
    val pairMisses: Int,
    val beatMs: Long,
    val idleStepMs: Long,
)

/**
 * What a frame does in a row that got lower than the frame. [SPLIT_FIT_END]: the header stays as
 * it is, and what is under it gets smaller. [DRAW_SHORT]: while navigating, every frame is drawn
 * for 0.87 × the height in the first place. That one is not built: nothing reads this policy yet.
 */
enum class ShortRow { SPLIT_FIT_END, DRAW_SHORT }

/**
 * What a Blend's own data stream emits. [STREAMING_EMPTY]: always streaming, with an empty data
 * point. [NONE]: no stream. [NOT_AVAILABLE]: not available.
 */
enum class OwnStream { STREAMING_EMPTY, NONE, NOT_AVAILABLE }

/**
 * What a view in the Karoo's page editor or its list of fields gets. [STILL]: a still frame of
 * the samples, drawn again when the field's look changes (a colour picked in Doppio meanwhile),
 * until the Karoo stops the view as the page closes. [LOOP]: the normal loop.
 */
enum class Preview { STILL, LOOP }

/**
 * How a clock value is drawn. [SYSTEM]: by the Karoo's 12/24 h setting. [ALWAYS]: in 24 h
 * always. [on] gives the one Boolean the field and the app see.
 */
enum class Clock24h {
    SYSTEM,
    ALWAYS,
    ;

    fun on(locale: LocaleSource): Boolean = this == ALWAYS || locale.clock24h()
}
