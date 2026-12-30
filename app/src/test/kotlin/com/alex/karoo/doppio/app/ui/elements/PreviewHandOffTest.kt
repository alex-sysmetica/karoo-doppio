package com.alex.karoo.doppio.app.ui.elements

import com.alex.karoo.doppio.app.core.field.BarShot
import com.alex.karoo.doppio.app.core.field.ChipShot
import com.alex.karoo.doppio.app.core.field.FieldContent
import com.alex.karoo.doppio.app.core.field.FieldName
import com.alex.karoo.doppio.app.core.field.FieldShot
import com.alex.karoo.doppio.app.core.field.FieldStyle
import com.alex.karoo.doppio.app.core.field.Highlight
import com.alex.karoo.doppio.app.core.field.IconOrder
import com.alex.karoo.doppio.app.core.field.Layout
import com.alex.karoo.doppio.app.core.field.Line
import com.alex.karoo.doppio.app.core.field.LongNames
import com.alex.karoo.doppio.app.core.field.MainSize
import com.alex.karoo.doppio.app.core.field.MainText
import com.alex.karoo.doppio.app.core.field.MainTone
import com.alex.karoo.doppio.app.core.field.PaletteSpec
import com.alex.karoo.doppio.app.core.field.Second
import com.alex.karoo.doppio.app.core.field.Shot
import com.alex.karoo.doppio.app.core.field.PreviewCell
import com.alex.karoo.doppio.app.core.field.SpecialCell
import com.alex.karoo.doppio.app.core.field.Theme
import com.alex.karoo.doppio.app.core.field.ZoneColours
import com.alex.karoo.doppio.app.core.field.ZoneKind
import com.alex.karoo.doppio.app.core.field.ZoneSpot
import com.alex.karoo.doppio.app.core.field.ZoneTint
import com.alex.karoo.doppio.app.core.model.gen.ColourIds
import com.alex.karoo.doppio.app.field.view.CardLook
import com.alex.karoo.doppio.app.field.view.FieldSkeleton
import com.alex.karoo.doppio.app.ui.Cancellable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The hand-off of one preview slot (KE-101): what is drawn while a field is planned, and when the
 * skeleton stands in. The lane is a list of requests answered by hand; the face writes down what
 * it is asked to draw.
 */
class PreviewHandOffTest {
    private val lane = Lane()
    private val drawn = ArrayList<String>()
    private val themes = ArrayList<Theme>()
    private val slot = PreviewHandOff(lane::request, Recorder(drawn, themes))

    @Test
    fun aFieldBeingPlannedShowsItsSkeletonThenTheField() {
        slot.show(FIELD, CardLook.CARD, SCALE, TURN)
        assertEquals(listOf("skeleton HEADER 0.7 -3.0"), drawn)

        lane.answer(FIELD, "power")
        assertEquals(listOf("skeleton HEADER 0.7 -3.0", "field power CARD 0.7 -3.0"), drawn)
    }

    /** What stands in for a field, and the cup, lie on the ground of the shot's theme (KE-176). */
    @Test
    fun theSkeletonAndTheCupAreInTheThemeOfTheirShot() {
        val dark = PALETTE.copy(theme = Theme.DARK)
        slot.show(FIELD.copy(palette = dark), CardLook.CARD, SCALE, TURN)
        slot.show(CUP.copy(palette = dark), CardLook.CARD, SCALE, TURN)
        slot.show(CUP, CardLook.CARD, SCALE, TURN)
        assertEquals(listOf(Theme.DARK, Theme.DARK, Theme.LIGHT), themes)
    }

    @Test
    fun aBaselineFieldShowsTheBaselineSkeleton() {
        val baseline = FIELD.copy(style = STYLE.copy(layout = Layout.BASELINE))
        slot.show(baseline, CardLook.CARD, SCALE, TURN)
        assertEquals(listOf("skeleton BASELINE 0.7 -3.0"), drawn)
    }

