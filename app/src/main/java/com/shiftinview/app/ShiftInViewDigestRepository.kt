package com.shiftinview.app

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.util.TimeZone

interface ShiftInViewDigestDataSource {
    fun loadDigest(id: String, onResult: (ShiftInViewDigest?) -> Unit)
    fun loadDigests(onResult: (List<ShiftInViewDigest>) -> Unit)
    fun setPreferences(daily: Boolean, weekly: Boolean, localHour: Int, timeZone: String, onDone: (Boolean) -> Unit)
    fun loadPreferences(onResult: (ShiftInViewDigestPreferences) -> Unit)
}

class ShiftInViewFirebaseDigestDataSource(
    private val firebase: ShiftInViewFirebaseAccess = ShiftInViewFirebase,
) : ShiftInViewDigestDataSource {
    private fun uid(): String? = ShiftInViewSession.readableUid()

    override fun loadDigest(id: String, onResult: (ShiftInViewDigest?) -> Unit) {
        val userId = uid() ?: return onResult(null)
        if (id.isBlank()) return onResult(null)
        firebase.db.document("users/$userId/digests/$id").get()
            .addOnSuccessListener { onResult(if (it.exists()) toDigest(it) else null) }
            .addOnFailureListener { onResult(null) }
    }

    override fun loadDigests(onResult: (List<ShiftInViewDigest>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        firebase.db.collection("users/$userId/digests")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .get()
            .addOnSuccessListener { onResult(it.documents.map(::toDigest)) }
            .addOnFailureListener { onResult(emptyList()) }
    }

    override fun setPreferences(
        daily: Boolean,
        weekly: Boolean,
        localHour: Int,
        timeZone: String,
        onDone: (Boolean) -> Unit,
    ) {
        val userId = uid() ?: return onDone(false)
        val payload = mapOf(
            "uid" to userId,
            "dailyEnabled" to daily,
            "weeklyEnabled" to weekly,
            "localHour" to localHour.coerceIn(0, 23),
            "timeZone" to timeZone,
            "updatedAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp(),
        )
        val ref = firebase.db.document("digestSubscribers/$userId")
        if (ShiftInViewSession.isPreview()) { ref.set(payload, SetOptions.merge()); onDone(true) }
        else ref.set(payload, SetOptions.merge()).addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }

    override fun loadPreferences(onResult: (ShiftInViewDigestPreferences) -> Unit) {
        val userId = uid() ?: return onResult(ShiftInViewDigestPreferences())
        firebase.db.document("digestSubscribers/$userId").get()
            .addOnSuccessListener { document ->
                onResult(
                    ShiftInViewDigestPreferences(
                        dailyEnabled = document.getBoolean("dailyEnabled") == true,
                        weeklyEnabled = document.getBoolean("weeklyEnabled") == true,
                        localHour = (document.getLong("localHour") ?: 8).toInt().coerceIn(0, 23),
                        timeZone = document.getString("timeZone") ?: TimeZone.getDefault().id,
                    )
                )
            }
            .addOnFailureListener { onResult(ShiftInViewDigestPreferences()) }
    }

    private fun toDigest(document: DocumentSnapshot) = ShiftInViewDigest(
        id = document.id,
        kind = document.getString("kind") ?: "daily",
        title = document.getString("title") ?: "Shift",
        articleIds = strings(document.get("articleIds")),
        clusterIds = strings(document.get("clusterIds")),
        createdAt = document.getTimestamp("createdAt"),
    )

    private fun strings(value: Any?): List<String> =
        (value as? List<*>)?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotBlank) } ?: emptyList()
}

object ShiftInViewDigestRepository : ShiftInViewDigestDataSource {
    internal var dataSource: ShiftInViewDigestDataSource = ShiftInViewFirebaseDigestDataSource()

    override fun loadDigest(id: String, onResult: (ShiftInViewDigest?) -> Unit) = dataSource.loadDigest(id, onResult)
    override fun loadDigests(onResult: (List<ShiftInViewDigest>) -> Unit) = dataSource.loadDigests(onResult)
    override fun setPreferences(daily: Boolean, weekly: Boolean, localHour: Int, timeZone: String, onDone: (Boolean) -> Unit) =
        dataSource.setPreferences(daily, weekly, localHour, timeZone, onDone)
    override fun loadPreferences(onResult: (ShiftInViewDigestPreferences) -> Unit) = dataSource.loadPreferences(onResult)
}
