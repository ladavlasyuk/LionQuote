package com.zentora.app.goalshift

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.*

fun color(value: String) = Color.parseColor("#$value")

val ink = color("142424")
val panel = color("203333")
val line = color("40514B")
val cream = color("FFF0CB")
val mint = color("B2C1AA")
val gold = color("FFCB62")
val darkGold = color("B47B34")

internal class Art(context: Context) {
    val lion: Bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.garden_lion)
    val marks = Mark.entries.associateWith { BitmapFactory.decodeResource(context.resources, it.image) }
}

private fun Canvas.shape(p: Paint, shade: Int, vararg coords: Float) {
    p.color = shade
    val path = Path()
    path.moveTo(coords[0], coords[1])
    for (i in 2 until coords.size step 2) path.lineTo(coords[i], coords[i + 1])
    path.close()
    drawPath(path, p)
}

internal class Scenery(context: Context, val art: Art, val night: Boolean = false, val showLion: Boolean = true) :
    View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val chapter = if (night) 2 else 0
        val sky = if (night) intArrayOf(color("172E3B"), color("365466"), color("879C94"))
                  else intArrayOf(color("719483"), color("DBCE96"), color("F4C879"))
        c.save()
        c.clipPath(
            Path().apply {
                addRoundRect(
                    0f,
                    0f,
                    w,
                    h,
                    context.resources.displayMetrics.density * 12,
                    context.resources.displayMetrics.density * 12,
                    Path.Direction.CW,
                )
            }
        )
        p.shader = LinearGradient(0f, 0f, 0f, h, sky, null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        c.scale(w / 400, h / 255)
        val sunX = if (night) 313f else 286f
        c.save()
        c.scale((h / 255f) / (w / 400f), 1f, sunX, 68f)
        p.color = color(if (night) "E8E5C1" else "FFE5A7")
        if (night) {
            val moon = Path().apply { addCircle(sunX, 68f, 31f, Path.Direction.CW) }
            val cutout = Path().apply { addCircle(sunX + 11f, 59f, 29f, Path.Direction.CW) }
            moon.op(cutout, Path.Op.DIFFERENCE)
            c.drawPath(moon, p)
        } else {
            c.drawCircle(sunX, 68f, 31f, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1f
            p.alpha = 140
            c.drawCircle(sunX, 68f, 38f, p)
            p.style = Paint.Style.FILL
            p.alpha = 255
        }
        c.restore()
        if (night) {
            val stars = java.util.Random(28L)
            p.color = color("E0DBC0")
            repeat(40) {
                val x = stars.nextFloat() * 400
                val y = stars.nextFloat() * 113
                if (x !in 276f..350f) c.drawRect(x, y, x + 1.3f, y + 1.3f, p)
            }
        }
        fun ridge(y: Float, seed: Int, col: Int, amp: Int) {
            val path =
                Path().apply {
                    moveTo(-10f, 265f)
                    lineTo(-10f, y)
                }
            val r = java.util.Random(seed.toLong())
            var x = -10f
            while (x < 410) {
                val yy = y - r.nextInt(amp)
                path.lineTo(x, yy)
                x += 8 + r.nextInt(22)
                path.lineTo(x, yy)
            }
            path.lineTo(x, 265f)
            path.close()
            p.color = col
            c.drawPath(path, p)
        }
        ridge(165f, 19 + chapter, color(if (night) "627F7D" else "A0A47E"), 25)
        ridge(185f, 128 + chapter, color(if (night) "45646C" else "788A70"), 29)
        ridge(211f, 909 + chapter, color(if (night) "304E56" else "536F60"), 24)
        fun tree(x: Float, y: Float, s: Float) {
            c.save()
            c.translate(x, y)
            c.scale(s, s)
            p.color = color(if (night) "233E45" else "334E45")
            c.drawRect(-2f, -29f, 3f, 0f, p)
            c.drawRect(-10f, -35f, -6f, -22f, p)
            c.drawRect(-8f, -25f, 0f, -21f, p)
            c.drawRect(-22f, -40f, 13f, -32f, p)
            c.drawRect(-15f, -45f, 8f, -38f, p)
            c.drawRect(1f, -36f, 27f, -29f, p)
            c.drawRect(7f, -40f, 21f, -34f, p)
            c.restore()
        }
        tree(28f, 199f, 0.78f)
        tree(347f, 179f, .48f)
        tree(385f, 190f, .65f)
        ridge(241f, 55, color(if (night) "26464C" else "3F6152"), 14)
        if (showLion) {
            c.shape(p, color("E2B464"), 141f, 225f, 342f, 188f, 419f, 210f, 419f, 260f, 230f, 260f)
            c.shape(p, color("B88040"), 141f, 225f, 230f, 260f, 140f, 260f)
            c.shape(p, color("F9D68A"), 195f, 215f, 299f, 195f, 350f, 210f, 247f, 231f)
            c.shape(p, color("A56E38"), 195f, 215f, 247f, 231f, 247f, 240f, 195f, 224f)
            c.shape(p, color("C39148"), 247f, 231f, 350f, 210f, 350f, 219f, 247f, 240f)
        }
        c.restore()
        if (showLion) {
            val sh = min(w * .51f, h * .79f)
            val x = w * .74f
            val bottom = h * .86f
            p.color = 0x44372412
            c.drawOval(x - sh * .31f, bottom - sh * .05f, x + sh * .37f, bottom + sh * .03f, p)
            p.color = Color.WHITE
            c.drawBitmap(art.lion, null, RectF(x - sh / 2, bottom - sh, x + sh / 2, bottom), p)
        }
    }
}

