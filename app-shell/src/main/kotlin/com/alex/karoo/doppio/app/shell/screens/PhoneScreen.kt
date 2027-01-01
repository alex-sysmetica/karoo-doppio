package com.alex.karoo.doppio.app.shell.screens

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.StringId
import com.alex.karoo.doppio.app.shell.BuildCtx
import com.alex.karoo.doppio.app.shell.CodeSteps
import com.alex.karoo.doppio.app.shell.LinkMotion
import com.alex.karoo.doppio.app.shell.PhoneAsks
import com.alex.karoo.doppio.app.shell.PhoneLinks
import com.alex.karoo.doppio.app.shell.PhoneRefusal
import com.alex.karoo.doppio.app.shell.PhoneState
import com.alex.karoo.doppio.app.shell.PhoneStep
import com.alex.karoo.doppio.app.shell.blocks.PageButton
import com.alex.karoo.doppio.app.shell.blocks.buttonLinks
import com.alex.karoo.doppio.ui.ElementId
import com.alex.karoo.doppio.ui.MarkId
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.Outcome
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.PillSide
import com.alex.karoo.doppio.ui.PillTone
import com.alex.karoo.doppio.ui.PillWord
import com.alex.karoo.doppio.ui.Qr
import com.alex.karoo.doppio.ui.Screen
import com.alex.karoo.doppio.ui.ScreenFrame
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextStyle
import com.alex.karoo.doppio.ui.blocks.menuPage
import com.alex.karoo.doppio.ui.kit.Column
import com.alex.karoo.doppio.ui.kit.Dims
import com.alex.karoo.doppio.ui.kit.Heights
import com.alex.karoo.doppio.ui.kit.Lines
import com.alex.karoo.doppio.ui.kit.QrCode
import com.alex.karoo.doppio.ui.kit.Speak

/**
 * The screen `phone`, On your phone (KE-238): the QR code of `Route.link`, whatever it is for, on
 * the server that runs on the Karoo while this page is open.
 *
 * On a Wi-Fi it is one code under a head in the rider's colour, with a button under it that goes
 * over to the Karoo's own Wi-Fi, for a phone that is on another one. On the Karoo's own there are
 * two, numbered in the rider's colour: the first joins the Wi-Fi, and once a phone has, the second
 * opens the link. A button turns to the other one, so a second phone can join too. Where a code
 * cannot come yet, the page says what is missing, and the code comes as soon as it is there
 * ([PhoneState]).
 *
 * Once a phone has the page, the code makes way for a picture of the two at work. Leaving would now
 * cut the phone off, so ◀ is a plug in the rider's colour, and asks first ([PhoneStep.ASK]). When
 * the Wi-Fi goes, the page says so and waits for it; when the phone falls silent, it says that.
 */
object PhoneScreen : Screen<BuildCtx> {
    override fun build(ctx: BuildCtx): ScreenFrame<BuildCtx> {
        val phone = ctx.env.phone
        val step = (phone as? PhoneState.Up)?.step
        val met = phone is PhoneState.Up && phone.met && (phone.join == null || phone.joined)
        val frame = menuPage(
            ctx,
            ctx.texts.upper(ctx.t[StringIds.PHONE_TITLE]),
            Dims.TEXT_TOP,
            onBack = when (step) {
                PhoneStep.LINKED -> turnTo(PhoneStep.ASK)
                PhoneStep.ASK -> turnTo(PhoneStep.LINKED)
                // From a code for a second phone the way back is to the first one.
                PhoneStep.SCAN, PhoneStep.JOIN -> if (met) turnTo(PhoneStep.LINKED) else null
                null -> null
            },
        ) {
            when (phone) {
                is PhoneState.Up -> up(ctx, phone)
                PhoneState.Looking -> {
                    add(plain(ctx, StringIds.PHONE_LOOKING), 2 * GAP)
                    button(ctx, "own", StringIds.PHONE_OWN) { it.ownWifi() }
                }
                PhoneState.Dropped -> {
                    add(text(ctx, "head", StringIds.PHONE_DROPPED, TextStyle.H2), GAP)
                    add(text(ctx, "note", StringIds.PHONE_DROPPED_NOTE, TextStyle.BODY), 2 * GAP)
                    button(ctx, "own", StringIds.PHONE_OWN) { it.ownWifi() }
                }
                PhoneState.Making -> add(plain(ctx, StringIds.PHONE_MAKING))
                is PhoneState.NeedsOk -> {
                    val body = if (phone.no == null) StringIds.PHONE_OK_BODY else StringIds.PHONE_NO
                    val asks = phone.no != PhoneRefusal.FOR_GOOD
                    val word = if (asks) StringIds.PHONE_OK else StringIds.PHONE_SETTINGS
                    add(plain(ctx, body), 2 * GAP)
                    button(ctx, "ok", word, accent = true) { it.allow() }
                }
                PhoneState.LocationOff -> {
                    add(plain(ctx, StringIds.PHONE_LOCATION_BODY), 2 * GAP)
                    button(ctx, "location", StringIds.PHONE_LOCATION, accent = true) {
                        it.openLocation()
                    }
                }
                PhoneState.WifiOff -> add(plain(ctx, StringIds.PHONE_WIFI_OFF))
                PhoneState.Failed -> {
                    add(plain(ctx, StringIds.PHONE_FAILED), 2 * GAP)
                    button(ctx, "own", StringIds.PHONE_TRY) { it.ownWifi() }
                }
                PhoneState.Ended -> {
                    add(text(ctx, "head", StringIds.PHONE_ENDED, TextStyle.H2), GAP)
                    add(text(ctx, "note", StringIds.PHONE_ENDED_NOTE, TextStyle.BODY), 2 * GAP)
                    button(ctx, "again", StringIds.PHONE_AGAIN) { it.again() }
                }
            }
        }
        return if (step == PhoneStep.LINKED) frame.copy(elements = unplugged(ctx, frame)) else frame
    }

