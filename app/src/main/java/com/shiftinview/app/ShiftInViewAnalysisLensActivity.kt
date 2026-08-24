package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

class ShiftInViewAnalysisLensActivity:Activity(){
 private lateinit var body:LinearLayout
 private var clusterId=""
 private var data:ShiftInViewAnalysisLenses?=null
 private val lenses=listOf("balanced" to "Balanced","opportunities" to "Opportunities","risks" to "Risks",
     "technical" to "Technical","business" to "Business","regulatory" to "Regulatory")
 override fun onCreate(s:Bundle?){super.onCreate(s)
 clusterId=intent.getStringExtra("clusterId").orEmpty()
 val(v,b)=ShiftInViewUi.detailScreen(this,"Analysis Lens","Balanced stays default. A lens changes evidence emphasis, not facts or ranking.")
 body=b
 finishShiftScreen(v)
 ShiftInViewOriginalityRepository.loadAnalysisLenses(clusterId){data=it
 render("balanced")}}
 private fun render(selected:String){body.removeAllViews()
val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
lenses.forEach{(key,label)->row.addView(ShiftInViewUi.quietButton(this,if(key==selected)"✓ ${ShiftInViewI18n.t(this,label)}" else ShiftInViewI18n.t(this,label)){render(key)})}
body.addView(HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false
addView(row)})
val d=data
if(d==null)return
val rows=d.lenses[selected].orEmpty()
if(rows.isEmpty())body.addView(ShiftInViewUi.bodyText(this,"No structured evidence is available for this lens.",
    true))else rows.forEach{x->body.addView(ShiftInViewUi.metricCard(this,x.sourceName.ifBlank{ShiftInViewI18n.t(this,
    "Evidence")},x.claim))}}
}
