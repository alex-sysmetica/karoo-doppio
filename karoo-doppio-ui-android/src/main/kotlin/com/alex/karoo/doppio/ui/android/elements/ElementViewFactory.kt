package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Rect
import android.view.View
import android.widget.FrameLayout
import com.alex.karoo.doppio.ui.Callout
import com.alex.karoo.doppio.ui.Card
import com.alex.karoo.doppio.ui.Chip
import com.alex.karoo.doppio.ui.ChipBand
import com.alex.karoo.doppio.ui.Divider
import com.alex.karoo.doppio.ui.Dots
import com.alex.karoo.doppio.ui.Element
import com.alex.karoo.doppio.ui.KeyTabs
import com.alex.karoo.doppio.ui.Link
import com.alex.karoo.doppio.ui.MarkText
import com.alex.karoo.doppio.ui.Option
import com.alex.karoo.doppio.ui.OptionGroup
import com.alex.karoo.doppio.ui.Panel
import com.alex.karoo.doppio.ui.Picture
import com.alex.karoo.doppio.ui.Pill
import com.alex.karoo.doppio.ui.Qr
import com.alex.karoo.doppio.ui.Row
import com.alex.karoo.doppio.ui.Segmented
import com.alex.karoo.doppio.ui.SkipPill
import com.alex.karoo.doppio.ui.Step
import com.alex.karoo.doppio.ui.Swatch
import com.alex.karoo.doppio.ui.SwitchBox
import com.alex.karoo.doppio.ui.Tape
import com.alex.karoo.doppio.ui.Text
import com.alex.karoo.doppio.ui.TitleBar
import com.alex.karoo.doppio.ui.VersionLabel
import com.alex.karoo.doppio.ui.WHOLE
import com.alex.karoo.doppio.ui.android.IconSlots
import com.alex.karoo.doppio.ui.android.PictureSlots
import com.alex.karoo.doppio.ui.android.UiFonts
import com.alex.karoo.doppio.ui.android.UiPalette
import com.alex.karoo.doppio.ui.kit.Dims

/**
 * What every element view draws with: the palette, the typefaces and the two slots. Immutable:
 * a new one makes the host bind every attached view again. An app's own views take what they
 * need beyond it when they are registered.
 */
class UiDeps(
    val palette: UiPalette,
    val fonts: UiFonts,
    val icons: IconSlots,
    val pictures: PictureSlots,
)

/**
 * The view registry: it maps an [Element] type to the view that draws it. [withKitViews] gives a
 * registry with the kit's views; the app registers the views of its own element types on it.
 * Main thread only.
 */
class ElementViewFactory {
    private val makers =
        HashMap<Class<out Element>, (Context, ElementViewFactory) -> ElementView<*>>()

    /**
     * Registers the view of the element type [type]. [make] gets the context and this registry,
     * which a container view keeps to build its inner element's view. A type is registered once:
     * a second call for it throws, naming it.
     */
    fun <E : Element> register(
        type: Class<E>,
        make: (Context, ElementViewFactory) -> ElementView<E>,
    ) {
        check(type !in makers) { "A view is already registered for the element type ${type.name}" }
        makers[type] = make
    }

    /** A new, unbound view for [e]. Throws on an element type nobody registered, naming it. */
    fun create(e: Element, context: Context): ElementView<*> {
        val make = requireNotNull(makers[e.javaClass]) {
            "No view registered for the element type ${e.javaClass.name} (element ${e.id.id})"
        }
        return make(context, this)
    }