    private fun Column<BuildCtx>.up(ctx: BuildCtx, phone: PhoneState.Up) = when (phone.step) {
        PhoneStep.JOIN -> {
            val note = text(ctx, "note", StringIds.PHONE_JOIN_NOTE, TextStyle.SMALL)
            numbered(ctx, 1, StringIds.PHONE_JOIN)
            code(ctx, phone.join.orEmpty(), note)
            if (phone.joined) {
                turn(ctx, "code2", StringIds.PHONE_CODE_2, MarkIds.NEXT, PhoneStep.SCAN)
            }
            Unit
        }
        PhoneStep.SCAN -> {
            val link = phone.base + (ctx.route.link ?: PhoneLinks.SHOTS)
            if (phone.join == null) {
                val id = if (phone.ownFailed) StringIds.PHONE_OWN_FAILED else StringIds.PHONE_NOTE
                // Where the two numbered codes have theirs: the code stays when the rider goes over.
                y = STEPS_Y + STEPS_H + STEPS_GAP
                add(text(ctx, "body", StringIds.PHONE_BODY, TextStyle.H2).copy(accent = true))
                code(ctx, link, text(ctx, "note", id, TextStyle.SMALL))
                button(ctx, "own", StringIds.PHONE_OWN) { it.ownWifi() }
            } else {
                numbered(ctx, 2, StringIds.PHONE_OPEN_OWN)
                code(ctx, link, text(ctx, "note", StringIds.PHONE_OPEN_NOTE, TextStyle.SMALL))
                turn(ctx, "code1", StringIds.PHONE_CODE_1, MarkIds.BACK, PhoneStep.JOIN)
            }
        }
        PhoneStep.LINKED -> {
            val quiet = phone.quiet
            val head = if (quiet) StringIds.PHONE_QUIET else StringIds.PHONE_LINKED
            val note = if (quiet) StringIds.PHONE_QUIET_NOTE else StringIds.PHONE_LINKED_NOTE
            add(text(ctx, "head", head, TextStyle.H2), GAP)
            add(
                LinkMotion(
                    id = ElementId("motion"),
                    rect = Column.rect(MOTION_H),
                    animated = ctx.env.animate && !quiet,
                    spoken = Speak.image(ctx.t[StringIds.PHONE_LINKED_LABEL]),
                ),
                2 * GAP,
            )
            add(text(ctx, "note", note, TextStyle.BODY), 2 * GAP)
            turn(ctx, "code", StringIds.PHONE_CODE_AGAIN, null, PhoneStep.SCAN)
        }
        PhoneStep.ASK -> {
            add(text(ctx, "head", StringIds.PHONE_ASK, TextStyle.H2), GAP)
            add(text(ctx, "note", StringIds.PHONE_ASK_NOTE, TextStyle.BODY), 2 * GAP)
            buttonLinks(
                this,
                listOf(
                    PageButton("keep", ctx.t[StringIds.PHONE_KEEP], PillWord.SELECT, null) { c ->
                        c.phoneAsks?.show(PhoneStep.LINKED)
                        null
                    },
                    // The server ends with the page.
                    PageButton("stop", ctx.t[StringIds.PHONE_STOP], PillWord.SELECT, UNPLUG) {
                        Outcome(pop = 1)
                    },
                ),
            )
        }
    }

