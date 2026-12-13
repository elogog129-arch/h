package com.example.freecell.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.example.freecell.game.Card
import com.example.freecell.game.GameEngine
import com.example.freecell.game.PileType
import kotlin.math.abs
import kotlin.math.min

class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var onWin: (() -> Unit)? = null
    var onGameChanged: ((Long) -> Unit)? = null

    val currentGameNumber: Long
        get() = engine.gameNumber

    private val engine = GameEngine()
    private var winShown = false

    private val feltPaint = Paint().apply { color = FELT_COLOR }
    private val slotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.argb(80, 255, 255, 255)
    }
    private val slotGlyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.argb(60, 255, 255, 255)
    }
    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.rgb(70, 70, 70)
    }
    private val cardShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(70, 0, 0, 0)
    }
    private val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.LEFT }
    private val centerGlyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    private var margin = 0f
    private var gap = 0f
    private var cardW = 0f
    private var cardH = 0f
    private var topY = 0f
    private var cascadeY = 0f
    private var fanOffset = 0f
    private var corner = 0f

    private data class Source(val type: PileType, val index: Int, val cardIndex: Int)

    private var dragSource: Source? = null
    private var dragCards: List<Card> = emptyList()
    private var dragging = false
    private var downX = 0f
    private var downY = 0f
    private var dragX = 0f
    private var dragY = 0f
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    fun newGame(seed: Long = (1L..999_999L).random()) {
        engine.newGame(seed)
        winShown = false
        onGameChanged?.invoke(engine.gameNumber)
        invalidate()
    }

    fun undo() {
        if (engine.undo()) invalidate()
    }

    fun autoPlay() {
        if (engine.autoMoveToFoundations() > 0) afterMove()
    }

    private fun afterMove() {
        invalidate()
        if (!winShown && engine.isWon()) {
            winShown = true
            onWin?.invoke()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        margin = w * 0.015f
        gap = w * 0.012f
        cardW = (w - margin * 2 - gap * 7) / 8f
        cardH = cardW * 1.4f
        corner = cardW * 0.10f
        topY = margin
        cascadeY = topY + cardH + margin * 1.6f
        computeFanOffset()
    }

    private fun computeFanOffset() {
        val maxLen = engine.cascades.maxOf { it.size }
        fanOffset = if (maxLen > 1) {
            val available = height - cascadeY - margin - cardH
            min(cardH * 0.30f, available / (maxLen - 1)).coerceAtLeast(cardH * 0.12f)
        } else {
            cardH * 0.30f
        }
    }

    private fun gridX(col: Int) = margin + col * (cardW + gap)

    private fun cellRect(i: Int) = RectF(gridX(i), topY, gridX(i) + cardW, topY + cardH)

    private fun foundationRect(i: Int) = cellRect(4 + i)

    private fun cascadeTopRect(col: Int) = RectF(gridX(col), cascadeY, gridX(col) + cardW, cascadeY + cardH)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), feltPaint)
        computeFanOffset()

        slotGlyphPaint.textSize = cardW * 0.6f
        for (i in 0 until 4) {
            val r = cellRect(i)
            canvas.drawRoundRect(r, corner, corner, slotPaint)
            engine.freeCells[i]?.let { drawCard(canvas, it, r.left, r.top) }
        }
        for (i in 0 until 4) {
            val r = foundationRect(i)
            canvas.drawRoundRect(r, corner, corner, slotPaint)
            val glyph = SuitGlyphs[engine.foundations[i].lastOrNull()?.suit?.ordinal ?: i]
            val cy = r.centerY() - (slotGlyphPaint.descent() + slotGlyphPaint.ascent()) / 2f
            canvas.drawText(glyph, r.centerX(), cy, slotGlyphPaint)
            engine.foundations[i].lastOrNull()?.let { drawCard(canvas, it, r.left, r.top) }
        }
        for (col in 0 until 8) {
            val pile = engine.cascades[col]
            if (pile.isEmpty()) {
                canvas.drawRoundRect(cascadeTopRect(col), corner, corner, slotPaint)
            }
            pile.forEachIndexed { idx, card ->
                drawCard(canvas, card, gridX(col), cascadeY + idx * fanOffset)
            }
        }

        if (dragging && dragSource != null) {
            dragCards.forEachIndexed { i, card ->
                val x = dragX - cardW / 2f
                val y = dragY - cardH * 0.4f + i * fanOffset
                drawCard(canvas, card, x, y, lifted = true)
            }
        }
    }

    private fun drawCard(canvas: Canvas, card: Card, left: Float, top: Float, lifted: Boolean = false) {
        if (!lifted && dragging && dragCards.contains(card)) return
        val r = RectF(left, top, left + cardW, top + cardH)
        if (lifted) {
            canvas.drawRoundRect(r, corner, corner, cardShadowPaint)
        }
        canvas.drawRoundRect(r, corner, corner, cardPaint)
        canvas.drawRoundRect(r, corner, corner, cardBorderPaint)

        val color = if (card.suit.isRed) Color.rgb(200, 30, 30) else Color.BLACK
        rankPaint.color = color
        rankPaint.textSize = cardW * 0.32f
        canvas.drawText(card.rankLabel, r.left + cardW * 0.09f, r.top + cardW * 0.40f, rankPaint)
        rankPaint.textSize = cardW * 0.28f
        canvas.drawText(card.suit.symbol, r.left + cardW * 0.09f, r.top + cardW * 0.74f, rankPaint)

        centerGlyphPaint.color = color
        centerGlyphPaint.textSize = cardW * 0.55f
        val cy = r.centerY() - (centerGlyphPaint.descent() + centerGlyphPaint.ascent()) / 2f
        canvas.drawText(card.suit.symbol, r.centerX(), cy, centerGlyphPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (engine.isWon()) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                dragX = event.x
                dragY = event.y
                dragSource = hitSource(event.x, event.y)
                dragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val src = dragSource
                if (!dragging && src != null &&
                    (abs(event.x - downX) > touchSlop || abs(event.y - downY) > touchSlop)
                ) {
                    val run = engine.movableRun(src.type, src.index, src.cardIndex)
                    if (run != null) {
                        dragCards = run
                        dragging = true
                    } else {
                        dragSource = null
                    }
                }
                if (dragging) {
                    dragX = event.x
                    dragY = event.y
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val src = dragSource
                if (dragging && src != null) {
                    tryDrop(src, event.x, event.y)
                } else if (src != null) {
                    autoMoveSingle(src)
                }
                dragging = false
                dragSource = null
                dragCards = emptyList()
                invalidate()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                dragSource = null
                dragCards = emptyList()
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun tryDrop(src: Source, x: Float, y: Float) {
        val target = hitTarget(x, y) ?: return
        if (target.type == src.type && target.index == src.index) return
        if (engine.doMove(src.type, src.index, src.cardIndex, target.type, target.index)) {
            afterMove()
        }
    }

    private fun autoMoveSingle(src: Source) {
        val run = engine.movableRun(src.type, src.index, src.cardIndex) ?: return
        if (run.size == 1) {
            val f = run[0].suit.ordinal
            if (engine.doMove(src.type, src.index, src.cardIndex, PileType.FOUNDATION, f)) {
                afterMove()
                return
            }
        }
        for (col in 0 until 8) {
            if (engine.cascades[col].isNotEmpty() &&
                engine.doMove(src.type, src.index, src.cardIndex, PileType.CASCADE, col)
            ) {
                afterMove()
                return
            }
        }
        for (col in 0 until 8) {
            if (engine.cascades[col].isEmpty() &&
                engine.doMove(src.type, src.index, src.cardIndex, PileType.CASCADE, col)
            ) {
                afterMove()
                return
            }
        }
        if (run.size == 1) {
            for (i in 0 until 4) {
                if (engine.doMove(src.type, src.index, src.cardIndex, PileType.FREE_CELL, i)) {
                    afterMove()
                    return
                }
            }
        }
    }

    private fun hitSource(x: Float, y: Float): Source? {
        for (i in 0 until 4) {
            if (cellRect(i).contains(x, y) && engine.freeCells[i] != null) {
                return Source(PileType.FREE_CELL, i, 0)
            }
        }
        for (i in 0 until 4) {
            if (foundationRect(i).contains(x, y) && engine.foundations[i].isNotEmpty()) {
                return Source(PileType.FOUNDATION, i, engine.foundations[i].lastIndex)
            }
        }
        for (col in 0 until 8) {
            val pile = engine.cascades[col]
            if (pile.isEmpty()) continue
            if (x < gridX(col) || x > gridX(col) + cardW) continue
            if (y < cascadeY) continue
            val idx = (((y - cascadeY) / fanOffset).toInt()).coerceIn(0, pile.size - 1)
            return Source(PileType.CASCADE, col, idx)
        }
        return null
    }

    private fun hitTarget(x: Float, y: Float): Source? {
        for (i in 0 until 4) {
            if (cellRect(i).contains(x, y)) return Source(PileType.FREE_CELL, i, 0)
        }
        for (i in 0 until 4) {
            if (foundationRect(i).contains(x, y)) return Source(PileType.FOUNDATION, i, 0)
        }
        for (col in 0 until 8) {
            if (x >= gridX(col) && x <= gridX(col) + cardW && y >= cascadeY - margin) {
                return Source(PileType.CASCADE, col, 0)
            }
        }
        return null
    }

    private companion object {
        val FELT_COLOR = Color.rgb(7, 99, 36)
        val SuitGlyphs = arrayOf("♣", "♦", "♥", "♠")
    }
}
