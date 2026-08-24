package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.util.UUID

/** Collaborative research, forecasting and claim/evidence tools retained across product generations. */
data class ShiftInViewResearchRoom(
    val id: String,
    val ownerUid: String,
    val name: String,
    val question: String,
    val description: String,
    val collaboratorUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

data class ShiftInViewResearchEvidence(
    val id: String,
    val clusterId: String,
    val title: String,
    val role: String,
    val note: String,
    val addedBy: String,
    val createdAt: Timestamp? = null,
)

data class ShiftInViewPersonalForecast(
    val id: String,
    val question: String,
    val probability: Int,
    val targetDate: String,
    val rationale: String,
    val status: String = "open",
    val resolvedOutcome: Boolean? = null,
    val brierScore: Double? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

data class ShiftInViewClaimMap(
    val id: String,
    val claim: String,
    val notes: String,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

data class ShiftInViewClaimEvidence(
    val id: String,
    val clusterId: String,
    val title: String,
    val role: String,
    val note: String,
    val createdAt: Timestamp? = null,
)

object ShiftInViewHistoricalRepository {
    private val db get() = ShiftInViewFirebase.db
    private fun uid(): String? = ShiftInViewSession.readableUid()
    private fun now() = Timestamp.now()

    private fun deleteCollectionInBatches(path: String, batchSize: Long = 250L, done: (Boolean) -> Unit) {
        db.collection(path).limit(batchSize).get().addOnCompleteListener { task ->
            if (!task.isSuccessful) return@addOnCompleteListener done(false)
            val docs = task.result?.documents.orEmpty()
            if (docs.isEmpty()) return@addOnCompleteListener done(true)
            val batch = db.batch()
            docs.forEach { batch.delete(it.reference) }
            batch.commit().addOnCompleteListener { commit ->
                if (!commit.isSuccessful) done(false) else deleteCollectionInBatches(path, batchSize, done)
            }
        }
    }

    fun createRoom(name: String, question: String, description: String, done: (Boolean, String) -> Unit) {
        val userId = uid() ?: return done(false, "")
        val id = UUID.randomUUID().toString()
        db.document("users/$userId/researchRooms/$id").set(mapOf(
            "ownerUid" to userId,
            "name" to name.trim().take(100),
            "question" to question.trim().take(400),
            "description" to description.trim().take(1200),
            "collaboratorUids" to emptyList<String>(),
            "createdAt" to now(),
            "updatedAt" to now(),
        )).addOnCompleteListener {
            val ok = it.isSuccessful || ShiftInViewSession.isPreview()
            if (ok) ShiftInViewActivityLogRepository.logRoom(userId, id, "room_created", name.trim().take(100))
            done(ok, id)
        }
    }

    fun loadMyRooms(done: (List<ShiftInViewResearchRoom>) -> Unit) {
        val userId = uid() ?: return done(emptyList())
        db.collection("users/$userId/researchRooms").orderBy("updatedAt", Query.Direction.DESCENDING).limit(100).get()
            .addOnSuccessListener { own ->
                val ownRows = own.documents.map(::room)
                if (ShiftInViewSession.isPreview()) return@addOnSuccessListener done(ownRows)
                db.collectionGroup("researchRooms").whereArrayContains("collaboratorUids", userId).limit(100).get()
                    .addOnSuccessListener { shared ->
                        done((ownRows + shared.documents.map(::room)).distinctBy { "${it.ownerUid}/${it.id}" }.sortedByDescending { it.updatedAt?.seconds ?: 0L })
                    }.addOnFailureListener { done(ownRows) }
            }.addOnFailureListener { done(emptyList()) }
    }

    fun updateRoom(room: ShiftInViewResearchRoom, collaboratorUids: List<String> = room.collaboratorUids, done: (Boolean) -> Unit = {}) {
        val me = uid() ?: return done(false)
        val payload = mutableMapOf<String, Any>(
            "name" to room.name.trim().take(100),
            "question" to room.question.trim().take(400),
            "description" to room.description.trim().take(1200),
            "updatedAt" to now(),
        )
        if (me == room.ownerUid) payload["collaboratorUids"] = collaboratorUids.distinct().filter { it != room.ownerUid }.take(20)
        db.document("users/${room.ownerUid}/researchRooms/${room.id}").set(payload, SetOptions.merge())
            .addOnCompleteListener {
                val ok = it.isSuccessful || ShiftInViewSession.isPreview()
                if (ok) ShiftInViewActivityLogRepository.logRoom(room.ownerUid, room.id, if (collaboratorUids != room.collaboratorUids) "collaborators_updated" else "room_updated", room.name)
                done(ok)
            }
    }

    fun deleteRoom(room: ShiftInViewResearchRoom, done: (Boolean) -> Unit = {}) {
        if (uid() != room.ownerUid) return done(false)
        val evidencePath = "users/${room.ownerUid}/researchRooms/${room.id}/evidence"
        deleteCollectionInBatches(evidencePath) evidence@ { evidenceDeleted ->
            if (!evidenceDeleted) return@evidence done(false)
            deleteCollectionInBatches("users/${room.ownerUid}/researchRooms/${room.id}/activity") activity@ { activityDeleted ->
                if (!activityDeleted) return@activity done(false)
                db.document("users/${room.ownerUid}/researchRooms/${room.id}").delete()
                    .addOnCompleteListener { done(it.isSuccessful || ShiftInViewSession.isPreview()) }
            }
        }
    }

    fun addRoomEvidence(room: ShiftInViewResearchRoom, clusterId: String, title: String, role: String, note: String, done: (Boolean) -> Unit = {}) {
        val me = uid() ?: return done(false)
        val id = UUID.randomUUID().toString()
        db.document("users/${room.ownerUid}/researchRooms/${room.id}/evidence/$id").set(mapOf(
            "clusterId" to clusterId.trim().take(240),
            "title" to title.trim().take(240),
            "role" to (role.takeIf { it in setOf("supporting", "challenging", "context") } ?: "context"),
            "note" to note.trim().take(1000),
            "addedBy" to me,
            "createdAt" to now(),
        )).addOnCompleteListener {
            val ok = it.isSuccessful || ShiftInViewSession.isPreview()
            if (ok) ShiftInViewActivityLogRepository.logRoom(room.ownerUid, room.id, "evidence_added", title)
            done(ok)
        }
    }

    fun loadRoomEvidence(room: ShiftInViewResearchRoom, done: (List<ShiftInViewResearchEvidence>) -> Unit) {
        db.collection("users/${room.ownerUid}/researchRooms/${room.id}/evidence").orderBy("createdAt", Query.Direction.DESCENDING).limit(200).get()
            .addOnSuccessListener { snap -> done(snap.documents.map(::roomEvidence)) }.addOnFailureListener { done(emptyList()) }
    }

    fun deleteRoomEvidence(room: ShiftInViewResearchRoom, evidenceId: String, done: (Boolean) -> Unit = {}) {
        db.document("users/${room.ownerUid}/researchRooms/${room.id}/evidence/$evidenceId").delete()
            .addOnCompleteListener {
                val ok = it.isSuccessful || ShiftInViewSession.isPreview()
                if (ok) ShiftInViewActivityLogRepository.logRoom(room.ownerUid, room.id, "evidence_removed", evidenceId)
                done(ok)
            }
    }

    fun saveForecast(question: String, probability: Int, targetDate: String, rationale: String, done: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return done(false)
        val id = UUID.randomUUID().toString()
        db.document("users/$userId/forecastLedger/$id").set(mapOf(
            "question" to question.trim().take(400),
            "probability" to probability.coerceIn(1, 99),
            "targetDate" to targetDate.trim().take(40),
            "rationale" to rationale.trim().take(1600),
            "status" to "open",
            "resolvedOutcome" to null,
            "brierScore" to null,
            "createdAt" to now(),
            "updatedAt" to now(),
        )).addOnCompleteListener { done(it.isSuccessful || ShiftInViewSession.isPreview()) }
    }

    fun loadForecasts(done: (List<ShiftInViewPersonalForecast>) -> Unit) {
        val userId = uid() ?: return done(emptyList())
        db.collection("users/$userId/forecastLedger").orderBy("updatedAt", Query.Direction.DESCENDING).limit(150).get()
            .addOnSuccessListener { snap -> done(snap.documents.map(::forecast)) }.addOnFailureListener { done(emptyList()) }
    }

    fun resolveForecast(forecast: ShiftInViewPersonalForecast, occurred: Boolean, done: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return done(false)
        val p = forecast.probability / 100.0
        val outcome = if (occurred) 1.0 else 0.0
        val brier = (p - outcome) * (p - outcome)
        db.document("users/$userId/forecastLedger/${forecast.id}").set(mapOf(
            "status" to "resolved",
            "resolvedOutcome" to occurred,
            "brierScore" to brier,
            "resolvedAt" to now(),
            "updatedAt" to now(),
        ), SetOptions.merge()).addOnCompleteListener { done(it.isSuccessful || ShiftInViewSession.isPreview()) }
    }

    fun deleteForecast(id: String, done: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return done(false)
        db.document("users/$userId/forecastLedger/$id").delete().addOnCompleteListener { done(it.isSuccessful || ShiftInViewSession.isPreview()) }
    }

    fun saveClaimMap(claim: String, notes: String, mapId: String = "", done: (Boolean, String) -> Unit) {
        val userId = uid() ?: return done(false, "")
        val id = mapId.ifBlank { UUID.randomUUID().toString() }
        val ref = db.document("users/$userId/claimMaps/$id")
        ref.get().addOnCompleteListener { old ->
            ref.set(mapOf(
                "claim" to claim.trim().take(600), "notes" to notes.trim().take(1600),
                "createdAt" to (old.result?.getTimestamp("createdAt") ?: now()), "updatedAt" to now(),
            ), SetOptions.merge()).addOnCompleteListener { done(it.isSuccessful || ShiftInViewSession.isPreview(), id) }
        }
    }

    fun loadClaimMaps(done: (List<ShiftInViewClaimMap>) -> Unit) {
        val userId = uid() ?: return done(emptyList())
        db.collection("users/$userId/claimMaps").orderBy("updatedAt", Query.Direction.DESCENDING).limit(100).get()
            .addOnSuccessListener { snap -> done(snap.documents.map(::claimMap)) }.addOnFailureListener { done(emptyList()) }
    }

    fun deleteClaimMap(mapId: String, done: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return done(false)
        val evidencePath = "users/$userId/claimMaps/$mapId/evidence"
        deleteCollectionInBatches(evidencePath) { evidenceDeleted ->
            if (!evidenceDeleted) return@deleteCollectionInBatches done(false)
            db.document("users/$userId/claimMaps/$mapId").delete()
                .addOnCompleteListener { done(it.isSuccessful || ShiftInViewSession.isPreview()) }
        }
    }

    fun addClaimEvidence(mapId: String, clusterId: String, title: String, role: String, note: String, done: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return done(false)
        val id = UUID.randomUUID().toString()
        db.document("users/$userId/claimMaps/$mapId/evidence/$id").set(mapOf(
            "clusterId" to clusterId.trim().take(240), "title" to title.trim().take(240),
            "role" to (role.takeIf { it in setOf("supporting", "challenging", "context") } ?: "context"),
            "note" to note.trim().take(1000), "createdAt" to now(),
        )).addOnCompleteListener { done(it.isSuccessful || ShiftInViewSession.isPreview()) }
    }

    fun loadClaimEvidence(mapId: String, done: (List<ShiftInViewClaimEvidence>) -> Unit) {
        val userId = uid() ?: return done(emptyList())
        db.collection("users/$userId/claimMaps/$mapId/evidence").orderBy("createdAt", Query.Direction.DESCENDING).limit(200).get()
            .addOnSuccessListener { snap -> done(snap.documents.map(::claimEvidence)) }.addOnFailureListener { done(emptyList()) }
    }

    fun deleteClaimEvidence(mapId: String, evidenceId: String, done: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return done(false)
        db.document("users/$userId/claimMaps/$mapId/evidence/$evidenceId").delete().addOnCompleteListener { done(it.isSuccessful || ShiftInViewSession.isPreview()) }
    }

    private fun room(d: DocumentSnapshot) = ShiftInViewResearchRoom(
        d.id, d.getString("ownerUid").orEmpty(), d.getString("name").orEmpty(), d.getString("question").orEmpty(), d.getString("description").orEmpty(),
        (d.get("collaboratorUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(), d.getTimestamp("createdAt"), d.getTimestamp("updatedAt"),
    )
    private fun roomEvidence(d: DocumentSnapshot) = ShiftInViewResearchEvidence(
        d.id, d.getString("clusterId").orEmpty(), d.getString("title").orEmpty(), d.getString("role") ?: "context", d.getString("note").orEmpty(), d.getString("addedBy").orEmpty(), d.getTimestamp("createdAt"),
    )
    private fun forecast(d: DocumentSnapshot) = ShiftInViewPersonalForecast(
        d.id, d.getString("question").orEmpty(), (d.getLong("probability") ?: 50L).toInt(), d.getString("targetDate").orEmpty(), d.getString("rationale").orEmpty(),
        d.getString("status") ?: "open", d.getBoolean("resolvedOutcome"), d.getDouble("brierScore"), d.getTimestamp("createdAt"), d.getTimestamp("updatedAt"),
    )
    private fun claimMap(d: DocumentSnapshot) = ShiftInViewClaimMap(d.id, d.getString("claim").orEmpty(), d.getString("notes").orEmpty(), d.getTimestamp("createdAt"), d.getTimestamp("updatedAt"))
    private fun claimEvidence(d: DocumentSnapshot) = ShiftInViewClaimEvidence(d.id, d.getString("clusterId").orEmpty(), d.getString("title").orEmpty(), d.getString("role") ?: "context", d.getString("note").orEmpty(), d.getTimestamp("createdAt"))
}

class ShiftInViewResearchRoomsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShiftInViewAdaptiveHome.record(this, "research")
        render()
    }
    override fun onResume() { super.onResume(); render() }
    private fun render() {
        val (root, body) = ShiftInViewUi.detailScreen(this, "Research Rooms", "Collaborative research spaces keep questions, evidence and weekly changes together.")
        finishShiftScreen(root)
        body.addView(ShiftInViewUi.button(this, "New research room") { createDialog() })
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; body.addView(host)
        ShiftInViewHistoricalRepository.loadMyRooms { rows ->
            host.removeAllViews()
            if (rows.isEmpty()) host.addView(ShiftInViewUi.emptyState(this, "No research rooms yet", "Create a room around a question, then collect supporting, challenging and contextual evidence."))
            rows.forEach { room ->
                val card = ShiftInViewUi.sectionCard(this, room.name, room.question)
                card.addView(ShiftInViewUi.bodyText(this, "${room.collaboratorUids.size} collaborators • ${if (room.ownerUid == ShiftInViewSession.readableUid()) "Owner" else "Collaborator"}", true))
                card.setOnClickListener { openRoom(room) }
                ShiftInViewUi.addCard(host, card, this)
            }
        }
    }
    private fun openRoom(room: ShiftInViewResearchRoom) {
        ShiftInViewPremiumExperience.contextualTip(this, "research")?.let(::shiftToast)
        startActivity(Intent(this, ShiftInViewResearchRoomActivity::class.java).putExtra("ownerUid", room.ownerUid).putExtra("roomId", room.id).putExtra("name", room.name).putExtra("question", room.question).putExtra("description", room.description).putStringArrayListExtra("collaboratorUids", ArrayList(room.collaboratorUids)).putExtra("attachClusterId", intent.getStringExtra("attachClusterId").orEmpty()).putExtra("attachTitle", intent.getStringExtra("attachTitle").orEmpty()))
    }
    private fun createDialog() {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(36, 8, 36, 8) }
        val name = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewResearchRoomsActivity, "Room name") }
        val question = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewResearchRoomsActivity, "Research question") }
        val description = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewResearchRoomsActivity, "Description"); minLines = 3 }
        listOf(name, question, description).forEach(wrap::addView)
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "New research room")).setView(wrap)
            .setPositiveButton(ShiftInViewI18n.t(this, "Create")) { _, _ ->
                if (name.text.isNotBlank() && question.text.isNotBlank()) ShiftInViewHistoricalRepository.createRoom(name.text.toString(), question.text.toString(), description.text.toString()) { _, _ -> render() }
            }.setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }
}