internal class Insignia(context: Context, private val name: String, private val tint: Int) : View(context) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        c.save()
        c.scale(width / 32f, height / 32f)
        brush.color = tint
        brush.style = Paint.Style.STROKE
        brush.strokeWidth = 2f
        brush.strokeCap = Paint.Cap.ROUND
        when (name) {
            "brand" -> {
                repeat(8) {
                    c.drawLine(16f, 2f, 16f, 6f, brush)
                    c.rotate(45f, 16f, 16f)
                }
                brush.style = Paint.Style.FILL
                c.shape(brush, tint, 16f, 7.5f, 24.5f, 16f, 16f, 24.5f, 7.5f, 16f)
            }
            "next", "back" -> {
                if (name == "back") c.rotate(180f, 16f, 16f)
                c.drawLine(6f, 16f, 25f, 16f, brush)
                c.drawLine(17f, 8f, 25f, 16f, brush)
                c.drawLine(17f, 24f, 25f, 16f, brush)
            }
            "coin" -> {
                brush.style = Paint.Style.FILL
                c.drawCircle(16f,16f,13f,brush)
                brush.style = Paint.Style.STROKE
                brush.color = darkGold
                c.drawCircle(16f,16f,9.2f,brush)
                c.drawLine(16f,11f,16f,21f,brush)
            }
            "line" -> {
                c.drawLine(4f,16f,28f,16f,brush)
                brush.style = Paint.Style.FILL
                for (x in listOf(6f,16f,26f)) c.drawCircle(x,16f,3f,brush)
            }
        }
        c.restore()
    }
}

internal class GiftHalo(context: Context) : View(context) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val r = minOf(height * .39f, width * .39f)
        c.save()
        c.translate(width / 2f, height / 2f)
        brush.style = Paint.Style.STROKE
        brush.strokeWidth = resources.displayMetrics.density
        brush.color = color("697651")
        c.drawCircle(0f,0f,r,brush)
        c.drawCircle(0f,0f,r*1.10f,brush)
        repeat(36) {
            c.drawLine(0f,-r*1.11f,0f,-r*(if (it%3==0) 1.19f else 1.14f),brush)
            c.rotate(10f)
        }
        c.restore()
    }
}
