package com.alex.karoo.doppio.app.phone

import com.alex.karoo.doppio.app.ride.RideLog
import com.alex.karoo.doppio.app.shell.PhoneRefusal
import com.alex.karoo.doppio.app.shell.PhoneState
import com.alex.karoo.doppio.app.shell.PhoneStep
import com.alex.karoo.doppio.kit.phone.OwnWifi
import com.alex.karoo.doppio.kit.phone.PhoneAddress
import com.alex.karoo.doppio.kit.phone.PhoneAnswer
import com.alex.karoo.doppio.kit.phone.PhoneRequest
import com.alex.karoo.doppio.kit.phone.PhoneServer
import com.alex.karoo.doppio.kit.phone.PhoneSite
import com.alex.karoo.doppio.kit.phone.PhoneWifi
import java.io.IOException
import java.net.InetAddress
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The Karoo's side of the page On your phone (KE-238): a server for [sites] while the page is
 * open, on the Wi-Fi the Karoo is on, or on its own ([wifi]) where there is none or the rider asks
 * for it. No internet is needed on either. [state] is what the page shows.
 *
 * Once a phone has a page the link is [PhoneStep.LINKED]. It ends with the page on the Karoo, or
 * by a button on the phone, which posts to the site [STOP] and gets [goodbye] as its last page. A
 * link that breaks in between is taken up again: the address and the token are the same, so the
 * page that is still open on the phone goes on. One that was ended is not: the next has a new token,
 * and who had the old link has to scan the new one. That page asks the site [HERE] now and then whether
 * the Karoo is there. [lost] is the page for a link that leads nowhere.
 *
 * [open] to [close] are called on the main thread. The rest runs on [lane], one thing at a time.
 */