    /** ◀ and the back pill turn to [step] and leave the page where it is. */
    private fun turnTo(step: PhoneStep): (BuildCtx) -> Outcome = { c ->
        c.phoneAsks?.show(step)
        Outcome()
    }

    /** The elements of [frame] with the back pill as a plug in the rider's colour. */
    private fun unplugged(ctx: BuildCtx, frame: ScreenFrame<BuildCtx>) = frame.elements.map {
        if (it !is Pill || it.side != PillSide.BACK) return@map it
        it.copy(
            word = ctx.t[StringIds.PHONE_UNPLUG],
            icon = UNPLUG,
            tone = PillTone.ACCENT,
            spoken = Speak.button(ctx.t[StringIds.PHONE_UNPLUG_LABEL]),
        )
    }

    /** The head of the code [n] of two: its number in the rider's colour, and what it does. */
    private fun Column<BuildCtx>.numbered(ctx: BuildCtx, n: Int, head: StringId) {
        y = STEPS_Y
        add(CodeSteps(ElementId("steps"), Column.rect(STEPS_H), current = n, count = 2), STEPS_GAP)
        add(text(ctx, "head", head, TextStyle.H2))
    }

    /**
     * The QR code that [holds] a text, and the [note] under it. The code lies on a light ground of
     * its own, which at night is a card on the dark page: so there is [ROOM] above and below it. It
     * is as large as [note] and a button under that leave it.
     */
    private fun Column<BuildCtx>.code(ctx: BuildCtx, holds: String, note: Text) {
        val rows = QrCode.of(holds)
        val modules = rows.size + 2 * QrCode.QUIET
        y += ROOM
        val left = Dims.BOTTOM - y - ROOM - note.rect.h - GAP - BUTTON_H
        val side = modules * (left / modules).toInt().coerceIn(SMALLEST, LARGEST).toDouble()
        add(
            Qr(
                id = ElementId("qr"),
                rect = Column.rect(side, x = (Dims.SCREEN_W - side) / 2, w = side),
                rows = rows,
                spoken = Speak.image(ctx.t[StringIds.PHONE_QR_LABEL]),
            ),
            ROOM,
        )
        add(note, GAP)
    }

    private fun Column<BuildCtx>.turn(
        ctx: BuildCtx,
        id: String,
        word: StringId,
        mark: MarkId?,
        to: PhoneStep,
    ) = button(ctx, id, word, mark) { it.show(to) }

    private fun Column<BuildCtx>.button(
        ctx: BuildCtx,
        id: String,
        word: StringId,
        mark: MarkId? = null,
        accent: Boolean = false,
        press: (PhoneAsks) -> Unit,
    ) = buttonLinks(
        this,
        listOf(
            PageButton(id, ctx.t[word], PillWord.SELECT, mark, accent = accent) { c ->
                c.phoneAsks?.let(press)
                null
            },
        ),
    )

    private fun plain(ctx: BuildCtx, text: StringId): Text =
        text(ctx, "plain", text, TextStyle.LEAD, TextAlign.START)

    private fun text(
        ctx: BuildCtx,
        id: String,
        text: StringId,
        style: TextStyle,
        align: TextAlign = TextAlign.CENTER,
    ): Text {
        val lines = Lines.split(ctx.t[text], style, Dims.COL_W.toDouble(), ctx.measure)
        return Text(
            id = ElementId(id),
            rect = Column.rect(Heights.text(style, lines.size)),
            style = style,
            lines = lines,
            align = align,
        )
    }

    private val UNPLUG = MarkIds.UNPLUG

    /** The px of one module of a code: a phone reads the smallest from an arm's length too. */
    private const val SMALLEST = 6
    private const val LARGEST = 8
    private const val ROOM = 18
    private const val BUTTON_H = 60
    private const val GAP = 10

    /** The numbers of the two codes, close under the title bar. */
    private const val STEPS_Y = 66.0
    private const val STEPS_H = 54.0
    private const val STEPS_GAP = 6
    private const val MOTION_H = 240.0
}
