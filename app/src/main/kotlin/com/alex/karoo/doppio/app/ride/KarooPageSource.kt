package com.alex.karoo.doppio.app.ride

import com.alex.karoo.doppio.app.core.field.ViewInfo
import com.alex.karoo.doppio.app.karoo.KarooLink
import com.alex.karoo.doppio.kit.RidePageGrid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Whether a view is on the ride page on screen, from the active page the Karoo tells through
 * [link] and the sizes on it ([RidePageGrid]). While the page is not known the answer is
 * [RidePolicies.drawWhenPageUnknown]: before the first page event, and after the link dropped.
 */
class KarooPageSource(private val link: KarooLink, private val policies: RidePolicies) :
    PageSource {
    override fun visible(typeId: String, view: ViewInfo): Flow<Boolean> = link.page
        .map { page ->
            if (page == null) {
                policies.drawWhenPageUnknown
            } else {
                RidePageGrid(page.all).shows(
                    view = view.gridW to view.gridH,
                    own = page.ofType[typeId].orEmpty(),
                )
            }
        }
        .distinctUntilChanged()
}