class ShiftInViewResearchRoomActivity : Activity() {
    private var attachPromptShown = false
    private fun room() = ShiftInViewResearchRoom(
        id = intent.getStringExtra("roomId").orEmpty(), ownerUid = intent.getStringExtra("ownerUid").orEmpty(), name = intent.getStringExtra("name").orEmpty(),
        question = intent.getStringExtra("question").orEmpty(), description = intent.getStringExtra("description").orEmpty(), collaboratorUids = intent.getStringArrayListExtra("collaboratorUids") ?: emptyList(),
    )
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
    private fun render() {
        val room = room(); val (root, body) = ShiftInViewUi.detailScreen(this, room.name, room.question); finishShiftScreen(root)
        if (room.description.isNotBlank()) body.addView(ShiftInViewUi.bodyText(this, room.description))
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        controls.addView(ShiftInViewUi.quietButton(this, "Add evidence") { evidenceDialog(room) }, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(ShiftInViewUi.quietButton(this, "Collaborators") { collaboratorDialog(room) }, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(ShiftInViewUi.quietButton(this, "Edit room") { editRoomDialog(room) }, LinearLayout.LayoutParams(0, -2, 1f))
        body.addView(controls)
        body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Activity log", "Aktivite geçmişi")) {
            startActivity(Intent(this, ShiftInViewResearchRoomActivityLogActivity::class.java)
                .putExtra("ownerUid", room.ownerUid).putExtra("roomId", room.id).putExtra("roomName", room.name))
        })
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; body.addView(host)
        ShiftInViewHistoricalRepository.loadRoomEvidence(room) { rows ->
            host.removeAllViews(); addWeeklySummary(room, rows, host)
            if (rows.isEmpty()) host.addView(ShiftInViewUi.emptyState(this, "No evidence yet", "Attach developments and classify them by evidence role."))
            rows.forEach { evidence ->
                val card = ShiftInViewUi.sectionCard(this, evidence.title.ifBlank { evidence.clusterId.ifBlank { "Research note" } }, evidence.role.replaceFirstChar(Char::uppercase))
                if (evidence.note.isNotBlank()) card.addView(ShiftInViewUi.bodyText(this, evidence.note))
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                if (evidence.clusterId.isNotBlank()) row.addView(ShiftInViewUi.quietButton(this, "Open development") { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", evidence.clusterId)) }, LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(ShiftInViewUi.quietButton(this, "Remove") { ShiftInViewHistoricalRepository.deleteRoomEvidence(room, evidence.id) { if (it) render() } }, LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(row); ShiftInViewUi.addCard(host, card, this)
            }
            val attachId = intent.getStringExtra("attachClusterId").orEmpty()
            if (!attachPromptShown && attachId.isNotBlank()) { attachPromptShown = true; evidenceDialog(room, attachId, intent.getStringExtra("attachTitle").orEmpty()) }
        }
        if (room.ownerUid == ShiftInViewSession.readableUid()) body.addView(ShiftInViewUi.quietButton(this, "Delete research room") {
            AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Delete research room?"))
                .setMessage(ShiftInViewI18n.t(this, "This removes the room and its collected evidence."))
                .setPositiveButton(ShiftInViewI18n.t(this, "Delete")) { _, _ -> ShiftInViewHistoricalRepository.deleteRoom(room) { if (it) finish() } }
                .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
        })
    }
    private fun addWeeklySummary(room: ShiftInViewResearchRoom, rows: List<ShiftInViewResearchEvidence>, host: LinearLayout) {
        val cutoff = System.currentTimeMillis() / 1000L - 7L * 24L * 60L * 60L
        val recent = rows.filter { (it.createdAt?.seconds ?: 0L) >= cutoff }
        val summary = "${recent.size} additions this week • ${recent.count { it.role == "supporting" }} supporting • ${recent.count { it.role == "challenging" }} challenging • ${recent.count { it.role == "context" }} context"
        val card = ShiftInViewUi.sectionCard(this, "Weekly research summary", summary)
        recent.take(5).forEach { card.addView(ShiftInViewUi.bodyText(this, "• ${it.title.ifBlank { it.note.take(90) }}", true)) }
        if (recent.isEmpty()) card.addView(ShiftInViewUi.bodyText(this, "No new evidence in the last seven days. The research question remains open until evidence changes.", true))
        ShiftInViewUi.addCard(host, card, this)
    }
    private fun editRoomDialog(room: ShiftInViewResearchRoom) {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(36, 8, 36, 8) }
        val name = EditText(this).apply { setText(room.name) }; val question = EditText(this).apply { setText(room.question) }; val desc = EditText(this).apply { setText(room.description); minLines = 3 }
        listOf(name, question, desc).forEach(wrap::addView)
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Edit research room")).setView(wrap)
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ ->
                val changed = room.copy(name = name.text.toString(), question = question.text.toString(), description = desc.text.toString())
                ShiftInViewHistoricalRepository.updateRoom(changed) { if (it) { intent.putExtra("name", changed.name); intent.putExtra("question", changed.question); intent.putExtra("description", changed.description); render() } }
            }.setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }
    private fun collaboratorDialog(room: ShiftInViewResearchRoom) {
        if (room.ownerUid != ShiftInViewSession.readableUid()) { shiftToast(ShiftInViewI18n.t(this, "Only the room owner can manage collaborators.")); return }
        val input = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewResearchRoomActivity, "Collaborators: @handle or UID, comma-separated"); setText(room.collaboratorUids.joinToString(", ")) }
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Manage collaborators")).setView(input)
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ ->
                val tokens = input.text.toString().split(',').map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20); val resolved = mutableListOf<String>()
                fun next(index: Int) {
                    if (index >= tokens.size) { ShiftInViewHistoricalRepository.updateRoom(room, resolved) { if (it) { intent.putStringArrayListExtra("collaboratorUids", ArrayList(resolved)); render() } }; return }
                    val token = tokens[index]
                    if (token.startsWith("@")) ShiftInViewSocialRepository.resolveHandle(token.removePrefix("@")) { found -> if (!found.isNullOrBlank()) resolved += found; next(index + 1) }
                    else { resolved += token; next(index + 1) }
                }; next(0)
            }.setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }
    private fun evidenceDialog(room: ShiftInViewResearchRoom, prefillClusterId: String = "", prefillTitle: String = "") {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(36, 8, 36, 8) }
        val cluster = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewResearchRoomActivity, "Development ID"); setText(prefillClusterId) }
        val title = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewResearchRoomActivity, "Evidence title"); setText(prefillTitle) }
        val role = Spinner(this).apply { adapter = ArrayAdapter(this@ShiftInViewResearchRoomActivity, android.R.layout.simple_spinner_dropdown_item, listOf("supporting", "challenging", "context")) }
        val note = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewResearchRoomActivity, "Research note"); minLines = 3 }
        listOf(cluster, title, role, note).forEach(wrap::addView)
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Add evidence")).setView(wrap)
            .setPositiveButton(ShiftInViewI18n.t(this, "Add")) { _, _ -> ShiftInViewHistoricalRepository.addRoomEvidence(room, cluster.text.toString(), title.text.toString(), role.selectedItem.toString(), note.text.toString()) { if (it) render() } }
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }
}

class ShiftInViewForecastLedgerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
    private fun render() {
        val (root, body) = ShiftInViewUi.detailScreen(this, "Forecast Ledger", "Record probabilities before outcomes are known; personal calibration stays separate from server-owned ShiftInView forecasts.")
        finishShiftScreen(root); body.addView(ShiftInViewUi.button(this, "New forecast") { newDialog() })
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; body.addView(host)
        ShiftInViewHistoricalRepository.loadForecasts { rows ->
            host.removeAllViews(); val resolved = rows.mapNotNull { it.brierScore }
            if (resolved.isNotEmpty()) ShiftInViewUi.addCard(host, ShiftInViewUi.sectionCard(this, "Personal calibration", "${resolved.size} resolved • mean Brier %.3f • lower is better".format(resolved.average())), this)
            if (rows.isEmpty()) host.addView(ShiftInViewUi.emptyState(this, "No forecasts yet", "Write a falsifiable question, probability, target date and rationale."))
            rows.forEach { f ->
                val subtitle = buildString { append("${f.probability}% • ${f.targetDate.ifBlank { "No target date" }} • ${f.status}"); f.brierScore?.let { append(" • Brier %.3f".format(it)) } }
                val card = ShiftInViewUi.sectionCard(this, f.question, subtitle); card.addView(ShiftInViewUi.bodyText(this, f.rationale, true))
                f.resolvedOutcome?.let { card.addView(ShiftInViewUi.bodyText(this, "Observed outcome: ${if (it) "Occurred" else "Did not occur"}", true)) }
                val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                if (f.status == "open") actions.addView(ShiftInViewUi.quietButton(this, "Resolve") { resolveDialog(f) }, LinearLayout.LayoutParams(0, -2, 1f))
                actions.addView(ShiftInViewUi.quietButton(this, "Delete") { ShiftInViewHistoricalRepository.deleteForecast(f.id) { if (it) render() } }, LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(actions); ShiftInViewUi.addCard(host, card, this)
            }
        }
    }
    private fun newDialog() {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(36, 8, 36, 8) }
        val question = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewForecastLedgerActivity, "Forecast question") }
        val probability = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewForecastLedgerActivity, "Probability 1–99"); inputType = InputType.TYPE_CLASS_NUMBER }
        val date = EditText(this).apply { hint = "YYYY-MM-DD" }
        val rationale = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewForecastLedgerActivity, "Rationale"); minLines = 3 }
        listOf(question, probability, date, rationale).forEach(wrap::addView)
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "New forecast")).setView(wrap)
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ ->
                val p = probability.text.toString().toIntOrNull()
                val validDate = date.text.isBlank() || runCatching {
                    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { isLenient = false }.parse(date.text.toString()) != null
                }.getOrDefault(false)
                if (question.text.isNotBlank() && p != null && p in 1..99 && validDate) ShiftInViewHistoricalRepository.saveForecast(question.text.toString(), p, date.text.toString(), rationale.text.toString()) { if (it) render() }
                else shiftToast(ShiftInViewI18n.t(this, "Use a question, probability 1–99 and YYYY-MM-DD date."))
            }.setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }
    private fun resolveDialog(f: ShiftInViewPersonalForecast) {
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Resolve forecast"))
            .setMessage(ShiftInViewI18n.t(this, "Did the forecasted outcome occur? This locks a personal Brier score for calibration."))
            .setPositiveButton(ShiftInViewI18n.t(this, "Occurred")) { _, _ -> ShiftInViewHistoricalRepository.resolveForecast(f, true) { if (it) render() } }
            .setNegativeButton(ShiftInViewI18n.t(this, "Did not occur")) { _, _ -> ShiftInViewHistoricalRepository.resolveForecast(f, false) { if (it) render() } }
            .setNeutralButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }
}

class ShiftInViewClaimEvidenceMapsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
    override fun onResume() { super.onResume(); render() }
    private fun render() {
        val (root, body) = ShiftInViewUi.detailScreen(this, "Claim–Evidence Maps", "Keep a claim separate from supporting, challenging and contextual evidence.")
        finishShiftScreen(root); body.addView(ShiftInViewUi.button(this, "New claim map") { editMapDialog(null) })
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; body.addView(host)
        ShiftInViewHistoricalRepository.loadClaimMaps { rows ->
            host.removeAllViews(); if (rows.isEmpty()) host.addView(ShiftInViewUi.emptyState(this, "No claim maps yet", "Create a claim, then attach developments by evidence role."))
            rows.forEach { map ->
                val card = ShiftInViewUi.sectionCard(this, map.claim, map.notes); card.setOnClickListener { openMap(map) }
                val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                actions.addView(ShiftInViewUi.quietButton(this, "Edit") { editMapDialog(map) }, LinearLayout.LayoutParams(0, -2, 1f))
                actions.addView(ShiftInViewUi.quietButton(this, "Delete") { ShiftInViewHistoricalRepository.deleteClaimMap(map.id) { if (it) render() } }, LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(actions); ShiftInViewUi.addCard(host, card, this)
            }
        }
    }
    private fun openMap(map: ShiftInViewClaimMap) {
        startActivity(Intent(this, ShiftInViewClaimEvidenceMapActivity::class.java).putExtra("mapId", map.id).putExtra("claim", map.claim).putExtra("notes", map.notes).putExtra("attachClusterId", intent.getStringExtra("attachClusterId").orEmpty()).putExtra("attachTitle", intent.getStringExtra("attachTitle").orEmpty()))
    }
    private fun editMapDialog(existing: ShiftInViewClaimMap?) {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(36, 8, 36, 8) }
        val claim = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewClaimEvidenceMapsActivity, "Claim"); setText(existing?.claim.orEmpty()) }
        val notes = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewClaimEvidenceMapsActivity, "Notes"); setText(existing?.notes.orEmpty()); minLines = 3 }
        wrap.addView(claim); wrap.addView(notes)
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, if (existing == null) "New claim map" else "Edit claim map")).setView(wrap)
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ -> if (claim.text.isNotBlank()) ShiftInViewHistoricalRepository.saveClaimMap(claim.text.toString(), notes.text.toString(), existing?.id.orEmpty()) { ok, id -> if (ok) { if (existing == null) openMap(ShiftInViewClaimMap(id, claim.text.toString(), notes.text.toString())); render() } } }
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }
}

