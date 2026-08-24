package com.shiftinview.app

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

object ShiftInViewFinalQualityRepository {
    private val db = ShiftInViewFirebase.db

    fun loadEntityRelations(
        label: String,
        onResult: (List<ShiftInViewEntityRelation>) -> Unit
    ) {
        if (label.isBlank()) return onResult(emptyList())

        val relations = linkedMapOf<String, ShiftInViewEntityRelation>()
        var pendingQueries = 2

        fun finishOneQuery() {
            pendingQueries -= 1
            if (pendingQueries == 0) {
                onResult(
                    relations.values
                        .sortedByDescending { it.confidence }
                        .take(40)
                )
            }
        }

        fun addDocuments(documents: List<DocumentSnapshot>) {
            documents.forEach { document ->
                val relation = toEntityRelation(document)
                relations[relation.id] = relation
            }
            finishOneQuery()
        }

        db.collection("entityRelations")
            .whereEqualTo("sourceEntity", label)
            .limit(30)
            .get()
            .addOnSuccessListener { addDocuments(it.documents) }
            .addOnFailureListener { finishOneQuery() }

        db.collection("entityRelations")
            .whereEqualTo("targetEntity", label)
            .limit(30)
            .get()
            .addOnSuccessListener { addDocuments(it.documents) }
            .addOnFailureListener { finishOneQuery() }
    }

    fun loadEntityMarketContext(
        label: String,
        onResult: (List<ShiftInViewMarketObservation>) -> Unit
    ) {
        if (label.isBlank()) return onResult(emptyList())
        db.collection("marketContext")
            .whereArrayContains("entities", label)
            .limit(30)
            .get()
            .addOnSuccessListener { snapshot ->
                onResult(
                    snapshot.documents
                        .map(::toMarketObservation)
                        .sortedByDescending { it.observedAt?.seconds ?: 0L }
                        .take(15)
                )
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    fun loadClusterMarketContext(
        clusterId: String,
        onResult: (List<ShiftInViewMarketObservation>) -> Unit
    ) {
        if (clusterId.isBlank()) return onResult(emptyList())
        db.collection("marketContext")
            .whereEqualTo("clusterId", clusterId)
            .limit(24)
            .get()
            .addOnSuccessListener { snapshot ->
                onResult(
                    snapshot.documents
                        .map(::toMarketObservation)
                        .sortedByDescending { it.observedAt?.seconds ?: 0L }
                        .take(12)
                )
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    private fun toEntityRelation(document: DocumentSnapshot) = ShiftInViewEntityRelation(
        id = document.id,
        sourceEntity = document.getString("sourceEntity").orEmpty(),
        targetEntity = document.getString("targetEntity").orEmpty(),
        relationType = document.getString("relationType") ?: "related_to",
        confidence = document.getDouble("confidence") ?: 0.0,
        evidenceArticleIds = strings(document.get("evidenceArticleIds")),
        evidenceCount = document.getLong("evidenceCount") ?: 0L,
        firstSeenAt = document.getTimestamp("firstSeenAt"),
        lastSeenAt = document.getTimestamp("lastSeenAt"),
        validUntil = document.getTimestamp("validUntil"),
        active = document.getBoolean("active") != false
    )

    private fun toMarketObservation(document: DocumentSnapshot) = ShiftInViewMarketObservation(
        id = document.id,
        clusterId = document.getString("clusterId").orEmpty(),
        assetSymbol = document.getString("assetSymbol").orEmpty(),
        assetName = document.getString("assetName").orEmpty(),
        changePct = document.getDouble("changePct"),
        windowLabel = document.getString("windowLabel").orEmpty(),
        provider = document.getString("provider").orEmpty(),
        providerUrl = document.getString("providerUrl").orEmpty(),
        observedAt = document.getTimestamp("observedAt"),
        caveat = document.getString("caveat").orEmpty()
    )

    private fun strings(value: Any?): List<String> = (value as? List<*>)
        ?.mapNotNull { item -> item?.toString()?.trim()?.takeIf(String::isNotBlank) }
        .orEmpty()
}
