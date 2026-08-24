package com.shiftinview.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class ShiftInViewForesightRadarView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var rows: List<ShiftInViewTrend> = emptyList()
    fun bind(value: List<ShiftInViewTrend>) { rows = value.take(6); invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w=width.toFloat(); val h=height.toFloat(); if(w<=0||h<=0) return
        val cx=w/2f; val cy=h/2f; val radius=min(w,h)*.34f
        paint.style=Paint.Style.STROKE; paint.strokeWidth=2f; paint.color=Color.argb(55,80,100,150)
        repeat(4){ ring -> canvas.drawCircle(cx,cy,radius*(ring+1)/4f,paint) }
        val count=(rows.size.takeIf{it>=3}?:6)
        repeat(count){ i ->
            val a=(-Math.PI/2 + 2*Math.PI*i/count).toFloat()
            canvas.drawLine(cx,cy,cx+cos(a)*radius,cy+sin(a)*radius,paint)
        }
        if(rows.isNotEmpty()){
            val path=Path(); paint.style=Paint.Style.FILL; paint.color=Color.argb(60,70,95,220)
            rows.forEachIndexed{i,row->
                val a=(-Math.PI/2 + 2*Math.PI*i/rows.size).toFloat()
                val normalized=((row.momentum-0.7)/1.0).coerceIn(.18,.95).toFloat()
                val x=cx+cos(a)*radius*normalized; val y=cy+sin(a)*radius*normalized
                if(i==0) path.moveTo(x,y) else path.lineTo(x,y)
            }
            path.close(); canvas.drawPath(path,paint)
            paint.style=Paint.Style.STROKE; paint.strokeWidth=5f; paint.color=Color.rgb(67,88,210); canvas.drawPath(path,paint)
            paint.style=Paint.Style.FILL; paint.textSize=min(w,h)*.042f; paint.color=Color.DKGRAY
            rows.forEachIndexed{i,row->
                val a=(-Math.PI/2 + 2*Math.PI*i/rows.size).toFloat(); val rr=radius*1.18f
                val x=cx+cos(a)*rr; val y=cy+sin(a)*rr
                val label=row.displayName.take(12); canvas.drawText(label,x-paint.measureText(label)/2f,y,paint)
            }
        }
    }
}
