package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.field.ViewInfo
import com.alex.karoo.doppio.app.core.values.PageSnapshot
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.kit.RidePageGrid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Whether a view is on the ride page on screen, from the active page the Karoo tells through
 * [link] and the sizes on it ([RidePageGrid]). While the page is not known the answer is
 * [RidePolicies.drawWhenPageUnknown]: before the first page event, and after the link dropped.
 *
 * While the [display] is off no view is on screen: the Karoo stops none and tells no page then,
 * and the fields would paint and send into the dark (KE-174).
 */
class KarooPageSource(
    private val link: KarooLink,
    private val policies: RidePolicies,
    private val display: DisplaySource,
) : PageSource {
    override fun visible(typeId: String, view: ViewInfo): Flow<Boolean> =
        combine(link.page, display.on) { page, on -> on && onPage(page, typeId, view) }
            .distinctUntilChanged()

    private fun onPage(page: PageSnapshot?, typeId: String, view: ViewInfo): Boolean =
        if (page == null) {
            policies.drawWhenPageUnknown
        } else {
            RidePageGrid(page.all).shows(
                view = view.gridW to view.gridH,
                own = page.ofType[typeId].orEmpty(),
            )
        }
}
