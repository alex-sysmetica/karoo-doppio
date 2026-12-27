package com.alex.karoo.doppio.app.shell

import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.model.FieldConfig
import com.alex.karoo.doppio.app.core.model.PickRole
import com.alex.karoo.doppio.app.core.model.Slot
import com.alex.karoo.doppio.app.core.model.SpecialSlot
import com.alex.karoo.doppio.app.core.model.ZoneDetail
import com.alex.karoo.doppio.app.core.model.isEmpty
import com.alex.karoo.doppio.app.core.model.known
import com.alex.karoo.doppio.app.core.model.pours
import com.alex.karoo.doppio.app.core.model.withCard
import com.alex.karoo.doppio.app.core.store.Editor

/**
 * The pair of values a page shows and changes: a Blend's, or one card's of a specialty field
 * (KE-201). House blends, the value pickers and On tap serve both.
 */
internal sealed interface Cup {
    /** The pair as [ui] holds it. */
    fun of(ui: UiState): FieldConfig

    /** Changes the pair by [f], through [editor]. */
    fun edit(editor: Editor, f: (FieldConfig) -> FieldConfig)

    /** Its field alone with samples, or `null` where it has none to show yet. */
    fun shot(ctx: BuildCtx): FieldShot?

    /** What its field shows of [detail] in [layout] (KE-202): there may be no room for both. */
    fun shows(detail: ZoneDetail, layout: Layout): ZoneDetail

    /** The page [screen] for the same pair. */
    fun route(screen: ScreenId, role: PickRole? = null): Route

    data class Blend(val slot: Slot) : Cup {
        override fun of(ui: UiState) = ui.fields[slot.n - 1]

        override fun edit(editor: Editor, f: (FieldConfig) -> FieldConfig) = editor.field(slot, f)

        override fun shot(ctx: BuildCtx): FieldShot? {
            val config = of(ctx.ui)
            if (config.isEmpty || !config.known(ctx.catalogue)) return null
            return Samples.ofSlot(ctx, slot)
        }

        override fun shows(detail: ZoneDetail, layout: Layout) = detail.on(layout)

        override fun route(screen: ScreenId, role: PickRole?) = Route(screen, slot, role)
    }

    data class Card(val slot: SpecialSlot, val card: Int) : Cup {
        override fun of(ui: UiState) = ui.specials[slot.n - 1].cards[card]

        override fun edit(editor: Editor, f: (FieldConfig) -> FieldConfig) =
            editor.special(slot) { it.withCard(card, f) }

        override fun shot(ctx: BuildCtx): FieldShot? {
            if (!ctx.ui.specials[slot.n - 1].pours(ctx.catalogue)) return null
            return Samples.ofSpecial(ctx, slot).copy(card = card)
        }

        override fun shows(detail: ZoneDetail, layout: Layout) = detail.onCard()

        override fun route(screen: ScreenId, role: PickRole?) =
            Route(screen, role = role, special = slot, card = card)
    }

    companion object {
        /**
         * The pair [route] is about. A specialty field's page without a card is about its first,
         * which keeps what a tap on the field does.
         */
        fun of(route: Route): Cup {
            route.special?.let { return Card(it, route.card ?: 0) }
            return Blend(requireNotNull(route.slot) { "${route.screen.id} opened without a field" })
        }
    }
}