    @Test
    fun aSingleShotsSkeletonHasNoSecondValueNorItsIcon() {
        val values = FIELD.content as FieldContent.Values
        val single = FIELD.copy(content = values.copy(second = null))
        assertEquals(
            FieldSkeleton.card(FieldSkeleton.HEADER.filterIndexed { i, _ -> i != 1 && i != 3 }),
            skeletonOf(single),
        )
    }

    @Test
    fun withDataIconsOffTheSkeletonHasNoIcons() {
        val bare = FIELD.copy(style = STYLE.copy(dataIcons = false))
        assertEquals(FieldSkeleton.card(FieldSkeleton.HEADER.drop(2)), skeletonOf(bare))
    }

    /** A specialty field (KE-201): a part for each card, a single value's without a second. */
    @Test
    fun aRowOfCardsHasASkeletonOfItsOwn() {
        val values = FIELD.content as FieldContent.Values
        val row = FIELD.copy(
            content = FieldContent.Cards(listOf(values, values.copy(second = null), values)),
            cellKey = SpecialCell.KEY,
        )
        assertTrue(standsIn(row, CardLook.CARD))
        assertEquals(FieldSkeleton.row(listOf(true, false, true), icons = true), skeletonOf(row))
        assertFalse("another cell", standsIn(row.copy(cellKey = "478x200"), CardLook.CARD))
    }

    /** In small, as on a list, it has the same parts in small; an empty card has none (KE-221). */
    @Test
    fun aRowInSmallHasASkeletonInSmall() {
        val values = FIELD.content as FieldContent.Values
        val content = FieldContent.Cards(listOf(values, null, values.copy(second = null)))
        val small = FIELD.copy(content = content, cellKey = PreviewCell.KEY)
        assertTrue(standsIn(small, CardLook.CARD))
        val parts = listOf(true, null, false)
        assertEquals(FieldSkeleton.smallRow(parts, icons = true), skeletonOf(small))
        val wide = small.copy(cellKey = SpecialCell.KEY)
        assertEquals(FieldSkeleton.row(parts, icons = true), skeletonOf(wide))
    }

    /** What stands in the empty cards of a row goes to the view with the picture (KE-221). */
    @Test
    fun theWordOfAnEmptyCardGoesWithTheField() {
        val content = FieldContent.Cards(listOf(FIELD.content as FieldContent.Values, null))
        val row = FIELD.copy(content = content, cellKey = SpecialCell.KEY, emptyWords = "Empty")
        lane.kept[row] = "trio"
        slot.show(row, CardLook.CARD, SCALE, 0f)
        assertEquals("field trio CARD 0.7 0.0 Empty", drawn.last())
    }

    /** One card of a specialty field alone, as Long names shows it: its own part, no lines. */
    @Test
    fun oneCardOfARowHasTheSkeletonOfThatCard() {
        val values = FIELD.content as FieldContent.Values
        val row = FieldContent.Cards(listOf(values, values.copy(second = null), values))
        val first = FIELD.copy(content = row, cellKey = SpecialCell.KEY, card = 0)
        assertTrue(standsIn(first, CardLook.CARD))
        assertEquals(FieldSkeleton.rowCard(second = true, icons = true), skeletonOf(first))
        assertEquals(
            FieldSkeleton.rowCard(second = false, icons = true),
            skeletonOf(first.copy(card = 1)),
        )
        lane.kept[first] = "by day"
        slot.show(first, CardLook.CARD, SCALE, TURN)
        val dark = first.copy(palette = PALETTE.copy(theme = Theme.DARK))
        slot.show(dark, CardLook.CARD, SCALE, TURN)
        assertEquals(listOf("field by day CARD 0.7 -3.0", "skeleton 5 bones 0.7 -3.0"), drawn)
        assertEquals(listOf(Theme.DARK), themes)
    }

    @Test
    fun aKeptFrameShowsAtOnceWithoutASkeleton() {
        lane.kept[FIELD] = "power"
        slot.show(FIELD, CardLook.CARD, SCALE, TURN)
        assertEquals(listOf("field power CARD 0.7 -3.0"), drawn)
    }

