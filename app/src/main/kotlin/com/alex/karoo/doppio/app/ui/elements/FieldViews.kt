package com.alex.karoo.doppio.app.ui.elements

import com.alex.karoo.doppio.app.field.FontBook
import com.alex.karoo.doppio.app.field.IconPaths
import com.alex.karoo.doppio.app.shell.CaptureCard
import com.alex.karoo.doppio.app.shell.CaptureStage
import com.alex.karoo.doppio.app.shell.CodeSteps
import com.alex.karoo.doppio.app.shell.Field
import com.alex.karoo.doppio.app.shell.FieldCard
import com.alex.karoo.doppio.app.shell.FieldOptionCard
import com.alex.karoo.doppio.app.shell.FieldPair
import com.alex.karoo.doppio.app.shell.FieldStage
import com.alex.karoo.doppio.app.shell.IconLeads
import com.alex.karoo.doppio.app.shell.LinkMotion
import com.alex.karoo.doppio.app.shell.NightCard
import com.alex.karoo.doppio.app.shell.NoticePreview
import com.alex.karoo.doppio.app.shell.PictureCard
import com.alex.karoo.doppio.app.shell.ZoneRows
import com.alex.karoo.doppio.app.ui.CaptureThumbs
import com.alex.karoo.doppio.app.ui.FieldPreviews
import com.alex.karoo.doppio.ui.android.elements.ElementViewFactory

/**
 * What the field element views need beyond the kit's deps: the one [previews], and the shared
 * [book] and [paths] that each field view builds its own painter over; [thumbs]: the pictures of
 * the captures. Immutable.
 */
class FieldDeps(
    val previews: FieldPreviews,
    val book: FontBook,
    val paths: IconPaths,
    val thumbs: CaptureThumbs,
)

/**
 * Registers the views of the app's eight field elements on the kit's view registry, the Card
 * colour page's preview of the Control Center cards, the picture cards of How should Doppio talk?
 * and Light or dark app?, the cards of Screenshots,
 * and the two pictures of the page On your phone.
 */
object FieldViews {
    /** Each view is made with [deps]. A registry takes each element type once. */
    fun register(factory: ElementViewFactory, deps: FieldDeps) {
        factory.register(Field::class.java) { c, _ -> FieldView(c, deps) }
        factory.register(FieldStage::class.java) { c, _ -> FieldStageView(c, deps) }
        factory.register(FieldPair::class.java) { c, _ -> FieldPairView(c, deps) }
        factory.register(FieldOptionCard::class.java) { c, _ -> FieldOptionCardView(c, deps) }
        factory.register(FieldCard::class.java) { c, _ -> FieldCardView(c, deps) }
        factory.register(ZoneRows::class.java) { c, _ -> ZoneRowsView(c, deps) }
        factory.register(IconLeads::class.java) { c, _ -> IconLeadsView(c, deps) }
        factory.register(NoticePreview::class.java) { c, _ -> NoticePreviewView(c) }
        factory.register(NightCard::class.java) { c, _ -> NightCardView(c) }
        factory.register(PictureCard::class.java) { c, _ -> PictureCardView(c) }
        factory.register(CodeSteps::class.java) { c, _ -> CodeStepsView(c) }
        factory.register(LinkMotion::class.java) { c, _ -> LinkMotionView(c) }
        factory.register(CaptureCard::class.java) { c, _ -> CaptureCardView(c, deps.thumbs) }
        factory.register(CaptureStage::class.java) { c, _ -> CaptureStageView(c, deps.thumbs) }
    }
}
