package com.zentora.app.goalshift

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.floor
import kotlin.random.Random

internal class ReelBoard(context: Context, private val art: Art, private val garden: Garden, initial: Round?) : View(context) {
    private var marks = initial?.marks ?: garden.preview()
    private var result = initial
    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var reels = emptyList<List<Mark>>()
    private var elapsed = 0f
    private var motion: ValueAnimator? = null
    private val columns = garden.columns
    private val inset = 7f * d
    private val gap = (if (columns == 5) 4f else 6f) * d
    private val cellW get() = (width - inset * 2 - gap * (columns - 1)) / columns
    private val cellH get() = (height - inset * 2 - gap * 2) / 3
    private val night = garden == Garden.MOONWELL
    private val top = color(if (night) "41636A" else "4D6450")
    private val bottom = color(if (night) "2B4953" else "364F43")
    private val lip = color(if (night) "182F36" else "20362B")
    private val edge = color(if (night) "78908B" else "91A084")

    private val frameColor = color("101F20")
    private val winningTop = color("6B6142")
    private val winningBottom = color("504B36")
    private lateinit var normalTiles: List<LinearGradient>
    private lateinit var winningTiles: List<LinearGradient>

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        fun tiles(topColor: Int, bottomColor: Int) = List(3) { row ->
            val y = inset + row * (cellH + gap)
            LinearGradient(0f, y, 0f, y + cellH, topColor, bottomColor, Shader.TileMode.CLAMP)
        }
        normalTiles = tiles(top, bottom)
        winningTiles = tiles(winningTop, winningBottom)
    }

    init { describe() }

    private fun describe() {
        contentDescription = (0..2).joinToString(". ") { row ->
            "Row ${row + 1}: " + marks.subList(row * columns, (row + 1) * columns).joinToString(", ") { it.title }
        }
    }

    fun reveal(round: Round, finished: () -> Unit) {
        motion?.cancel()
        val old = marks
        result = null
        reels = List(columns) { col ->
            (0..2).map { old[it * columns + col] } +
                List(8 + col) { Mark.entries[Random.nextInt(Mark.entries.size)] } +
                (0..2).map { round.marks[it * columns + col] }
        }
        elapsed = 0f
        val durationMs = 700L + (columns - 1) * 155L
        motion = ValueAnimator.ofFloat(0f, durationMs.toFloat()).apply {
            duration = durationMs
            interpolator = LinearInterpolator()
            addUpdateListener {
                elapsed = it.animatedValue as Float
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    marks = round.marks
                    reels = emptyList()
                    result = round
                    describe()
                    invalidate()
                    finished()
                }
            })
            start()
        }
    }

    override fun onDetachedFromWindow() {
        motion?.removeAllListeners()
        motion?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = cellW
        val h = cellH
        paint.color = frameColor
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 11*d, 11*d, paint)
        for (col in 0 until columns) {
            val x = inset + col * (w + gap)
            val strip = reels.getOrNull(col)
            val t = (elapsed / (700 + col * 155)).coerceIn(0f, 1f)
            val path = if (strip == null) 0f else (strip.size - 3) * (1 - (1 - t) * (1 - t))
            val base = floor(path).toInt()
            val offset = path - base
            for (row in 0..2) {
                val y = inset + row * (h + gap)
                val selected = result?.matches?.any { col < it.length && garden.lines[it.line][col] == row } == true
                paint.color = if (selected) gold else lip
                canvas.drawRoundRect(x, y, x+w, y+h, 6*d, 6*d, paint)
                val border = if (selected) 2*d else .7f*d
                val tile = RectF(x+border, y+border, x+w-border, y+h-2.5f*d)
                paint.shader = if (selected) winningTiles[row] else normalTiles[row]
                paint.color = -1
                canvas.drawRoundRect(tile, 5*d, 5*d, paint)
                paint.shader = null
                paint.color = if (selected) gold else edge
                paint.alpha = 150
                canvas.drawLine(x+6*d, y+1.4f*d, x+w-6*d, y+1.4f*d, paint)
                paint.alpha = 255
                canvas.save()
                canvas.clipRect(tile)
                if (strip == null) {
                    drawMark(canvas, marks[row * columns + col], x, y, w, h)
                } else {
                    drawMark(canvas, strip[base + row], x, y - offset*h, w, h)
                    strip.getOrNull(base+row+1)?.let { drawMark(canvas, it, x, y + (1-offset)*h, w, h) }
                }
                canvas.restore()
            }
        }
        result?.matches?.forEach { match ->
            val rows = garden.lines[match.line]
            val path = Path()
            for (col in 0 until match.length) {
                val x = inset + col*(w+gap) + w/2
                val y = inset + rows[col]*(h+gap) + h - 7*d
                if (col == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2*d
            paint.color = gold
            canvas.drawPath(path,paint)
            paint.style = Paint.Style.FILL
            for (col in 0 until match.length) canvas.drawCircle(inset+col*(w+gap)+w/2,
                inset+rows[col]*(h+gap)+h-7*d, 2.7f*d, paint)
        }
    }

    private fun drawMark(canvas: Canvas, mark: Mark, x: Float, y: Float, w: Float, h: Float) {
        val side = minOf(w * .86f, h * .83f)
        val l = x + (w - side)/2
        val t = y + (h-side)/2 - d
        paint.color = -1
        canvas.drawBitmap(art.marks.getValue(mark), null, RectF(l,t,l+side,t+side), paint)
    }
}