    @Test
    fun theEmptyCupShowsAtOnceAndAsksForNoPlan() {
        slot.show(CUP, CardLook.CARD, SCALE, TURN)
        assertEquals(listOf("cup Empty cup CARD 0.7"), drawn)
        assertTrue(lane.asked.isEmpty())
    }

    @Test
    fun aShownPictureStaysUntilTheNextFieldIsPlanned() {
        lane.kept[FIELD] = "power"
        slot.show(FIELD, CardLook.CARD, SCALE, TURN)
        slot.show(OTHER, CardLook.CARD, SCALE, TURN)
        assertEquals(listOf("field power CARD 0.7 -3.0"), drawn)

        lane.answer(OTHER, "speed")
        assertEquals(listOf("field power CARD 0.7 -3.0", "field speed CARD 0.7 -3.0"), drawn)
    }

    /** A page that turned dark while the rider was away has no light card on it (KE-176). */
    @Test
    fun aPictureOfTheOtherThemeGivesWayToTheSkeletonUntilTheNextIsPlanned() {
        lane.kept[FIELD] = "power"
        slot.show(FIELD, CardLook.CARD, SCALE, TURN)
        val dark = FIELD.copy(palette = PALETTE.copy(theme = Theme.DARK))
        slot.show(dark, CardLook.CARD, SCALE, TURN)
        lane.answer(dark, "power at night")
        slot.show(OTHER.copy(palette = dark.palette), CardLook.CARD, SCALE, TURN)
        assertEquals(
            listOf(
                "field power CARD 0.7 -3.0",
                "skeleton HEADER 0.7 -3.0",
                "field power at night CARD 0.7 -3.0",
            ),
            drawn,
        )
        assertEquals(listOf(Theme.DARK), themes)
    }

    @Test
    fun aKeptFrameOfTheOtherThemeNeedsNoSkeleton() {
        val dark = FIELD.copy(palette = PALETTE.copy(theme = Theme.DARK))
        lane.kept[FIELD] = "power"
        lane.kept[dark] = "power at night"
        slot.show(FIELD, CardLook.CARD, SCALE, TURN)
        slot.show(dark, CardLook.CARD, SCALE, TURN)
        assertEquals(
            listOf("field power CARD 0.7 -3.0", "field power at night CARD 0.7 -3.0"),
            drawn,
        )
    }

    @Test
    fun afterTheEmptyCupANewFieldKeepsTheCupUntilPlanned() {
        slot.show(CUP, CardLook.CARD, SCALE, TURN)
        slot.show(FIELD, CardLook.CARD, SCALE, TURN)
        assertEquals(listOf("cup Empty cup CARD 0.7"), drawn)
    }

    @Test
    fun aNewerShotCancelsTheOneOnItsWayAndItsAnswerIsDropped() {
        slot.show(FIELD, CardLook.CARD, SCALE, TURN)
        slot.show(OTHER, CardLook.CARD, SCALE, TURN)
        assertEquals(listOf(FIELD), lane.cancelled)

        lane.answer(FIELD, "power")
        lane.answer(OTHER, "speed")
        assertEquals(
            listOf(
                "skeleton HEADER 0.7 -3.0",
                "skeleton HEADER 0.7 -3.0",
                "field speed CARD 0.7 -3.0",
            ),
            drawn,
        )
    }

    @Test
    fun cancelDropsTheFieldOnItsWayAndKeepsTheSkeleton() {
        slot.show(FIELD, CardLook.CARD, SCALE, TURN)
        slot.cancel()
        lane.answer(FIELD, "power")
        assertEquals(listOf(FIELD), lane.cancelled)
        assertEquals(listOf("skeleton HEADER 0.7 -3.0"), drawn)
    }

    @Test
    fun aBareFieldHasNoSkeleton() {
        slot.show(FIELD, CardLook.BARE, SCALE, TURN)
        assertTrue(drawn.isEmpty())
        lane.answer(FIELD, "power")
        assertEquals(listOf("field power BARE 0.7 -3.0"), drawn)
    }

