package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.LinearLayout
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query

/** Lightweight collaboration audit trail. It records product actions, not private reading history. */
object ShiftInViewActivityLogRepository {
    data class Event(val id: String, val actorUid: String, val actorLabel: String, val kind: String, val label: String, val createdAt: Timestamp?)
    private val db get() = ShiftInViewFirebase.db
    private fun uid() = ShiftInViewSession.readableUid()
    private fun timestamp(): Any = if (ShiftInViewSession.isPreview()) Timestamp.now() else FieldValue.serverTimestamp()

    fun logCollection(ownerUid: String, collectionId: String, kind: String, label: String) {
        val actor = uid() ?: return
        if (ownerUid.isBlank() || collectionId.isBlank()) return
        ShiftInViewSocialRepository.loadMyProfile { profile ->
            val actorLabel = profile?.handle?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: profile?.displayName?.takeIf { it.isNotBlank() } ?: actor.take(12)
            db.collection("users/$ownerUid/collections/$collectionId/activity").add(mapOf(
                "actorUid" to actor, "actorLabel" to actorLabel, "kind" to kind.take(40), "label" to label.trim().take(240), "createdAt" to timestamp(),
            ))
        }
    }

    fun loadCollection(ownerUid: String, collectionId: String, done: (List<Event>) -> Unit) = load("users/$ownerUid/collections/$collectionId/activity", done)

    fun logRoom(ownerUid: String, roomId: String, kind: String, label: String) {
        val actor = uid() ?: return
        if (ownerUid.isBlank() || roomId.isBlank()) return
        ShiftInViewSocialRepository.loadMyProfile { profile ->
            val actorLabel = profile?.handle?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: profile?.displayName?.takeIf { it.isNotBlank() } ?: actor.take(12)
            db.collection("users/$ownerUid/researchRooms/$roomId/activity").add(mapOf(
                "actorUid" to actor, "actorLabel" to actorLabel, "kind" to kind.take(40), "label" to label.trim().take(240), "createdAt" to timestamp(),
            ))
        }
    }

    fun loadRoom(ownerUid: String, roomId: String, done: (List<Event>) -> Unit) = load("users/$ownerUid/researchRooms/$roomId/activity", done)

    private fun load(path: String, done: (List<Event>) -> Unit) {
        db.collection(path).orderBy("createdAt", Query.Direction.DESCENDING).limit(100).get()
            .addOnSuccessListener { snap -> done(snap.documents.map { d -> Event(d.id, d.getString("actorUid").orEmpty(), d.getString("actorLabel").orEmpty(), d.getString("kind").orEmpty(), d.getString("label").orEmpty(), d.getTimestamp("createdAt")) }) }
            .addOnFailureListener { done(emptyList()) }
    }
}

class ShiftInViewCollectionActivityLogActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = ShiftInViewProductCopy
        val ownerUid = intent.getStringExtra("ownerUid").orEmpty().ifBlank { ShiftInViewSession.readableUid().orEmpty() }
        val collectionId = intent.getStringExtra("collectionId").orEmpty()
        val name = intent.getStringExtra("collectionName").orEmpty()
        val (root, body) = ShiftInViewUi.detailScreen(this, c.text(this,"Collection activity","Koleksiyon aktivitesi"), name)
        finishShiftScreen(root)
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; body.addView(host)
        ShiftInViewActivityLogRepository.loadCollection(ownerUid, collectionId) { rows ->
            if (rows.isEmpty()) host.addView(ShiftInViewUi.emptyState(this, c.text(this,"No activity yet","Henüz aktivite yok"), c.text(this,"Adds, removals and collaboration changes will appear here.","Ekleme, çıkarma ve ortak çalışma değişiklikleri burada görünür.")))
            rows.forEach { e ->
                val title = when (e.kind) {
                    "collection_created" -> c.text(this,"Collection created","Koleksiyon oluşturuldu")
                    "item_added" -> c.text(this,"Development added","Gelişme eklendi")
                    "item_removed" -> c.text(this,"Development removed","Gelişme çıkarıldı")
                    "collaborator_added" -> c.text(this,"Collaborator added","Ortak çalışan eklendi")
                    "collaborator_removed" -> c.text(this,"Collaborator removed","Ortak çalışan çıkarıldı")
                    "settings_updated" -> c.text(this,"Collection updated","Koleksiyon güncellendi")
                    else -> c.text(this,"Collection activity","Koleksiyon aktivitesi")
                }
                ShiftInViewUi.addCard(host, ShiftInViewUi.sectionCard(this, title, "${e.actorLabel} • ${e.label} • ${ShiftInViewUi.relativeTime(this, e.createdAt?.toDate()?.time)}"), this)
            }
        }
    }
}

class ShiftInViewResearchRoomActivityLogActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = ShiftInViewProductCopy
        val ownerUid = intent.getStringExtra("ownerUid").orEmpty(); val roomId = intent.getStringExtra("roomId").orEmpty(); val name = intent.getStringExtra("roomName").orEmpty()
        val (root, body) = ShiftInViewUi.detailScreen(this, c.text(this,"Research activity","Araştırma aktivitesi"), name)
        finishShiftScreen(root)
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; body.addView(host)
        ShiftInViewActivityLogRepository.loadRoom(ownerUid, roomId) { rows ->
            if (rows.isEmpty()) host.addView(ShiftInViewUi.emptyState(this, c.text(this,"No activity yet","Henüz aktivite yok"), c.text(this,"Evidence and collaboration changes will appear here.","Kanıt ve ortak çalışma değişiklikleri burada görünür.")))
            rows.forEach { e ->
                val title = when (e.kind) {
                    "room_created" -> c.text(this,"Research room created","Araştırma odası oluşturuldu")
                    "evidence_added" -> c.text(this,"Evidence added","Kanıt eklendi")
                    "evidence_removed" -> c.text(this,"Evidence removed","Kanıt çıkarıldı")
                    "collaborators_updated" -> c.text(this,"Collaborators updated","Ortak çalışanlar güncellendi")
                    "room_updated" -> c.text(this,"Room updated","Oda güncellendi")
                    else -> c.text(this,"Research activity","Araştırma aktivitesi")
                }
                ShiftInViewUi.addCard(host, ShiftInViewUi.sectionCard(this, title, "${e.actorLabel} • ${e.label} • ${ShiftInViewUi.relativeTime(this, e.createdAt?.toDate()?.time)}"), this)
            }
        }
    }
}
