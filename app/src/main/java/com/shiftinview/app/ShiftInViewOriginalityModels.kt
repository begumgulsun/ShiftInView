package com.shiftinview.app

import com.google.firebase.Timestamp

data class ShiftInViewEchoChain(val rootDomain:String,val members:List<String>,val memberCount:Long)
data class ShiftInViewSourceIndependence(val totalSources:Long,val independentChains:Long,val echoRatio:Double,
    val attributionCoverage:Double,val confidence:String,val chains:List<ShiftInViewEchoChain>)
data class ShiftInViewCommitment(val id:String,val subject:String,val category:String,val statement:String,
    val initialTargetDate:String,val previousTargetDate:String,val currentTargetDate:String,val status:String,
    val gapDays:Long?,val direction:String,val updatedAt:Timestamp?)
data class ShiftInViewPersistence(val status:String,val score:Double,val activeWeeks:Long,val explanation:String,val weeklyCounts:List<Long>)
data class ShiftInViewImpactEdge(val id:String,val from:String,val to:String,val relation:String,val confidence:Double,val evidenceArticleIds:List<String>)
data class ShiftInViewOpenQuestion(val id:String,val question:String,val status:String,val firstSeenArticleId:String,val resolvedByArticleId:String,val updatedAt:Timestamp?)

data class ShiftInViewClaimMutation(
    val id:String,
    val fromClaim:String,
    val toClaim:String,
    val changeTypes:List<String>,
    val confidence:Double,
    val fromSourceName:String,
    val sourceName:String,
    val createdAt:Timestamp?
    )

data class ShiftInViewInformationYield(
    val articleCount:Long,
    val claimOccurrences:Long,
    val uniqueNovelClaims:Long,
    val independentChains:Long,
    val score:Double,
    val label:String,
    val estimatedNoiseRatio:Double,
    val articlesPerNewFact:Double?,
    val explanation:String
    )

data class ShiftInViewKnowledgeFreshness(
    val id:String,
    val claim:String,
    val status:String,
    val freshnessScore:Double?,
    val timeSensitive:Boolean,
    val validUntil:String,
    val lastEvidenceAt:Timestamp?,
    val updatedAt:Timestamp?
    )


data class ShiftInViewAttentionInformationGap(
    val articleCount:Long,
    val attentionScore:Double,
    val informationScore:Double,
    val gap:Double,
    val label:String,
    val explanation:String,
    val whatWouldChangeAssessment:List<String>,
    val caveat:String
    )

data class ShiftInViewAsOfSnapshot(
    val id:String,
    val title:String,
    val eventType:String,
    val signalScore:Double,
    val sourceCount:Long,
    val agreementStatus:String,
    val independentChains:Long,
    val echoRatio:Double,
    val informationYieldScore:Double,
    val informationYieldLabel:String,
    val estimatedNoiseRatio:Double,
    val attentionGap:Double,
    val attentionLabel:String,
    val persistenceStatus:String,
    val persistenceScore:Double,
    val openQuestions:Long,
    val capturedAt:Timestamp?,
    val triggerArticlePublishedAt:Timestamp?
    )


data class ShiftInViewNarrativeTransition(val from:String,val to:String,val fromSourceName:String,val toSourceName:String)
data class ShiftInViewNarrativeEvolution(val status:String,val dominantFrames:List<Pair<String,Long>>,val transitions:List<ShiftInViewNarrativeTransition>,val caveat:String)
data class ShiftInViewEvidenceGap(val type:String,val severity:String,val explanation:String,val whatCouldCloseGap:String)
data class ShiftInViewSurpriseAudit(val status:String,val expected:String,val observed:String,val divergence:String,
    val gapDays:Long?,val priorSignals:List<String>,val missingEvidence:List<String>,val whatWouldHaveReducedSurprise:List<String>,
    val caveat:String)
data class ShiftInViewAnalysisEvidence(val claim:String,val articleId:String,val sourceName:String)
data class ShiftInViewAnalysisLenses(val defaultLens:String,val lenses:Map<String,List<ShiftInViewAnalysisEvidence>>,val caveat:String)


data class ShiftInViewLongitudinalComparison(val currentClaim:String,val previousClaim:String,val previousArticleId:String,
    val previousClusterId:String,val previousSourceName:String,val similarity:Double,val changeTypes:List<String>,
    val contradiction:Boolean,val confidence:Double)
data class ShiftInViewLongitudinalConsistency(val status:String,val comparisons:List<ShiftInViewLongitudinalComparison>,
    val contradictions:List<ShiftInViewLongitudinalComparison>,val caveat:String)
data class ShiftInViewHypothesis(val id:String,val label:String,val evidenceFor:List<String>,val evidenceAgainst:List<String>,val confidence:Double,val status:String)
data class ShiftInViewAlternativeExplanations(val status:String,val hypotheses:List<ShiftInViewHypothesis>,val caveat:String)
data class ShiftInViewTrajectoryBreak(val status:String,val breakDetected:Boolean,val reasons:List<String>,val magnitude:Double,val caveat:String)
data class ShiftInViewWatchQuestion(val id:String,val type:String,val label:String,val question:String,val status:String,val createdAt:Timestamp?)
data class ShiftInViewWatchEvidence(val id:String,val clusterId:String,val stance:String,val note:String,val createdAt:Timestamp?)
