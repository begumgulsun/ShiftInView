package com.shiftinview.app
import android.app.Activity
import android.os.Bundle
class ShiftInViewWatchlistDetailActivity:Activity(){override fun onCreate(s:Bundle?){super.onCreate(s)
val id=intent.getStringExtra("watchlistId")?:""
val(v,b)=ShiftInViewUi.detailScreen(this,"Watchlist","A focused high-signal feed.")
finishShiftScreen(v)
ShiftInViewWatchRepository.loadWatchlists{lists->val w=lists.firstOrNull{it.id==id}?:return@loadWatchlists
title=w.name
b.addView(ShiftInViewUi.section(this,w.name))
ShiftInViewWatchRepository.loadWatchlistFeed(w){it.forEach{x->ShiftInViewUi.addCard(b,ShiftInViewUi.clusterCard(this,x),this)}}}}}
