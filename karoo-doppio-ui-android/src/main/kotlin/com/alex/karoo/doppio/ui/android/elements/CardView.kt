package com.alex.karoo.doppio.ui.android.elements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.alex.karoo.doppio.ui.Card
import com.alex.karoo.doppio.ui.CardKind
import com.alex.karoo.doppio.ui.MarkIds
import com.alex.karoo.doppio.ui.TextAlign
import com.alex.karoo.doppio.ui.TextFamily
import com.alex.karoo.doppio.ui.android.TextPen

/**
 * The view of [Card]. A hint card: a title and its sub lines on a grey ground, and a chevron. A
 * news card: the version, the tag line and the badge over a list with bullets, and a link line at
 * the bottom right.
 */
class CardView(context: Context) : ElementView<Card>(context) {
    private val chrome = CardChrome()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val texts = TitleBlock()
    private val version = TextPen()
    private val tag = TextPen()
    private val badge = TextPen()
    private val item = TextPen()
    private val more = TextPen()
    private var card: Card? = null
    private var deps: UiDeps? = null

    init {
        setWillNotDraw(false)
    }

    override fun bind(e: Card, deps: UiDeps) {
        speakOrHide(e.spoken)
        card = e
        this.deps = deps
        val palette = deps.palette
        val fonts = deps.fonts
        when (e.kind) {
            CardKind.HINT -> {
                val room = e.rect.w.toFloat() - 2 * HINT_PAD - CHEVRON_W - HINT_GAP
                val grey = palette.muted
                texts.bind(e.title, e.lines.flatten(), room, fonts, palette.text, grey)
            }
            CardKind.NEWS -> {
                val sans = TextFamily.SANS
                version.set(fonts, sans, VERSION_WEIGHT, VERSION_SIZE, palette.text)
                tag.set(fonts, sans, TAG_WEIGHT, TAG_SIZE, palette.muted)
                badge.set(fonts, TextFamily.MONO, BADGE_WEIGHT, BADGE_SIZE, palette.onBadge)
                item.set(fonts, sans, ITEM_WEIGHT, ITEM_SIZE, palette.newsText)
                more.set(fonts, sans, MORE_WEIGHT, MORE_SIZE, palette.newsText)
            }
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val card = card ?: return
        val deps = deps ?: return
        when (card.kind) {
            CardKind.HINT -> drawHint(canvas, deps)
            CardKind.NEWS -> drawNews(canvas, card, deps)
        }
    }

    private fun drawHint(canvas: Canvas, deps: UiDeps) {
        val w = width.toFloat()
        val h = height.toFloat()
        chrome.drawHint(canvas, w, h, deps.palette)
        texts.draw(canvas, HINT_PAD, h)
        val x = w - HINT_PAD - CHEVRON_W / 2
        val y = ((height + 1) / 2).toFloat()
        val ink = deps.palette.chevron
        Marks.draw(canvas, deps.icons, MarkIds.CHEVRON, MarkSlot.CHEVRON, x, y, ink)
    }

    private fun drawNews(canvas: Canvas, card: Card, deps: UiDeps) {
        val w = width.toFloat()
        val h = height.toFloat()
        chrome.drawCard(canvas, w, h, deps.palette, selected = false)
        drawHead(canvas, card, deps)

        paint.color = deps.palette.newsText
        var top = NEWS_TOP + VERSION_SIZE + LIST_GAP
        for (lines in card.lines) {
            canvas.drawCircle(ITEM_LEFT - BULLET_BEFORE, top + BULLET_DOWN, BULLET_R, paint)
            for (line in lines) {
                item.draw(canvas, line, ITEM_LEFT, top, 0f, ITEM_PITCH)
                top += ITEM_PITCH
            }
        }
        val moreTop = h - CardChrome.BORDER - MORE_BOTTOM - MORE_SIZE
        val right = w - CardChrome.BORDER - MORE_RIGHT
        card.more?.let { more.draw(canvas, it, 0f, moreTop, right, MORE_SIZE, TextAlign.END) }
    }

    /** The version, the tag line and the badge, one beside the other on one middle line. */
    private fun drawHead(canvas: Canvas, card: Card, deps: UiDeps) {
        val middle = NEWS_TOP + VERSION_SIZE / 2
        var x = NEWS_LEFT
        card.version?.let {
            version.draw(canvas, it, x, NEWS_TOP, 0f, VERSION_SIZE)
            x += version.width(it) + HEAD_GAP
        }
        tag.draw(canvas, card.title, x, middle - TAG_SIZE / 2, 0f, TAG_SIZE)
        x += tag.width(card.title) + HEAD_GAP
        card.badge?.let {
            val badgeW = badge.width(it) + 2 * BADGE_PAD_X
            val r = BADGE_SIZE / 2 + BADGE_PAD_Y
            paint.color = deps.palette.badge
            canvas.drawRoundRect(x, middle - r, x + badgeW, middle + r, r, r, paint)
            val top = middle - BADGE_SIZE / 2
            badge.draw(canvas, it, x, top, badgeW, BADGE_SIZE, TextAlign.CENTER)
        }
    }

    private companion object {
        const val HINT_PAD = 18f
        const val HINT_GAP = 16f

        /** The border and the padding of a news card. */
        const val NEWS_LEFT = CardChrome.BORDER + 18f
        const val NEWS_TOP = CardChrome.BORDER + 16f

        const val HEAD_GAP = 10f
        const val VERSION_SIZE = 25f
        const val VERSION_WEIGHT = 600
        const val TAG_SIZE = 18f
        const val TAG_WEIGHT = 400
        const val BADGE_SIZE = 14f
        const val BADGE_WEIGHT = 700
        const val BADGE_PAD_X = 10f
        const val BADGE_PAD_Y = 5f

        /** Between the head and the list. */
        const val LIST_GAP = 12f
        const val ITEM_LEFT = NEWS_LEFT + 24f
        const val ITEM_SIZE = 20f
        const val ITEM_WEIGHT = 400
        const val ITEM_PITCH = ITEM_SIZE * 1.4f

        // The bullet is the one a browser draws for this text: a disc of 7 px, its middle so far
        // before the text and under the top of the line.
        const val BULLET_R = 3.5f
        const val BULLET_BEFORE = 17.5f
        const val BULLET_DOWN = 13.5f

        const val MORE_SIZE = 20f
        const val MORE_WEIGHT = 600
        const val MORE_RIGHT = 18f
        const val MORE_BOTTOM = 14f
    }
}
