package com.arybishal.fixitworkshop

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.TextView
import kotlin.math.*

/** Chunky glossy casual-game UI kit: beveled buttons, outlined logo type,
 *  drawn 3D-style icons, panels and progress bars. No flat cards. */

object GC {
    val NAVY = Color.rgb(18, 42, 110)
    val DEEP = Color.rgb(10, 28, 84)
    val BLUE = Color.rgb(38, 110, 235)
    val BLUE_L = Color.rgb(84, 168, 255)
    val BLUE_D = Color.rgb(24, 74, 190)
    val SKY = Color.rgb(168, 214, 250)
    val GREEN = Color.rgb(88, 204, 2)
    val GREEN_L = Color.rgb(150, 235, 60)
    val GREEN_D = Color.rgb(52, 150, 0)
    val ORANGE = Color.rgb(255, 150, 0)
    val ORANGE_L = Color.rgb(255, 196, 40)
    val ORANGE_D = Color.rgb(214, 104, 0)
    val RED = Color.rgb(240, 62, 62)
    val RED_D = Color.rgb(190, 32, 40)
    val CREAM = Color.rgb(255, 248, 225)
    val GOLD = Color.rgb(255, 196, 32)
    val INK = Color.rgb(38, 52, 96)
}

fun Context.dpF(v: Float): Float = v * resources.displayMetrics.density
fun Context.dpI(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun gameTypeface(ctx: Context): Typeface =
    try { ctx.resources.getFont(R.font.game_font) } catch (e: Exception) { Typeface.DEFAULT_BOLD }

private fun grad(top: Int, bottom: Int, radiusPx: Float, stroke: Int? = null, strokePx: Int = 0): GradientDrawable {
    val d = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom))
    d.shape = GradientDrawable.RECTANGLE
    d.cornerRadius = radiusPx
    if (stroke != null) d.setStroke(strokePx, stroke)
    return d
}

/**
 * Beveled glossy button/panel background: soft drop shadow, darker bottom
 * bevel (the 3D thickness), main gradient face, white gloss sheen on top.
 */
fun bevelBg(ctx: Context, top: Int, bottom: Int, bevel: Int,
            radiusDp: Float = 18f, bevelDp: Float = 6f, stroke: Int? = null): LayerDrawable {
    val r = ctx.dpF(radiusDp)
    val shadow = grad(Color.argb(70, 8, 20, 60), Color.argb(70, 8, 20, 60), r)
    val base = grad(bevel, bevel, r)
    val face = grad(top, bottom, r, stroke, ctx.dpI(2))
    val gloss = grad(Color.argb(120, 255, 255, 255), Color.argb(0, 255, 255, 255), r)
    val layers = LayerDrawable(arrayOf<Drawable>(shadow, base, face, gloss))
    val b = ctx.dpI(bevelDp.toInt())
    layers.setLayerInset(0, ctx.dpI(2), ctx.dpI(5), ctx.dpI(2), 0)
    layers.setLayerInset(1, 0, 0, 0, 0)
    layers.setLayerInset(2, 0, 0, 0, b)
    layers.setLayerInset(3, ctx.dpI(6), ctx.dpI(4), ctx.dpI(6), ctx.dpI(26))
    return layers
}

fun panelBg(ctx: Context): LayerDrawable =
    bevelBg(ctx, Color.rgb(66, 140, 250), Color.rgb(30, 96, 225), Color.rgb(18, 64, 170),
        radiusDp = 30f, bevelDp = 10f, stroke = Color.rgb(140, 200, 255))

fun creamCardBg(ctx: Context): LayerDrawable =
    bevelBg(ctx, Color.rgb(255, 252, 238), Color.rgb(255, 240, 205), Color.rgb(232, 205, 155),
        radiusDp = 24f, bevelDp = 5f)

fun plaqueBg(ctx: Context): LayerDrawable =
    bevelBg(ctx, GC.ORANGE_L, GC.ORANGE, GC.ORANGE_D, radiusDp = 22f, bevelDp = 7f,
        stroke = Color.rgb(255, 226, 140))

/** Bold game text with dark outline shadow. */
fun gameText(ctx: Context, s: String, size: Float, color: Int = Color.WHITE,
             gravity: Int = Gravity.CENTER, outline: Int = GC.NAVY): TextView {
    val t = TextView(ctx)
    t.text = s; t.textSize = size; t.setTextColor(color); t.gravity = gravity
    t.typeface = gameTypeface(ctx)
    t.setShadowLayer(ctx.dpF(2.2f), 0f, ctx.dpF(2f), outline)
    t.includeFontPadding = false
    return t
}

