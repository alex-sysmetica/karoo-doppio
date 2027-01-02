package com.alex.karoo.doppio.app.log

import com.alex.karoo.doppio.app.core.field.AverageTitle
import com.alex.karoo.doppio.app.core.field.TapIcon
import com.alex.karoo.doppio.app.core.field.TapMark
import com.alex.karoo.doppio.app.core.i18n.LangRule
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.SpecialConfig
import com.alex.karoo.doppio.app.core.model.StylePatch
import com.alex.karoo.doppio.app.core.model.TapIds
import com.alex.karoo.doppio.app.core.model.shown
import com.alex.karoo.doppio.app.core.model.trims
import com.alex.karoo.doppio.app.core.values.NavSnapshot
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.core.values.ProfileSnapshot
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.app.ride.DisplaySource
import com.alex.karoo.doppio.app.ride.LocaleSource
import com.alex.karoo.doppio.app.ride.RideLog
import com.alex.karoo.doppio.app.ride.ThemeSource
import com.alex.karoo.doppio.app.store.ConfigStore
import java.time.Instant
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/**
 * The state every field depends on, for the debug log: the settings, the ride, the profile, the
 * navigation, the page on screen, the pages of the ride profile, the display, the theme and the
 * language. [lines] is all of it now, the head of each log file, and [run] writes each line that
 * has changed since a [snapshot].
 *
 * It only reads what the graph already holds: it opens no stream and keeps no connection up.
 *
 * Each line names what it writes, and never prints a whole snapshot: a route's length, its
 * profile and the distances to its points of interest say where a ride was, and the other fields
 * of a page say what else is installed. [ownTypes] is the start of Doppio's own data type ids.
 */