    companion object {
        /** A registry with the views of the kit's 24 element types. */
        fun withKitViews(): ElementViewFactory = ElementViewFactory().apply {
            register(TitleBar::class.java) { c, _ -> TitleBarView(c) }
            register(Pill::class.java) { c, _ -> PillView(c) }
            register(KeyTabs::class.java) { c, _ -> KeyTabsView(c) }
            register(SkipPill::class.java) { c, _ -> SkipPillView(c) }
            register(Dots::class.java) { c, _ -> DotsView(c) }
            register(VersionLabel::class.java) { c, _ -> VersionLabelView(c) }
            register(Text::class.java) { c, _ -> TextBlockView(c) }
            register(Picture::class.java) { c, _ -> PictureView(c) }
            register(Row::class.java) { c, _ -> RowView(c) }
            register(SwitchBox::class.java) { c, _ -> SwitchBoxView(c) }
            register(Option::class.java) { c, f -> OptionView(c, f) }
            register(Segmented::class.java) { c, _ -> SegmentedView(c) }
            register(OptionGroup::class.java) { c, _ -> OptionGroupView(c) }
            register(ChipBand::class.java) { c, _ -> ChipBandView(c) }
            register(Divider::class.java) { c, _ -> DividerView(c) }
            register(Chip::class.java) { c, _ -> ChipView(c) }
            register(Swatch::class.java) { c, _ -> SwatchView(c) }
            register(Panel::class.java) { c, f -> PanelView(c, f) }
            register(Tape::class.java) { c, _ -> TapeView(c) }
            register(Callout::class.java) { c, _ -> CalloutView(c) }
            register(Step::class.java) { c, _ -> StepView(c) }
            register(MarkText::class.java) { c, _ -> MarkTextView(c) }
            register(Card::class.java) { c, _ -> CardView(c) }
            register(Qr::class.java) { c, _ -> QrView(c) }
            register(Link::class.java) { c, _ -> LinkView(c) }
        }
    }
}

/** How the focus looks on a view: a ring with its outer corner radius, or the fill of a row. */
sealed interface FocusLook {
    /**
     * A ring. [flatRight]: square at the right, as the static Next pill. [gap]: between the view
     * and the ring, `Dims.RING_GAP` (none) but on the bottom pills (`Dims.PILL_RING_GAP`).
     */
    data class Ring(
        val outerRadius: Int,
        val flatRight: Boolean = false,
        val gap: Int = Dims.RING_GAP,
    ) : FocusLook

    /** The fill of the whole element, no ring. */
    data object Fill : FocusLook
}

/**
 * The base of every element view, the kit's and the app's: a [FrameLayout], so a container view
 * holds its inner element's view as a child. A view draws only what its element carries and
 * never knows its stop.
 */
abstract class ElementView<E : Element>(context: Context) : FrameLayout(context) {
    /** Draws [e] with [deps]. Called after every change of the element or of the deps. */
    abstract fun bind(e: E, deps: UiDeps)

    /**
     * How the focus looks on this view. Each view that can hold a stop reports its own; by
     * default a ring round a card's corners, so the card's corner never cuts into it.
     */
    open val focus: FocusLook =
        FocusLook.Ring(CardChrome.RADIUS.toInt() + Dims.RING_GAP + Dims.RING)

    /**
     * Whether the focus lifts this view over its neighbours, with its ring. `false` for a view that
     * lies under others which a finger must still find: a screen reader looks for the view under
     * the finger in drawing order.
     */
    open val lifted: Boolean = true

    /**
     * How far past this view's bounds a finger still presses it, in px on each side: left, top,
     * right, bottom. All 0 but for an element whose tap area is more than what it draws, a
     * [SkipPill] with its `touch`. The host reads it for a press on the whole view.
     */
    open val reach: Rect = Rect()

    /**
     * Whether this view draws itself anew many times a second, for as long as it can be seen: an
     * example on a ride. The blurred edges of a page follow it only where they are over it.
     */
    open val rides: Boolean get() = false

    /**
     * The corner radius of the card this view draws, in px, or `null` for a view that reports
     * none. A [PanelView] lays its shadow round this corner: round another one, bright paper
     * shows between the card's edge and the shadow. Read after [bind], as it may follow the
     * element's scale.
     */
    open val cardRadius: Float? = null

    /**
     * The view that holds part [part] of this element: the one the host rings with [focus] and
     * wires to the stop on that part (its click and its spoken text). The part of a stop is
     * `ScreenFrame.partOf`. An element with one stop has one part, 0: this view. A view of an
     * element with several stops (a `Segmented`) holds one child per part and returns it, and
     * itself for the part [WHOLE].
     */
    open fun partView(part: Int): View = this

    /** The view a finger presses for part [part]: the ringed one, but where the ring is smaller. */
    open fun touchView(part: Int): View = partView(part)
}

/** Binds a view the factory made: the one unchecked cast. The host and container views call it. */
@Suppress("UNCHECKED_CAST")
fun ElementView<*>.bindAny(e: Element, deps: UiDeps) = (this as ElementView<Element>).bind(e, deps)
