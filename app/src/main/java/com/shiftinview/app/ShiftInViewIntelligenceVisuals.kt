package com.shiftinview.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

class ShiftInViewSparklineView(context:Context):View(context){
    var values:List<Long> = emptyList()
    set(v){field=v
    invalidate()}
    private val line=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeWidth=4f
    style=Paint.Style.STROKE
    color=0xff3058d6.toInt()
    strokeCap=Paint.Cap.ROUND
    strokeJoin=Paint.Join.ROUND}
    private val base=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeWidth=2f
    color=0x22000000}
    override fun onMeasure(w:Int,h:Int){setMeasuredDimension(MeasureSpec.getSize(w),96)}
    override fun onDraw(c:Canvas){super.onDraw(c)
    c.drawLine(0f,height-12f,width.toFloat(),height-12f,base)
    if(values.size<2)return
val max=(values.maxOrNull()?:1L).coerceAtLeast(1).toFloat()
val step=width.toFloat()/(values.size-1)
val path=android.graphics.Path()
values.forEachIndexed{i,v->val x=i*step
val y=(height-18f)-(v/max)*(height-30f)
if(i==0)path.moveTo(x,y)else path.lineTo(x,y)}
c.drawPath(path,line)}
}
