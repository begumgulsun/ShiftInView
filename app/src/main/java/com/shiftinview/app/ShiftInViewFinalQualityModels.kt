package com.shiftinview.app

import com.google.firebase.Timestamp

data class ShiftInViewEntityRelation(
    val id:String,
    val sourceEntity:String,
    val targetEntity:String,
    val relationType:String,
    val confidence:Double,
    val evidenceArticleIds:List<String>,
    val evidenceCount:Long,
    val firstSeenAt:Timestamp?,
    val lastSeenAt:Timestamp?,
    val validUntil:Timestamp?,
    val active:Boolean,
    )

data class ShiftInViewMarketObservation(
    val id:String,
    val clusterId:String,
    val assetSymbol:String,
    val assetName:String,
    val changePct:Double?,
    val windowLabel:String,
    val provider:String,
    val providerUrl:String,
    val observedAt:Timestamp?,
    val caveat:String,
    )