    @Test
    fun whoStandsIn() {
        assertTrue(standsIn(FIELD, CardLook.CARD))
        assertFalse("a bare field", standsIn(FIELD, CardLook.BARE))
        assertFalse("the empty cup needs no plan", standsIn(CUP, CardLook.CARD))
        assertFalse(
            "a field in another cell: the skeleton is drawn for the preview cell",
            standsIn(FIELD.copy(cellKey = "478x200"), CardLook.CARD),
        )
        val chip = ChipShot(
            Second.Zone(3, 7, ZoneKind.POWER, "Z", icon = null, live = true),
            sizePx = 30,
            palette = PALETTE,
        )
        assertFalse("a zone chip has no card", standsIn(chip, CardLook.CARD))
        val bar = BarShot(ZoneKind.POWER, ZoneSpot(6, 6), 7, w = 432, h = 32, FIELD.style, PALETTE)
        assertFalse("nor has a zone bar", standsIn(bar, CardLook.CARD))
    }

    /** Requests answered by hand; a [kept] frame answers at once, as the previews' cache does. */
    private class Lane {
        val kept = HashMap<Shot, String>()
        val asked = ArrayList<Shot>()
        val cancelled = ArrayList<Shot>()
        private val waiting = HashMap<Shot, (String) -> Unit>()

        fun request(shot: Shot, onReady: (String) -> Unit): Cancellable {
            asked += shot
            kept[shot]?.let {
                onReady(it)
                return Cancellable {}
            }
            waiting[shot] = onReady
            return Cancellable {
                cancelled += shot
                waiting.remove(shot)
            }
        }

        fun answer(shot: Shot, frame: String) {
            waiting.remove(shot)?.invoke(frame)
        }
    }

    private class Recorder(
        private val drawn: MutableList<String>,
        private val themes: MutableList<Theme>,
    ) : PreviewHandOff.Face<String> {
        override fun field(
            frame: String,
            card: CardLook,
            scale: Float,
            rotationDeg: Float,
            cups: String?,
        ) {
            drawn += "field $frame $card $scale $rotationDeg" + cups?.let { " $it" }.orEmpty()
        }

        override fun skeleton(
            skeleton: FieldSkeleton.Card,
            theme: Theme,
            scale: Float,
            rotationDeg: Float,
        ) {
            themes += theme
            val bones = skeleton.bones
            val name = when (bones) {
                FieldSkeleton.HEADER -> "HEADER"
                FieldSkeleton.BASELINE -> "BASELINE"
                else -> "${bones.size} bones"
            }
            drawn += "skeleton $name $scale $rotationDeg"
        }

        override fun cup(words: String, card: CardLook, theme: Theme, scale: Float) {
            themes += theme
            drawn += "cup $words $card $scale"
        }
    }

    private companion object {
        const val SCALE = 0.7f
        const val TURN = -3f

        val PALETTE = PaletteSpec(
            Theme.LIGHT,
            ColourIds.KAROO,
            Highlight.MAIN,
            ZoneColours.SHADES,
            ZoneTint.ALWAYS_COLOUR,
            MainTone.DEFAULT,
            lastZones = true,
        )
        val STYLE = FieldStyle(
            layout = Layout.HEADER,
            iconOrder = IconOrder.MAIN_FIRST,
            secondarySize = 0,
            line = Line.BELOW,
            longNames = LongNames.SHORTEN,
            mainSize = MainSize.SAME,
            zoneBar = true,
            dataIcons = true,
            lapAvgBar = false,
        )

        fun field(name: String, main: String) = FieldShot(
            content = FieldContent.Values(
                name = FieldName(name, emptyList()),
                icons = emptyList(),
                main = MainText.Text(main, live = true),
                second = Second.Text("21.5", icon = null, live = true),
            ),
            style = STYLE,
            palette = PALETTE,
        )

        val FIELD = field("POWER", "245")
        val OTHER = field("SPEED", "27.8")
        val CUP = FieldShot(
            content = null,
            style = STYLE,
            palette = PALETTE,
            emptyWords = "Empty cup",
        )
    }
}