class PhoneLink(
    sites: Map<String, PhoneSite>,
    private val wifi: PhoneWifi,
    private val goodbye: () -> String,
    lost: () -> String,
    private val scope: CoroutineScope,
    private val log: RideLog,
    private val find: () -> InetAddress? = PhoneAddress::find,
    private val lane: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
    private val clock: () -> Long = System::nanoTime,
) {
    private val server = PhoneServer(
        sites.mapValues { Heard(it.value) } + (STOP to Stop()) + (HERE to Here()),
        log::w,
        lost = { PhoneAnswer.page(lost()) },
    )
    private val now = MutableStateFlow<PhoneState>(PhoneState.Looking)

    @Volatile
    private var job: Job? = null

    /** The run of [job], or the one before: the next begins when it has cleaned up. */
    private var last: Job? = null

    /** The link was ended, so who has it must not come in again: until the token is a new one. */
    @Volatile
    private var spent = false

    /** The rider asked for the Karoo's own Wi-Fi. */
    private var ownWanted = false

    /** The rider's no to what the Karoo's own Wi-Fi needs. */
    private var refusal: PhoneRefusal? = null

    /** The phone's button was pressed: only the last page is still to go over. */
    @Volatile
    private var ended = false

    /** A phone has had a page since the rider opened this one. */
    @Volatile
    private var known = false

    /** The link has begun again since: a page that is still open on the phone goes on with it. */
    @Volatile
    private var resumes = false

    /** When a phone last asked for something of a site's, and when for anything at all. */
    @Volatile
    private var lastAsked = clock()

    @Volatile
    private var lastSeen = clock()

    val state: StateFlow<PhoneState> get() = now

    /** For how long no phone has asked for anything but whether the Karoo is there. */
    val quietMs: Long get() = since(lastAsked)

    private fun since(then: Long): Long = (clock() - then) / 1_000_000

    /** Open already, it goes on. Ended by the phone, it stays so until [again]. */
    fun open() {
        if (job == null && now.value != PhoneState.Ended) begin()
    }

    fun again() {
        pause()
        known = false
        if (ended) spent = true
        begin()
    }

    /** Goes over to the Karoo's own Wi-Fi, until the rider leaves the page. */
    fun useOwn() {
        ownWanted = true
        if (job != null) again()
    }

    /** The rider's [no] to what the Karoo's own Wi-Fi needs: any other Wi-Fi will do then. */
    fun refused(no: PhoneRefusal) {
        ownWanted = false
        refusal = no
        if (job != null) again()
    }

    /** Turns to another [step] of a link that is up. A code shown on purpose stays. */
    fun show(step: PhoneStep) {
        resumes = false
        now.update { if (it is PhoneState.Up) it.copy(step = step, quiet = false) else it }
    }

    /** The page is off the screen, as while the rider is in Android's settings. */
    fun pause() {
        job?.cancel()
        job = null
    }

    /** The rider has left the page: the next time begins from the start. */
    fun close() {
        pause()
        spent = true
        ownWanted = false
        refusal = null
        known = false
        ended = false
        now.update { if (it == PhoneState.Ended) PhoneState.Looking else it }
    }

    private fun begin() {
        val own = ownWanted
        val before = last
        lastAsked = clock()
        ended = false
        now.value = if (own) PhoneState.Making else PhoneState.Looking
        job = scope.launch(lane) {
            // Two at once would take each other's Wi-Fi down. Android's answer may never come.
            withTimeoutOrNull(CLEAN_UP_MS) { before?.join() }
            if (spent) server.renew()
            spent = false
            try {
                follow(own)
            } finally {
                server.stop()
                // Another run may have begun, and shows its own.
                if (job == null || job === coroutineContext[Job]) {
                    now.value = if (ended) PhoneState.Ended else PhoneState.Looking
                }
                log.d { "phone.closed byPhone=$ended" }
            }
        }
        last = job
    }

    /**
     * Looks again and again: the rider may only now turn the Wi-Fi on, or allow the Karoo's own. A
     * Karoo whose radio is on may still be joining a Wi-Fi it knows, so its own waits for that,
     * unless the rider wants it. A Wi-Fi that a phone was on is waited for until the rider wants
     * something else. When the Karoo's own cannot be had, any other Wi-Fi will do.
     */
    private suspend fun follow(own: Boolean) {
        var at: InetAddress? = null
        var failures = 0
        // After a no there is nothing to wait for but a Wi-Fi, and the page says that.
        var empty = if (refusal == null) 0 else PATIENCE
        var dropped = false
        while (true) {
            if (ended) awaitCancellation()
            val found = if (own && failures < FAILURES) null else find()
            if (found == null && at != null && known) dropped = true
            when {
                found != null -> {
                    empty = 0
                    dropped = false
                    if (found != at || !server.alive || now.value !is PhoneState.Up) {
                        share(found, ownFailed = own)
                    }
                    listen()
                }
                !wifi.radio -> {
                    failures = 0
                    empty = 0
                    show(PhoneState.WifiOff)
                }
                dropped -> show(PhoneState.Dropped)
                !own && ++empty < PATIENCE -> show(PhoneState.Looking)
                !wifi.exists || failures >= FAILURES -> show(PhoneState.Failed)
                !wifi.allowed -> show(PhoneState.NeedsOk(refusal))
                !wifi.located -> show(PhoneState.LocationOff)
                else -> {
                    show(PhoneState.Making)
                    if (holdOwn(own)) failures = 0 else failures++
                }
            }
            at = found
            delay(LOOK_MS)
        }
    }

    private fun share(address: InetAddress, ownFailed: Boolean) {
        val base = start(address)
        val up = base?.let { PhoneState.Up(it, PhoneStep.SCAN, ownFailed = ownFailed, met = known) }
        show(up ?: PhoneState.Looking)
    }

    /** A phone that is linked but asks for nothing, not even whether the Karoo is there. */
    private fun listen() = now.update {
        if (it !is PhoneState.Up || it.step != PhoneStep.LINKED) return@update it
        it.copy(quiet = since(lastSeen) > QUIET_MS)
    }

    /**
     * The Karoo's own Wi-Fi, for as long as it lasts. Not [wanted] by the rider, it makes way for
     * another one that comes before a phone has joined. Returns whether it was up at all.
     */
    private suspend fun holdOwn(wanted: Boolean): Boolean = coroutineScope {
        val join = OwnWifi.code(wifi.name, wifi.password)
        var at: InetAddress? = null
        var base: String? = null
        var phones = 0
        var deaf = 0
        fun tell(on: Int) {
            val link = base ?: return
            if (ended) return
            val more = on > phones
            // Those that were on it have left, or it has just begun again.
            if (on == 0 && known) resumes = true
            now.update { PhoneState.Up(link, step(it, on, more), join, on > 0, met = known) }
            phones = on
        }
        val hold = launch {
            wifi.hold { up ->
                if (up.address != at || base == null) base = start(up.address)
                at = up.address
                log.d { "phone.own phones=${up.phones} runs=${base != null}" }
                tell(up.phones)
            }
        }
        while (hold.isActive) {
            delay(LOOK_MS)
            val here = at
            if (hold.isActive && here != null && !server.alive && !ended) {
                base = start(here)
                tell(phones)
                // A Wi-Fi without a link is of no use: it counts as one that failed.
                if (base == null && ++deaf == FAILURES) hold.cancelAndJoin()
            }
            listen()
            if (!wanted && phones == 0 && find() != null) hold.cancelAndJoin()
        }
        base != null
    }

    /**
     * What the page shows once [phones] are on the Karoo's own Wi-Fi, [more] than before: a phone
     * that joins is ready for the second code, and with none left the first one is needed again.
     */
    private fun step(before: PhoneState, phones: Int, more: Boolean): PhoneStep {
        val shown = (before as? PhoneState.Up)?.step
        return when {
            phones == 0 -> PhoneStep.JOIN
            shown == null || more && shown == PhoneStep.JOIN -> PhoneStep.SCAN
            else -> shown
        }
    }

    /** Without a link nobody can ask: the server ends. The names of states tell no address. */
    private fun show(state: PhoneState) {
        if (state == now.value) return
        if (state !is PhoneState.Up) server.stop()
        now.value = state
        log.d { "phone.state ${state.javaClass.simpleName}" }
    }

    private fun start(address: InetAddress): String? = try {
        server.start(address).also { resumes = known }
    } catch (e: IOException) {
        log.w("phone.link not started: ${e.javaClass.simpleName}")
        null
    }

    /**
     * A phone has asked for something, for a [page] of its own or for more of one it has. Either
     * makes the link [PhoneStep.LINKED], the second only where the link was there before: a page
     * that is still open needs no code. The question whether to stop stays.
     */
    private fun heard(page: Boolean) {
        lastSeen = clock()
        val links = page || resumes
        if (page) known = true
        if (links) resumes = false
        now.update {
            if (it !is PhoneState.Up) return@update it
            val asks = it.step == PhoneStep.ASK
            val step = if (links && !asks) PhoneStep.LINKED else it.step
            it.copy(step = step, quiet = false, met = known)
        }
    }

    /** A site as it is, but what a phone gets of it is [heard]. */
    private inner class Heard(private val site: PhoneSite) : PhoneSite {
        override val takesPosts: Boolean get() = site.takesPosts

        override fun answer(request: PhoneRequest): PhoneAnswer? {
            lastAsked = clock()
            return site.answer(request)?.also { heard(page = it.isPage) }
        }
    }

    /**
     * What a page that is open on the phone asks now and then, to say it when the Karoo is gone. It
     * is no use of the link, so it does not keep the Karoo's screen on.
     */
    private inner class Here : PhoneSite {
        override fun answer(request: PhoneRequest): PhoneAnswer {
            heard(page = false)
            return PhoneAnswer.bytes("text/plain; charset=utf-8", "ok".toByteArray())
        }
    }

    /**
     * The phone's button Stop. A file that is still going over is not cut off: until it is there
     * the Karoo's page stays as it is. Then the Karoo says that it is over, and the link lasts a
     * little longer, for the pictures of the phone's last page.
     */
    private inner class Stop : PhoneSite {
        override val takesPosts: Boolean get() = true

        override fun answer(request: PhoneRequest): PhoneAnswer? {
            if (!request.post) return null
            val running = job
            scope.launch(lane) {
                delay(TICK_MS)
                withTimeoutOrNull(LONGEST_MS) { while (server.sending) delay(TICK_MS) }
                if (job !== running) return@launch
                ended = true
                now.value = PhoneState.Ended
                delay(GOODBYE_MS)
                if (job === running) running?.cancel()
            }
            return PhoneAnswer.page(goodbye())
        }
    }

    companion object {
        /** The names of the sites that end the link, and that only answer. */
        const val STOP = "stop"
        const val HERE = "here"

        private const val LOOK_MS = 1_500L

        /** How long the next run waits for the one before to take its Wi-Fi down. */
        private const val CLEAN_UP_MS = 3_000L

        /** How many looks without an address the Karoo's own Wi-Fi waits: nine seconds. */
        private const val PATIENCE = 6

        /** How often the own Wi-Fi may fail before the page says that it does not work. */
        private const val FAILURES = 2

        /** An open page asks every ten seconds: four times nothing, and it is closed or asleep. */
        private const val QUIET_MS = 40_000L

        /** After Stop: how often it looks whether a save still runs, and for how long at most. */
        private const val TICK_MS = 500L
        private const val LONGEST_MS = 120_000L

        /** How long the pictures of the last page may take. */
        private const val GOODBYE_MS = 3_000L
    }
}