class ChunkyButton(ctx: Context) : Button(ctx) {
    init {
        typeface = gameTypeface(ctx)
        setTextColor(Color.WHITE)
        isAllCaps = false
        gravity = Gravity.CENTER
        setShadowLayer(ctx.dpF(2.2f), 0f, ctx.dpF(2f), GC.NAVY)
        includeFontPadding = false
    }
    fun colors(top: Int, bottom: Int, bevel: Int, radiusDp: Float = 18f, stroke: Int? = null) {
        background = bevelBg(context, top, bottom, bevel, radiusDp, 6f, stroke)
    }
    fun green() = colors(GC.GREEN_L, GC.GREEN, GC.GREEN_D, 20f, Color.rgb(210, 255, 150))
    fun blue() = colors(GC.BLUE_L, GC.BLUE, GC.BLUE_D, 18f, Color.rgb(170, 215, 255))
    fun orange() = colors(GC.ORANGE_L, GC.ORANGE, GC.ORANGE_D, 18f, Color.rgb(255, 230, 150))
    fun red() = colors(Color.rgb(255, 110, 100), GC.RED, GC.RED_D, 18f, Color.rgb(255, 190, 180))
    fun purple() = colors(Color.rgb(190, 120, 255), Color.rgb(140, 70, 235), Color.rgb(105, 45, 190),
        18f, Color.rgb(225, 195, 255))
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> animate().scaleX(0.94f).scaleY(0.94f).setDuration(60).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                animate().scaleX(1f).scaleY(1f).setDuration(120).start()
        }
        return super.onTouchEvent(event)
    }
}

/** Layered glossy logo: FIX-IT (yellow) / WORKSHOP (white), navy outline. */
class LogoView(ctx: Context, private val scaleF: Float = 1f) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tf = gameTypeface(ctx)
    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        setMeasuredDimension(w, (w * 0.52f * scaleF).toInt())
    }
    private fun drawWord(canvas: Canvas, word: String, cx: Float, baseline: Float,
                         size: Float, top: Int, bottom: Int) {
        paint.typeface = tf; paint.textSize = size; paint.textAlign = Paint.Align.CENTER
        // drop shadow layer
        paint.style = Paint.Style.FILL_AND_STROKE
        paint.strokeWidth = size * 0.30f; paint.strokeJoin = Paint.Join.ROUND
        paint.shader = null; paint.color = GC.DEEP
        canvas.drawText(word, cx, baseline + size * 0.10f, paint)
        // navy outline
        paint.color = GC.NAVY
        canvas.drawText(word, cx, baseline, paint)
        // gradient face
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(0f, baseline - size, 0f, baseline,
            top, bottom, Shader.TileMode.CLAMP)
        canvas.drawText(word, cx, baseline, paint)
        paint.shader = null
        // gloss highlight
        paint.color = Color.argb(90, 255, 255, 255)
        canvas.save()
        canvas.clipRect(0f, baseline - size, width.toFloat(), baseline - size * 0.55f)
        canvas.drawText(word, cx, baseline, paint)
        canvas.restore()
    }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val s1 = w * 0.30f * scaleF
        val s2 = w * 0.205f * scaleF
        drawWord(canvas, "FIX-IT", w / 2f, s1 * 0.98f, s1,
            Color.rgb(255, 224, 60), Color.rgb(255, 150, 0))
        drawWord(canvas, "WORKSHOP", w / 2f, s1 * 0.98f + s2 * 1.12f, s2,
            Color.WHITE, Color.rgb(190, 220, 255))
        // glossy screw dotting the I area
        drawScrewIcon(canvas, w * 0.665f, s1 * 0.30f, w * 0.045f, Color.rgb(240, 80, 160))
    }
}

/** Glossy 3D-style screw drawn on canvas. */
fun drawScrewIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int, angle: Float = -25f) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.save(); canvas.rotate(angle, cx, cy)
    // threaded shaft
    p.color = darken(color, 0.78f)
    val shaftW = r * 0.95f
    for (i in 0 until 4) {
        val y = cy + r * 0.55f + i * r * 0.42f
        val wHalf = shaftW / 2f * (1f - i * 0.13f)
        canvas.drawRoundRect(cx - wHalf, y, cx + wHalf, y + r * 0.34f, r * 0.16f, r * 0.16f, p)
    }
    // head dome
    p.shader = RadialGradient(cx - r * 0.35f, cy - r * 0.4f, r * 1.7f,
        lighten(color, 1.35f), darken(color, 0.82f), Shader.TileMode.CLAMP)
    canvas.drawCircle(cx, cy, r, p)
    p.shader = null
    p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.10f; p.color = darken(color, 0.62f)
    canvas.drawCircle(cx, cy, r * 0.96f, p)
    p.style = Paint.Style.FILL
    // cross slot
    p.color = darken(color, 0.55f)
    val cw = r * 0.30f; val cl = r * 1.15f
    canvas.drawRoundRect(cx - cl / 2, cy - cw / 2, cx + cl / 2, cy + cw / 2, cw / 2, cw / 2, p)
    canvas.drawRoundRect(cx - cw / 2, cy - cl / 2, cx + cw / 2, cy + cl / 2, cw / 2, cw / 2, p)
    // highlight
    p.color = Color.argb(150, 255, 255, 255)
    canvas.drawOval(cx - r * 0.72f, cy - r * 0.85f, cx - r * 0.05f, cy - r * 0.38f, p)
    canvas.restore()
}