class DebugWatch(
    private val config: ConfigStore,
    private val link: KarooLink,
    private val theme: ThemeSource,
    private val locale: LocaleSource,
    private val display: DisplaySource,
    private val ownTypes: String,
    private val log: RideLog,
) {
    /** The lines of one source, and when to read them again. */
    private class Part(val changes: Flow<Any?>, val lines: () -> List<String>)

    /** Lazy: the stores read their files at their first read, not while the graph is built. */
    private val parts by lazy {
        listOf(
            Part(config.fields) {
                config.fields.value.mapIndexed { i, field ->
                    "set field=${i + 1} main=${field.main?.value ?: "-"} " +
                        "second=${field.second?.value ?: "-"} tap=${field.tap.value}" +
                        " trim".takeIf { field.trims }.orEmpty() +
                        volume(field).orEmpty() +
                        capture(field).orEmpty() +
                        TapMark.of(field)?.let { " ${it.word}=${it.colour}" }.orEmpty() +
                        ownStyle(field.style)
                }
            },
            Part(config.specials) {
                config.specials.value.mapIndexed { i, field ->
                    val cards = field.shown.joinToString(" ") { card ->
                        "${card.main?.value ?: "-"}+${card.second?.value ?: "-"}" +
                            ",trim".takeIf { card.trims }.orEmpty()
                    }
                    "set special=${i + 1} kind=${field.kind?.value ?: "-"} $cards " +
                        "names=${field.names} tap=${field.cards.first().tap.value}" +
                        volume(field.cards.first()).orEmpty() +
                        capture(field.cards.first()).orEmpty() +
                        TapMark.of(field)?.let { " ${it.word}=${it.colour}" }.orEmpty() +
                        averages(field).orEmpty() +
                        ownStyle(field.style)
                }
            },
            Part(config.style) { listOf("set ${config.style.value}") },
            Part(config.app) { listOf("set ${config.app.value}") },
            Part(config.state) { listOf("set ${config.state.value}") },
            Part(link.ride) { listOf("ride ${link.ride.value}") },
            Part(link.profile) { listOf(profile(link.profile.value)) },
            Part(link.nav) { listOf(nav(link.nav.value)) },
            Part(link.page) { listOf(page(link.page.value, ownTypes)) },
            Part(link.pages) { listOf(pages(link.pages.value?.all, ownTypes)) },
            Part(display.on) { listOf("display ${if (display.on.value) "on" else "off"}") },
            // In the head only. A Karoo that turns dark by itself does so at sunset, and the time
            // of a sunset says where the ride is.
            Part(emptyFlow()) { listOf("theme ${theme.theme.value}") },
            // Summer time starts and ends with no word from Android: read the zone again.
            Part(merge(locale.system, locale.timeChanges, config.app, everyMinute())) {
                listOf(language())
            },
        )
    }

    fun lines(): List<String> = snapshot().flatten()

    /** The lines now, source by source, for [run]. */
    fun snapshot(): List<List<String>> = parts.map(::read)

    /**
     * Writes each line that is new since [from], until it is cancelled. [from] is older than the
     * head of the file: a change between the two is written twice then, and never missed.
     */
    suspend fun run(from: List<List<String>>): Unit = coroutineScope {
        parts.forEachIndexed { i, part ->
            launch {
                var before = from[i]
                part.changes.collect {
                    val now = read(part)
                    (now - before.toSet()).forEach { line -> log.d { line } }
                    before = now
                }
            }
        }
    }

    /** A source that fails gives a line that says so: the others go on, and the switch too. */
    private fun read(part: Part): List<String> = try {
        part.lines()
    } catch (e: RuntimeException) {
        listOf("watch.failed $e")
    }

    private fun language(): String {
        val app = config.app.value
        val tag = locale.system.value
        val zone = locale.zone()
        return "locale tag=$tag zone=${zone.id} offset=${zone.rules.getOffset(Instant.now())} " +
            "clock24h=${locale.clock24h()} app=${LangRule.app(app, tag, zone.id)} " +
            "field=${LangRule.field(app, tag, zone.id)}"
    }

    private fun everyMinute(): Flow<Unit> = flow {
        while (true) {
            delay(MINUTE_MS)
            emit(Unit)
        }
    }

    internal companion object {
        private const val MINUTE_MS = 60_000L

        /** How loud a tap rings the bell, `null` under another On tap. */
        private fun volume(field: FieldConfig): String? =
            " volume=${field.bellVolume}".takeIf { field.tap == TapIds.RING_BELL }

        /** How a tap captures the screen (KE-216), `null` under another On tap. */
        private fun capture(field: FieldConfig): String? {
            if (field.tap !in TapIds.CAPTURES) return null
            val seconds = " seconds=${field.videoLength}".takeIf { field.tap == TapIds.RECORD_VIDEO }
            return seconds.orEmpty() + " beep=${field.captureBeep}"
        }

        /** What a Trio shows of its averages and its second icon, `null` with all as it starts. */
        private fun averages(field: SpecialConfig): String? {
            val title = " title=${field.averageTitle} colour=${field.averageColour}"
                .takeIf { field.averageTitle != AverageTitle.OFF }
            val icon = " icon=off".takeIf { !field.secondIcon }
            return listOfNotNull(title, icon).joinToString("").ifEmpty { null }
        }

        /** The style settings that are the field's [own] (KE-199), and nothing without one. */
        private fun ownStyle(own: StylePatch?): String {
            if (own == null || own == StylePatch()) return ""
            val all = own.toString().substringAfter('(').removeSuffix(")").split(", ")
            return all.filterNot { it.endsWith("=null") }.joinToString(",", " own=[", "]")
        }

        fun profile(profile: ProfileSnapshot?): String = if (profile == null) {
            "profile none"
        } else {
            "profile distance=${profile.units.distance} elevation=${profile.units.elevation} " +
                "temperature=${profile.units.temperature} " +
                "hrZones=${profile.zones.hr} powerZones=${profile.zones.power}"
        }

        fun nav(nav: NavSnapshot): String =
            "nav ${nav.kind} distance=${known(nav.routeDistanceM != null)} " +
                "reversed=${nav.reversed} pois=${nav.poiDistancesM.size} " +
                "profile=${known(nav.routeElevation.isNotEmpty())} " +
                "rejoin=${known(nav.wayBack != null)} onTheWay=${nav.onTheWay}"

        fun page(page: PageSnapshot?, ownTypes: String): String {
            if (page == null) return "page unknown"
            val own = ownOf(page, ownTypes)
            val kind = if (page.map) "page map" else "page"
            return "$kind grids=${text(page.all)} own ${own.ifEmpty { "none" }}"
        }

        /**
         * The pages of the ride profile: a field of ours that is on none of them is in a drawer.
         */
        fun pages(all: List<PageSnapshot>?, ownTypes: String): String {
            if (all == null) return "pages unknown"
            val own = all.withIndex().joinToString(" ") { (i, page) ->
                "${i + 1}=[${ownOf(page, ownTypes)}]"
            }
            return "pages ${all.size} own $own"
        }

        private fun ownOf(page: PageSnapshot, ownTypes: String): String =
            page.ofType.filterKeys { it.startsWith(ownTypes) }
                .mapKeys { (type, _) -> type.removePrefix(ownTypes) }.entries
                .joinToString(" ") { (field, grids) -> "$field=${text(grids)}" }

        private fun known(has: Boolean) = if (has) "known" else "none"

        private fun text(grids: List<Pair<Int, Int>>) =
            grids.joinToString(",") { (w, h) -> "${w}x$h" }
    }
}

/** What the log calls a tap's icon: the bell, or the camera of a capture (KE-216). */
internal val TapIcon.word: String get() = if (id == TapMark.BELL) "bell" else "camera"
