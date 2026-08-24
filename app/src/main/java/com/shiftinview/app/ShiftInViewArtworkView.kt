package com.shiftinview.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/** Semantic editorial artwork used when a publisher image is unavailable. */
class ShiftInViewArtworkView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND }
    private var semantic = "technology"
    private var title = ""
    private var profileMode = false

    fun bind(topic: String?, eventType: String?, title: String?) {
        profileMode = false
        semantic = listOf(topic.orEmpty(), eventType.orEmpty(), title.orEmpty()).joinToString(" ").lowercase()
        this.title = title.orEmpty()
        invalidate()
    }

    fun bindProfile(theme: String?, displayName: String?) {
        profileMode = true
        semantic = listOf(theme.orEmpty(), displayName.orEmpty()).joinToString(" ").lowercase()
        title = displayName.orEmpty()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat(); if (w <= 0 || h <= 0) return
        val palette = paletteFor(semantic)
        paint.style = Paint.Style.FILL
        paint.color = palette.first
        canvas.drawRoundRect(RectF(0f, 0f, w, h), 28f, 28f, paint)

        // subtle grid gives the card an editorial/technical texture rather than a random block.
        paint.color = withAlpha(Color.WHITE, 24)
        paint.strokeWidth = 1f
        val step = min(w, h) / 7f
        var x = 0f
        while (x < w) { canvas.drawLine(x, 0f, x, h, paint); x += step }
        var y = 0f
        while (y < h) { canvas.drawLine(0f, y, w, y, paint); y += step }

        stroke.color = palette.second
        stroke.strokeWidth = min(w, h) * 0.028f
        paint.color = palette.second
        val cx = w * .72f; val cy = h * .48f; val s = min(w, h) * .24f
        when {
            semantic.contains("security") || semantic.contains("passkey") || semantic.contains("cyber") -> drawLock(canvas, cx, cy, s)
            semantic.contains("robot") -> drawRobot(canvas, cx, cy, s)
            semantic.contains("quantum") || semantic.contains("qubit") -> drawQuantum(canvas, cx, cy, s)
            semantic.contains("chip") || semantic.contains("semiconductor") || semantic.contains("accelerator") -> drawChip(canvas, cx, cy, s)
            semantic.contains("cloud") -> drawCloud(canvas, cx, cy, s)
            semantic.contains("display") || semantic.contains("device") || semantic.contains("xr") || semantic.contains("mixed reality") -> drawDevice(canvas, cx, cy, s)
            semantic.contains("space") || semantic.contains("orbit") -> drawSpace(canvas, cx, cy, s)
            semantic.contains("bio") || semantic.contains("protein") -> drawBiotech(canvas, cx, cy, s)
            semantic.contains("climate") || semantic.contains("battery") || semantic.contains("energy") || semantic.contains("sustain") -> drawClimate(canvas, cx, cy, s)
            semantic.contains("open source") || semantic.contains("developer") -> drawOpenSource(canvas, cx, cy, s)
            semantic.contains("mobility") || semantic.contains("autonomy") || semantic.contains("vehicle") -> drawMobility(canvas, cx, cy, s)
            semantic.contains("data") || semantic.contains("lineage") -> drawData(canvas, cx, cy, s)
            else -> drawAi(canvas, cx, cy, s)
        }

        if (profileMode) return
        paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        paint.textSize = min(w, h) * .105f
        paint.color = withAlpha(Color.WHITE, 235)
        val label = when {
            semantic.contains("security") || semantic.contains("cyber") -> "SECURITY"
            semantic.contains("robot") -> "ROBOTICS"
            semantic.contains("quantum") -> "QUANTUM"
            semantic.contains("chip") || semantic.contains("semiconductor") -> "CHIPS"
            semantic.contains("cloud") -> "CLOUD"
            semantic.contains("display") || semantic.contains("device") || semantic.contains("xr") -> "DEVICES / XR"
            semantic.contains("space") || semantic.contains("orbit") -> "SPACE"
            semantic.contains("bio") || semantic.contains("protein") -> "BIOTECH"
            semantic.contains("climate") || semantic.contains("battery") || semantic.contains("energy") -> "CLIMATE TECH"
            semantic.contains("open source") || semantic.contains("developer") -> "OPEN SOURCE"
            semantic.contains("mobility") || semantic.contains("autonomy") -> "MOBILITY"
            semantic.contains("data") || semantic.contains("lineage") -> "DATA"
            else -> "AI / TECH"
        }
        canvas.drawText(label, w * .07f, h * .80f, paint)
        paint.typeface = android.graphics.Typeface.DEFAULT
        paint.textSize = min(w, h) * .065f
        paint.color = withAlpha(Color.WHITE, 175)
        canvas.drawText("ShiftInView signal space", w * .07f, h * .91f, paint)
    }

    private fun drawAi(c: Canvas, cx: Float, cy: Float, s: Float) {
        val r = s * .72f
        c.drawRoundRect(RectF(cx-r, cy-r, cx+r, cy+r), s*.18f, s*.18f, stroke)
        repeat(3) { i ->
            val yy = cy-r + (i+1)*r*.5f
            c.drawCircle(cx-r*.35f, yy, s*.08f, paint); c.drawCircle(cx+r*.35f, yy, s*.08f, paint)
            c.drawLine(cx-r*.27f, yy, cx+r*.27f, yy, stroke)
        }
    }
    private fun drawLock(c: Canvas, cx: Float, cy: Float, s: Float) {
        val r=s*.72f
        c.drawRoundRect(RectF(cx-r, cy-s*.05f, cx+r, cy+r), s*.16f,s*.16f,stroke)
        c.drawArc(RectF(cx-r*.55f, cy-r, cx+r*.55f, cy+r*.1f), 180f, 180f, false, stroke)
        c.drawCircle(cx, cy+r*.28f, s*.09f, paint); c.drawLine(cx, cy+r*.36f, cx, cy+r*.56f, stroke)
    }
    private fun drawRobot(c: Canvas, cx: Float, cy: Float, s: Float) {
        val r=s*.72f
        c.drawRoundRect(RectF(cx-r,cy-r*.55f,cx+r,cy+r*.65f),s*.18f,s*.18f,stroke)
        c.drawCircle(cx-r*.35f,cy, s*.10f,paint); c.drawCircle(cx+r*.35f,cy,s*.10f,paint)
        c.drawLine(cx-r*.32f,cy+r*.38f,cx+r*.32f,cy+r*.38f,stroke)
        c.drawLine(cx,cy-r*.55f,cx,cy-r*.9f,stroke); c.drawCircle(cx,cy-r*.98f,s*.07f,paint)
    }
    private fun drawQuantum(c: Canvas, cx: Float, cy: Float, s: Float) {
        c.drawCircle(cx,cy,s*.10f,paint)
        repeat(3){ i -> c.save(); c.rotate(i*60f,cx,cy); c.drawOval(RectF(cx-s*.95f,cy-s*.34f,cx+s*.95f,cy+s*.34f),stroke); c.restore() }
    }
    private fun drawChip(c: Canvas, cx: Float, cy: Float, s: Float) {
        val r=s*.62f
        c.drawRoundRect(RectF(cx-r,cy-r,cx+r,cy+r),s*.12f,s*.12f,stroke)
        for(i in -2..2){ val d=i*s*.25f; c.drawLine(cx-r-s*.28f,cy+d,cx-r,cy+d,stroke); c.drawLine(cx+r,cy+d,cx+r+s*.28f,cy+d,stroke); c.drawLine(cx+d,cy-r-s*.28f,cx+d,cy-r,stroke); c.drawLine(cx+d,cy+r,cx+d,cy+r+s*.28f,stroke)}
        c.drawCircle(cx,cy,s*.20f,stroke)
    }
    private fun drawCloud(c: Canvas, cx: Float, cy: Float, s: Float) {
        c.drawCircle(cx-s*.42f,cy+s*.10f,s*.34f,stroke); c.drawCircle(cx,cy-s*.13f,s*.47f,stroke); c.drawCircle(cx+s*.46f,cy+s*.12f,s*.31f,stroke)
        c.drawLine(cx-s*.72f,cy+s*.35f,cx+s*.72f,cy+s*.35f,stroke)
    }
    private fun drawDevice(c: Canvas, cx: Float, cy: Float, s: Float) {
        c.drawRoundRect(RectF(cx-s*.72f,cy-s*.78f,cx+s*.72f,cy+s*.62f),s*.10f,s*.10f,stroke)
        c.drawLine(cx-s*.45f,cy+s*.85f,cx+s*.45f,cy+s*.85f,stroke); c.drawLine(cx,cy+s*.62f,cx,cy+s*.85f,stroke)
    }


    private fun drawSpace(c: Canvas, cx: Float, cy: Float, s: Float) {
        c.drawCircle(cx, cy, s * .32f, stroke)
        c.drawOval(RectF(cx-s*.95f, cy-s*.28f, cx+s*.95f, cy+s*.28f), stroke)
        c.drawLine(cx+s*.45f, cy-s*.55f, cx+s*.72f, cy-s*.82f, stroke)
        c.drawCircle(cx+s*.78f, cy-s*.88f, s*.07f, paint)
    }
    private fun drawBiotech(c: Canvas, cx: Float, cy: Float, s: Float) {
        for (i in 0..4) {
            val y = cy - s*.72f + i*s*.36f
            val dx = if (i % 2 == 0) s*.40f else s*.18f
            c.drawLine(cx-dx, y, cx+dx, y, stroke)
        }
        c.drawArc(RectF(cx-s*.65f, cy-s*.88f, cx+s*.1f, cy+s*.88f), -70f, 140f, false, stroke)
        c.drawArc(RectF(cx-s*.1f, cy-s*.88f, cx+s*.65f, cy+s*.88f), 110f, 140f, false, stroke)
    }
    private fun drawClimate(c: Canvas, cx: Float, cy: Float, s: Float) {
        c.drawOval(RectF(cx-s*.72f, cy-s*.25f, cx+s*.12f, cy+s*.72f), stroke)
        c.drawLine(cx-s*.45f, cy+s*.48f, cx+s*.48f, cy-s*.58f, stroke)
        c.drawLine(cx+s*.48f, cy-s*.58f, cx+s*.30f, cy-s*.28f, stroke)
        c.drawLine(cx+s*.48f, cy-s*.58f, cx+s*.18f, cy-s*.60f, stroke)
    }
    private fun drawOpenSource(c: Canvas, cx: Float, cy: Float, s: Float) {
        c.drawLine(cx-s*.72f, cy, cx-s*.25f, cy-s*.48f, stroke)
        c.drawLine(cx-s*.72f, cy, cx-s*.25f, cy+s*.48f, stroke)
        c.drawLine(cx+s*.72f, cy, cx+s*.25f, cy-s*.48f, stroke)
        c.drawLine(cx+s*.72f, cy, cx+s*.25f, cy+s*.48f, stroke)
        c.drawLine(cx+s*.18f, cy-s*.68f, cx-s*.18f, cy+s*.68f, stroke)
    }
    private fun drawMobility(c: Canvas, cx: Float, cy: Float, s: Float) {
        c.drawRoundRect(RectF(cx-s*.78f, cy-s*.16f, cx+s*.78f, cy+s*.42f), s*.12f, s*.12f, stroke)
        c.drawLine(cx-s*.46f, cy-s*.16f, cx-s*.18f, cy-s*.52f, stroke)
        c.drawLine(cx-s*.18f, cy-s*.52f, cx+s*.38f, cy-s*.52f, stroke)
        c.drawLine(cx+s*.38f, cy-s*.52f, cx+s*.58f, cy-s*.16f, stroke)
        c.drawCircle(cx-s*.45f, cy+s*.48f, s*.16f, stroke)
        c.drawCircle(cx+s*.45f, cy+s*.48f, s*.16f, stroke)
    }
    private fun drawData(c: Canvas, cx: Float, cy: Float, s: Float) {
        repeat(4) { i ->
            val y = cy - s*.62f + i*s*.42f
            c.drawRoundRect(RectF(cx-s*.72f, y, cx+s*.72f, y+s*.22f), s*.08f, s*.08f, stroke)
            c.drawCircle(cx-s*.50f, y+s*.11f, s*.045f, paint)
        }
    }

    private fun paletteFor(value: String): Pair<Int, Int> = when {
        value.contains("security") || value.contains("cyber") -> Color.rgb(18, 71, 86) to Color.rgb(99, 230, 210)
        value.contains("robot") -> Color.rgb(70, 42, 102) to Color.rgb(226, 181, 255)
        value.contains("quantum") -> Color.rgb(24, 48, 112) to Color.rgb(123, 187, 255)
        value.contains("chip") || value.contains("semiconductor") -> Color.rgb(81, 48, 18) to Color.rgb(255, 192, 91)
        value.contains("cloud") -> Color.rgb(25, 74, 122) to Color.rgb(164, 220, 255)
        value.contains("device") || value.contains("display") || value.contains("xr") -> Color.rgb(91, 35, 79) to Color.rgb(255, 154, 224)
        value.contains("space") || value.contains("orbit") -> Color.rgb(20, 33, 67) to Color.rgb(153, 196, 255)
        value.contains("bio") || value.contains("protein") -> Color.rgb(23, 75, 67) to Color.rgb(140, 240, 200)
        value.contains("climate") || value.contains("battery") || value.contains("energy") || value.contains("sustain") -> Color.rgb(24, 74, 50) to Color.rgb(188, 246, 159)
        value.contains("open source") || value.contains("developer") -> Color.rgb(38, 51, 71) to Color.rgb(131, 201, 255)
        value.contains("mobility") || value.contains("autonomy") -> Color.rgb(36, 50, 58) to Color.rgb(123, 220, 255)
        value.contains("data") || value.contains("lineage") -> Color.rgb(44, 45, 82) to Color.rgb(190, 194, 255)
        else -> Color.rgb(50, 39, 135) to Color.rgb(169, 166, 255)
    }

    private fun withAlpha(color: Int, alpha: Int): Int = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
}