fun darken(c: Int, f: Float): Int = Color.rgb(
    (Color.red(c) * f).toInt().coerceIn(0, 255),
    (Color.green(c) * f).toInt().coerceIn(0, 255),
    (Color.blue(c) * f).toInt().coerceIn(0, 255))

fun lighten(c: Int, f: Float): Int = Color.rgb(
    (Color.red(c) * f).toInt().coerceIn(0, 255),
    (Color.green(c) * f).toInt().coerceIn(0, 255),
    (Color.blue(c) * f).toInt().coerceIn(0, 255))

/** Drawn glossy game icons (no emoji, no flat glyphs). */
class IconView(ctx: Context, var kind: String, private val tint: Int = Color.WHITE) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f; val cy = h / 2f; val r = min(w, h) / 2f
        fun glossCircle(x: Float, y: Float, rad: Float, top: Int, bottom: Int) {
            p.shader = LinearGradient(0f, y - rad, 0f, y + rad, top, bottom, Shader.TileMode.CLAMP)
            p.style = Paint.Style.FILL; canvas.drawCircle(x, y, rad, p); p.shader = null
            p.color = Color.argb(130, 255, 255, 255)
            canvas.drawOval(x - rad * 0.62f, y - rad * 0.88f, x + rad * 0.25f, y - rad * 0.30f, p)
        }
        when (kind) {
            "coin" -> {
                glossCircle(cx, cy, r * 0.92f, Color.rgb(255, 224, 90), Color.rgb(245, 165, 0))
                p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.13f
                p.color = Color.rgb(205, 130, 0); canvas.drawCircle(cx, cy, r * 0.66f, p)
                p.style = Paint.Style.FILL; p.color = Color.rgb(255, 240, 170)
                drawStar(canvas, cx, cy, r * 0.42f, p)
            }
            "gear" -> {
                p.color = tint; p.style = Paint.Style.FILL
                for (i in 0 until 8) {
                    canvas.save(); canvas.rotate(i * 45f, cx, cy)
                    canvas.drawRoundRect(cx - r * 0.20f, cy - r * 0.98f, cx + r * 0.20f,
                        cy - r * 0.55f, r * 0.12f, r * 0.12f, p)
                    canvas.restore()
                }
                canvas.drawCircle(cx, cy, r * 0.68f, p)
                p.color = Color.argb(90, 255, 255, 255)
                canvas.drawOval(cx - r * 0.5f, cy - r * 0.62f, cx + r * 0.15f, cy - r * 0.22f, p)
                p.color = GC.BLUE_D; canvas.drawCircle(cx, cy, r * 0.30f, p)
                p.color = Color.rgb(170, 215, 255); canvas.drawCircle(cx, cy, r * 0.17f, p)
            }
            "pause" -> {
                p.color = tint; p.style = Paint.Style.FILL
                canvas.drawRoundRect(cx - r * 0.62f, cy - r * 0.72f, cx - r * 0.14f, cy + r * 0.72f, r * 0.2f, r * 0.2f, p)
                canvas.drawRoundRect(cx + r * 0.14f, cy - r * 0.72f, cx + r * 0.62f, cy + r * 0.72f, r * 0.2f, r * 0.2f, p)
            }
            "play" -> {
                p.color = tint; p.style = Paint.Style.FILL
                val path = Path()
                path.moveTo(cx - r * 0.45f, cy - r * 0.75f)
                path.lineTo(cx + r * 0.75f, cy)
                path.lineTo(cx - r * 0.45f, cy + r * 0.75f)
                path.close(); canvas.drawPath(path, p)
            }
            "hammer" -> {
                canvas.save(); canvas.rotate(38f, cx, cy)
                p.color = Color.rgb(180, 110, 55); p.style = Paint.Style.FILL
                canvas.drawRoundRect(cx - r * 0.17f, cy - r * 0.1f, cx + r * 0.17f, cy + r * 0.95f, r * 0.16f, r * 0.16f, p)
                p.shader = LinearGradient(0f, cy - r, 0f, cy, Color.rgb(230, 238, 248), Color.rgb(140, 155, 175), Shader.TileMode.CLAMP)
                canvas.drawRoundRect(cx - r * 0.85f, cy - r * 0.95f, cx + r * 0.85f, cy - r * 0.18f, r * 0.28f, r * 0.28f, p)
                p.shader = null
                p.color = Color.argb(140, 255, 255, 255)
                canvas.drawRoundRect(cx - r * 0.7f, cy - r * 0.88f, cx + r * 0.5f, cy - r * 0.58f, r * 0.14f, r * 0.14f, p)
                canvas.restore()
            }
            "shuffle" -> {
                drawScrewIcon(canvas, cx - r * 0.38f, cy - r * 0.42f, r * 0.42f, Color.rgb(240, 80, 160), -30f)
                drawScrewIcon(canvas, cx + r * 0.42f, cy - r * 0.30f, r * 0.42f, Color.rgb(40, 180, 240), 25f)
                p.color = Color.WHITE; p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.17f
                p.strokeCap = Paint.Cap.ROUND
                val arc = Path()
                arc.addArc(cx - r * 0.72f, cy + r * 0.05f, cx + r * 0.72f, cy + r * 0.95f, 15f, 150f)
                canvas.drawPath(arc, p)
                p.style = Paint.Style.FILL
                val ah = Path()
                ah.moveTo(cx - r * 0.86f, cy + r * 0.38f); ah.lineTo(cx - r * 0.42f, cy + r * 0.30f)
                ah.lineTo(cx - r * 0.62f, cy + r * 0.72f); ah.close(); canvas.drawPath(ah, p)
            }
            "box" -> {
                // chunky open box
                p.style = Paint.Style.FILL
                p.shader = LinearGradient(0f, cy - r, 0f, cy + r, Color.rgb(255, 190, 70), Color.rgb(240, 130, 10), Shader.TileMode.CLAMP)
                canvas.drawRoundRect(cx - r * 0.88f, cy - r * 0.25f, cx + r * 0.88f, cy + r * 0.85f, r * 0.22f, r * 0.22f, p)
                p.shader = null; p.color = Color.rgb(150, 85, 20)
                canvas.drawRoundRect(cx - r * 0.78f, cy - r * 0.42f, cx + r * 0.78f, cy - r * 0.05f, r * 0.16f, r * 0.16f, p)
                p.color = Color.rgb(255, 220, 140)
                canvas.drawRoundRect(cx - r * 0.92f, cy - r * 0.55f, cx + r * 0.92f, cy - r * 0.28f, r * 0.14f, r * 0.14f, p)
                drawScrewIcon(canvas, cx, cy - r * 0.52f, r * 0.34f, Color.rgb(50, 200, 120), 15f)
                p.color = Color.argb(120, 255, 255, 255)
                canvas.drawRoundRect(cx - r * 0.72f, cy + r * 0.02f, cx + r * 0.2f, cy + r * 0.30f, r * 0.14f, r * 0.14f, p)
            }
            "slot" -> {
                // tray with extra slot
                p.style = Paint.Style.FILL
                p.shader = LinearGradient(0f, cy, 0f, cy + r, Color.rgb(120, 200, 255), Color.rgb(40, 120, 235), Shader.TileMode.CLAMP)
                canvas.drawRoundRect(cx - r * 0.95f, cy + r * 0.05f, cx + r * 0.95f, cy + r * 0.72f, r * 0.24f, r * 0.24f, p)
                p.shader = null
                for (i in -1..1) {
                    p.color = Color.rgb(16, 52, 130)
                    canvas.drawCircle(cx + i * r * 0.58f, cy + r * 0.38f, r * 0.20f, p)
                    p.color = Color.rgb(190, 225, 255)
                    canvas.drawCircle(cx + i * r * 0.58f, cy + r * 0.34f, r * 0.11f, p)
                }
                drawScrewIcon(canvas, cx - r * 0.45f, cy - r * 0.48f, r * 0.36f, Color.rgb(240, 80, 160), -20f)
                // plus badge
                glossCircle(cx + r * 0.55f, cy - r * 0.45f, r * 0.40f, GC.GREEN_L, GC.GREEN)
                p.color = Color.WHITE
                canvas.drawRoundRect(cx + r * 0.55f - r * 0.22f, cy - r * 0.53f, cx + r * 0.55f + r * 0.22f, cy - r * 0.37f, r * 0.08f, r * 0.08f, p)
                canvas.drawRoundRect(cx + r * 0.47f, cy - r * 0.67f, cx + r * 0.63f, cy - r * 0.23f, r * 0.08f, r * 0.08f, p)
            }
            "home" -> {
                p.style = Paint.Style.FILL
                p.color = Color.rgb(240, 90, 70)
                val roof = Path()
                roof.moveTo(cx - r * 0.95f, cy - r * 0.05f); roof.lineTo(cx, cy - r * 0.95f)
                roof.lineTo(cx + r * 0.95f, cy - r * 0.05f); roof.close(); canvas.drawPath(roof, p)
                p.shader = LinearGradient(0f, cy, 0f, cy + r, Color.rgb(255, 226, 160), Color.rgb(255, 190, 90), Shader.TileMode.CLAMP)
                canvas.drawRoundRect(cx - r * 0.68f, cy - r * 0.08f, cx + r * 0.68f, cy + r * 0.88f, r * 0.14f, r * 0.14f, p)
                p.shader = null; p.color = Color.rgb(150, 85, 35)
                canvas.drawRoundRect(cx - r * 0.24f, cy + r * 0.25f, cx + r * 0.24f, cy + r * 0.88f, r * 0.2f, r * 0.2f, p)
                p.color = Color.rgb(120, 205, 255)
                canvas.drawCircle(cx, cy + r * 0.12f, r * 0.17f, p)
            }
            "map" -> {
                p.style = Paint.Style.FILL
                p.shader = LinearGradient(0f, cy - r, 0f, cy + r, Color.rgb(120, 235, 150), Color.rgb(45, 180, 95), Shader.TileMode.CLAMP)
                canvas.drawRoundRect(cx - r * 0.85f, cy - r * 0.75f, cx + r * 0.85f, cy + r * 0.75f, r * 0.24f, r * 0.24f, p)
                p.shader = null
                p.color = Color.WHITE; p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.16f
                p.strokeCap = Paint.Cap.ROUND; p.pathEffect = DashPathEffect(floatArrayOf(r * 0.22f, r * 0.20f), 0f)
                val path = Path()
                path.moveTo(cx - r * 0.55f, cy + r * 0.45f)
                path.cubicTo(cx - r * 0.1f, cy + r * 0.45f, cx - r * 0.45f, cy - r * 0.05f, cx, cy - r * 0.05f)
                path.cubicTo(cx + r * 0.45f, cy - r * 0.05f, cx + r * 0.15f, cy - r * 0.45f, cx + r * 0.52f, cy - r * 0.45f)
                canvas.drawPath(path, p); p.pathEffect = null
                p.style = Paint.Style.FILL; p.color = GC.RED
                canvas.drawCircle(cx + r * 0.52f, cy - r * 0.45f, r * 0.24f, p)
                p.color = Color.WHITE; canvas.drawCircle(cx + r * 0.52f, cy - r * 0.45f, r * 0.11f, p)
            }
            "shelf" -> {
                p.style = Paint.Style.FILL
                for (row in 0..1) {
                    val y = cy - r * 0.15f + row * r * 0.85f
                    p.color = Color.rgb(170, 105, 50)
                    canvas.drawRoundRect(cx - r * 0.92f, y, cx + r * 0.92f, y + r * 0.20f, r * 0.08f, r * 0.08f, p)
                }
                // radio + lamp mini
                p.color = Color.rgb(30, 180, 170)
                canvas.drawRoundRect(cx - r * 0.8f, cy - r * 0.72f, cx - r * 0.08f, cy - r * 0.18f, r * 0.14f, r * 0.14f, p)
                p.color = Color.rgb(255, 240, 200); canvas.drawCircle(cx - r * 0.58f, cy - r * 0.45f, r * 0.17f, p)
                p.color = GC.RED; canvas.drawCircle(cx - r * 0.26f, cy - r * 0.45f, r * 0.11f, p)
                p.color = Color.rgb(255, 190, 40)
                val lamp = Path()
                lamp.moveTo(cx + r * 0.28f, cy - r * 0.78f); lamp.lineTo(cx + r * 0.72f, cy - r * 0.78f)
                lamp.lineTo(cx + r * 0.86f, cy - r * 0.32f); lamp.lineTo(cx + r * 0.14f, cy - r * 0.32f)
                lamp.close(); canvas.drawPath(lamp, p)
                drawScrewIcon(canvas, cx - r * 0.45f, cy + r * 0.38f, r * 0.28f, Color.rgb(150, 90, 240), -20f)
                drawScrewIcon(canvas, cx + r * 0.35f, cy + r * 0.38f, r * 0.28f, Color.rgb(40, 180, 240), 20f)
            }
            "cart" -> {
                p.style = Paint.Style.FILL
                p.shader = LinearGradient(0f, cy - r, 0f, cy + r, Color.rgb(255, 170, 60), Color.rgb(245, 110, 10), Shader.TileMode.CLAMP)
                val basket = Path()
                basket.moveTo(cx - r * 0.75f, cy - r * 0.55f); basket.lineTo(cx + r * 0.85f, cy - r * 0.55f)
                basket.lineTo(cx + r * 0.62f, cy + r * 0.35f); basket.lineTo(cx - r * 0.48f, cy + r * 0.35f)
                basket.close(); canvas.drawPath(basket, p); p.shader = null
                p.color = Color.argb(150, 255, 255, 255); p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.11f
                for (i in -1..1) canvas.drawLine(cx + i * r * 0.42f, cy - r * 0.48f, cx + i * r * 0.34f, cy + r * 0.28f, p)
                p.style = Paint.Style.FILL; p.color = Color.rgb(90, 60, 40)
                canvas.drawCircle(cx - r * 0.35f, cy + r * 0.68f, r * 0.20f, p)
                canvas.drawCircle(cx + r * 0.45f, cy + r * 0.68f, r * 0.20f, p)
                drawScrewIcon(canvas, cx + r * 0.1f, cy - r * 0.72f, r * 0.30f, Color.rgb(240, 80, 160), 30f)
            }
            "lock" -> {
                p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.24f; p.color = Color.rgb(190, 200, 215)
                canvas.drawArc(cx - r * 0.42f, cy - r * 0.92f, cx + r * 0.42f, cy - r * 0.05f, 180f, 180f, false, p)
                p.style = Paint.Style.FILL
                p.shader = LinearGradient(0f, cy, 0f, cy + r, Color.rgb(255, 210, 70), Color.rgb(245, 155, 0), Shader.TileMode.CLAMP)
                canvas.drawRoundRect(cx - r * 0.62f, cy - r * 0.28f, cx + r * 0.62f, cy + r * 0.82f, r * 0.24f, r * 0.24f, p)
                p.shader = null; p.color = Color.rgb(140, 85, 0)
                canvas.drawCircle(cx, cy + r * 0.18f, r * 0.17f, p)
                canvas.drawRoundRect(cx - r * 0.08f, cy + r * 0.18f, cx + r * 0.08f, cy + r * 0.52f, r * 0.08f, r * 0.08f, p)
            }
            "star" -> {
                p.style = Paint.Style.FILL
                p.shader = LinearGradient(0f, cy - r, 0f, cy + r, Color.rgb(255, 230, 110), Color.rgb(255, 170, 0), Shader.TileMode.CLAMP)
                drawStar(canvas, cx, cy, r * 0.95f, p); p.shader = null
            }
            "x" -> {
                p.color = tint; p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.34f
                p.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(cx - r * 0.5f, cy - r * 0.5f, cx + r * 0.5f, cy + r * 0.5f, p)
                canvas.drawLine(cx + r * 0.5f, cy - r * 0.5f, cx - r * 0.5f, cy + r * 0.5f, p)
            }
            "check" -> {
                p.color = tint; p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.34f
                p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
                val path = Path()
                path.moveTo(cx - r * 0.62f, cy + r * 0.05f)
                path.lineTo(cx - r * 0.18f, cy + r * 0.55f)
                path.lineTo(cx + r * 0.68f, cy - r * 0.55f)
                canvas.drawPath(path, p)
            }
            "target" -> {
                p.style = Paint.Style.FILL
                glossCircle(cx, cy, r * 0.9f, Color.WHITE, Color.rgb(205, 225, 250))
                p.color = GC.RED; canvas.drawCircle(cx, cy, r * 0.62f, p)
                p.color = Color.WHITE; canvas.drawCircle(cx, cy, r * 0.40f, p)
                p.color = GC.RED; canvas.drawCircle(cx, cy, r * 0.20f, p)
            }
            "screw" -> drawScrewIcon(canvas, cx, cy - r * 0.25f, r * 0.62f, Color.rgb(240, 80, 160), -25f)
            "screw_gold" -> drawScrewIcon(canvas, cx, cy - r * 0.30f, r * 0.66f, Color.rgb(245, 175, 30), -18f)
            "screw_blue" -> drawScrewIcon(canvas, cx, cy - r * 0.30f, r * 0.60f, Color.rgb(40, 170, 240), 12f)
            "trophy" -> {
                p.style = Paint.Style.FILL
                p.shader = LinearGradient(0f, cy - r, 0f, cy + r, Color.rgb(255, 230, 110), Color.rgb(245, 160, 0), Shader.TileMode.CLAMP)
                canvas.drawRoundRect(cx - r * 0.55f, cy - r * 0.85f, cx + r * 0.55f, cy + r * 0.25f, r * 0.3f, r * 0.3f, p)
                p.shader = null; p.color = Color.rgb(245, 160, 0)
                p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.18f
                canvas.drawArc(cx - r * 0.95f, cy - r * 0.8f, cx - r * 0.3f, cy - r * 0.05f, 90f, 180f, false, p)
                canvas.drawArc(cx + r * 0.3f, cy - r * 0.8f, cx + r * 0.95f, cy - r * 0.05f, -90f, 180f, false, p)
                p.style = Paint.Style.FILL; p.color = Color.rgb(200, 120, 0)
                canvas.drawRoundRect(cx - r * 0.16f, cy + r * 0.25f, cx + r * 0.16f, cy + r * 0.62f, r * 0.08f, r * 0.08f, p)
                canvas.drawRoundRect(cx - r * 0.5f, cy + r * 0.62f, cx + r * 0.5f, cy + r * 0.88f, r * 0.1f, r * 0.1f, p)
                p.color = Color.WHITE; drawStar(canvas, cx, cy - r * 0.32f, r * 0.34f, p)
            }
            "speaker" -> {
                p.color = tint; p.style = Paint.Style.FILL
                val sp = Path()
                sp.moveTo(cx - r * 0.75f, cy - r * 0.28f); sp.lineTo(cx - r * 0.30f, cy - r * 0.28f)
                sp.lineTo(cx + r * 0.25f, cy - r * 0.78f); sp.lineTo(cx + r * 0.25f, cy + r * 0.78f)
                sp.lineTo(cx - r * 0.30f, cy + r * 0.28f); sp.lineTo(cx - r * 0.75f, cy + r * 0.28f)
                sp.close(); canvas.drawPath(sp, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.18f; p.strokeCap = Paint.Cap.ROUND
                canvas.drawArc(cx - r * 0.05f, cy - r * 0.55f, cx + r * 0.85f, cy + r * 0.55f, -55f, 110f, false, p)
                canvas.drawArc(cx + r * 0.12f, cy - r * 0.85f, cx + r * 1.25f, cy + r * 0.85f, -55f, 110f, false, p)
            }
            "music" -> {
                p.color = tint; p.style = Paint.Style.FILL
                canvas.drawOval(cx - r * 0.72f, cy + r * 0.28f, cx - r * 0.08f, cy + r * 0.82f, p)
                canvas.drawOval(cx + r * 0.18f, cy + r * 0.05f, cx + r * 0.82f, cy + r * 0.58f, p)
                canvas.drawRect(cx - r * 0.20f, cy - r * 0.78f, cx - r * 0.02f, cy + r * 0.55f, p)
                canvas.drawRect(cx + r * 0.68f, cy - r * 0.98f, cx + r * 0.86f, cy + r * 0.32f, p)
                val beam = Path()
                beam.moveTo(cx - r * 0.20f, cy - r * 0.78f); beam.lineTo(cx + r * 0.86f, cy - r * 0.98f)
                beam.lineTo(cx + r * 0.86f, cy - r * 0.58f); beam.lineTo(cx - r * 0.20f, cy - r * 0.38f)
                beam.close(); canvas.drawPath(beam, p)
            }
            "vibrate" -> {
                p.color = tint; p.style = Paint.Style.FILL
                canvas.drawRoundRect(cx - r * 0.38f, cy - r * 0.85f, cx + r * 0.38f, cy + r * 0.85f, r * 0.18f, r * 0.18f, p)
                p.color = GC.GREEN_D
                canvas.drawRoundRect(cx - r * 0.24f, cy - r * 0.62f, cx + r * 0.24f, cy + r * 0.45f, r * 0.1f, r * 0.1f, p)
                p.color = tint; canvas.drawCircle(cx, cy + r * 0.66f, r * 0.09f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.16f; p.strokeCap = Paint.Cap.ROUND
                for (side in listOf(-1f, 1f)) {
                    canvas.drawArc(cx + side * r * 0.55f - r * 0.35f, cy - r * 0.55f,
                        cx + side * r * 0.55f + r * 0.35f, cy + r * 0.55f,
                        if (side < 0) 115f else -65f, 130f, false, p)
                }
            }
            "sun" -> {
                p.color = Color.rgb(255, 170, 0); p.style = Paint.Style.STROKE
                p.strokeWidth = r * 0.20f; p.strokeCap = Paint.Cap.ROUND
                for (i in 0 until 8) {
                    val a = i * PI / 4
                    canvas.drawLine(cx + (cos(a) * r * 0.62f).toFloat(), cy + (sin(a) * r * 0.62f).toFloat(),
                        cx + (cos(a) * r * 0.92f).toFloat(), cy + (sin(a) * r * 0.92f).toFloat(), p)
                }
                glossCircle(cx, cy, r * 0.52f, Color.rgb(255, 230, 110), Color.rgb(255, 165, 0))
            }
            "moon" -> {
                p.color = Color.rgb(255, 230, 140); p.style = Paint.Style.FILL
                val moon = Path()
                moon.addCircle(cx, cy, r * 0.85f, Path.Direction.CW)
                val cut = Path(); cut.addCircle(cx + r * 0.45f, cy - r * 0.3f, r * 0.72f, Path.Direction.CW)
                moon.op(cut, Path.Op.DIFFERENCE)
                canvas.drawPath(moon, p)
                p.color = Color.WHITE; drawStar(canvas, cx + r * 0.55f, cy + r * 0.45f, r * 0.26f, p)
            }
            "theme" -> {
                // chunky book with screw emblem
                p.style = Paint.Style.FILL
                p.shader = LinearGradient(0f, cy - r, 0f, cy + r, Color.rgb(190, 120, 255), Color.rgb(130, 65, 225), Shader.TileMode.CLAMP)
                canvas.drawRoundRect(cx - r * 0.72f, cy - r * 0.88f, cx + r * 0.72f, cy + r * 0.88f, r * 0.22f, r * 0.22f, p)
                p.shader = null; p.color = Color.rgb(255, 220, 90)
                canvas.drawRoundRect(cx - r * 0.52f, cy - r * 0.68f, cx + r * 0.52f, cy + r * 0.68f, r * 0.16f, r * 0.16f, p)
                drawScrewIcon(canvas, cx, cy - r * 0.22f, r * 0.40f, Color.rgb(240, 80, 160), -20f)
                p.color = GC.RED
                val ribbon = Path()
                ribbon.moveTo(cx - r * 0.55f, cy + r * 0.88f); ribbon.lineTo(cx - r * 0.28f, cy + r * 0.88f)
                ribbon.lineTo(cx - r * 0.28f, cy + r * 0.55f); ribbon.lineTo(cx - r * 0.42f, cy + r * 0.68f)
                ribbon.lineTo(cx - r * 0.55f, cy + r * 0.55f); ribbon.close(); canvas.drawPath(ribbon, p)
            }
            else -> glossCircle(cx, cy, r * 0.8f, GC.BLUE_L, GC.BLUE)
        }
    }
    private fun drawStar(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val path = Path()
        for (i in 0 until 10) {
            val rad = if (i % 2 == 0) r else r * 0.48f
            val a = -PI / 2 + i * PI / 5
            val x = cx + (cos(a) * rad).toFloat(); val y = cy + (sin(a) * rad).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close(); canvas.drawPath(path, paint)
    }
}

/** Glossy progress bar with animated fill. */
class GameProgress(ctx: Context) : View(ctx) {
    var fraction: Float = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val r = h / 2f
        p.color = Color.argb(90, 8, 20, 60)
        canvas.drawRoundRect(0f, h * 0.16f, w, h, r, r, p)
        p.shader = LinearGradient(0f, 0f, 0f, h, Color.rgb(24, 64, 150), Color.rgb(14, 42, 110), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(0f, 0f, w, h * 0.88f, r, r, p); p.shader = null
        val fw = max(h, w * fraction)
        if (fraction > 0.01f) {
            canvas.save()
            val clip = Path(); clip.addRoundRect(RectF(0f, 0f, w, h * 0.88f), r, r, Path.Direction.CW)
            canvas.clipPath(clip)
            p.shader = LinearGradient(0f, 0f, 0f, h, GC.GREEN_L, GC.GREEN_D, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(0f, 0f, fw, h * 0.88f, r, r, p); p.shader = null
            p.color = Color.argb(140, 255, 255, 255)
            canvas.drawRoundRect(h * 0.25f, h * 0.10f, fw - h * 0.25f, h * 0.38f, r, r, p)
            canvas.restore()
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = h * 0.09f
        p.color = Color.argb(200, 190, 225, 255)
        canvas.drawRoundRect(p.strokeWidth / 2, p.strokeWidth / 2, w - p.strokeWidth / 2,
            h * 0.88f - p.strokeWidth / 2, r, r, p)
        p.style = Paint.Style.FILL
    }
}

/** Starburst badge behind an icon (booster tiles). */
class StarburstView(ctx: Context, private val fill: Int = Color.WHITE) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = min(width, height) / 2f
        val path = Path()
        val spikes = 12
        for (i in 0 until spikes * 2) {
            val rad = if (i % 2 == 0) r * 0.98f else r * 0.78f
            val a = i * PI / spikes - PI / 2
            val x = cx + (cos(a) * rad).toFloat(); val y = cy + (sin(a) * rad).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        p.color = Color.argb(70, 8, 20, 60)
        canvas.save(); canvas.translate(0f, r * 0.07f); canvas.drawPath(path, p); canvas.restore()
        p.shader = RadialGradient(cx, cy - r * 0.3f, r * 1.4f, Color.WHITE, fill, Shader.TileMode.CLAMP)
        canvas.drawPath(path, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.07f; p.color = GC.BLUE_L
        canvas.drawPath(path, p); p.style = Paint.Style.FILL
    }
}