class ShiftInViewClaimEvidenceMapActivity : Activity() {
    private val mapId by lazy { intent.getStringExtra("mapId").orEmpty() }; private var attachPromptShown = false
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
    private fun render() {
        val claim = intent.getStringExtra("claim").orEmpty(); val (root, body) = ShiftInViewUi.detailScreen(this, "Claim–Evidence Map", claim); finishShiftScreen(root)
        intent.getStringExtra("notes")?.takeIf { it.isNotBlank() }?.let { body.addView(ShiftInViewUi.bodyText(this, it, true)) }
        body.addView(ShiftInViewUi.button(this, "Add evidence") { addDialog() })
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; body.addView(host)
        ShiftInViewHistoricalRepository.loadClaimEvidence(mapId) { rows ->
            host.removeAllViews(); listOf("supporting", "challenging", "context").forEach { role ->
                host.addView(ShiftInViewUi.section(this, role.replaceFirstChar(Char::uppercase)))
                val group = rows.filter { it.role == role }
                if (group.isEmpty()) host.addView(ShiftInViewUi.bodyText(this, "No $role evidence yet.", true))
                group.forEach { evidence ->
                    val card = ShiftInViewUi.sectionCard(this, evidence.title.ifBlank { evidence.clusterId.ifBlank { "Evidence note" } }, evidence.note)
                    val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                    if (evidence.clusterId.isNotBlank()) row.addView(ShiftInViewUi.quietButton(this, "Open development") { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", evidence.clusterId)) }, LinearLayout.LayoutParams(0, -2, 1f))
                    row.addView(ShiftInViewUi.quietButton(this, "Remove") { ShiftInViewHistoricalRepository.deleteClaimEvidence(mapId, evidence.id) { if (it) render() } }, LinearLayout.LayoutParams(0, -2, 1f))
                    card.addView(row); ShiftInViewUi.addCard(host, card, this)
                }
            }
            val attachId = intent.getStringExtra("attachClusterId").orEmpty(); if (!attachPromptShown && attachId.isNotBlank()) { attachPromptShown = true; addDialog(attachId, intent.getStringExtra("attachTitle").orEmpty()) }
        }
    }
    private fun addDialog(prefillClusterId: String = "", prefillTitle: String = "") {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(36, 8, 36, 8) }
        val cluster = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewClaimEvidenceMapActivity, "Development ID"); setText(prefillClusterId) }
        val title = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewClaimEvidenceMapActivity, "Evidence title"); setText(prefillTitle) }
        val role = Spinner(this).apply { adapter = ArrayAdapter(this@ShiftInViewClaimEvidenceMapActivity, android.R.layout.simple_spinner_dropdown_item, listOf("supporting", "challenging", "context")) }
        val note = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewClaimEvidenceMapActivity, "Evidence note"); minLines = 2 }
        listOf(cluster, title, role, note).forEach(wrap::addView)
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Add evidence")).setView(wrap)
            .setPositiveButton(ShiftInViewI18n.t(this, "Add")) { _, _ -> ShiftInViewHistoricalRepository.addClaimEvidence(mapId, cluster.text.toString(), title.text.toString(), role.selectedItem.toString(), note.text.toString()) { if (it) render() } }
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }
}
