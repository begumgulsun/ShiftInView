package com.shiftinview.app

import com.google.firebase.firestore.SetOptions

data class ShiftInViewFeedControls(
    val scope: String = "global",
    val localRegions: List<String> = emptyList(),
    val muteWords: List<String> = emptyList(),
    val boostWords: List<String> = emptyList(),
    val preferPrimaryResearchOfficial: Boolean = false,
)

object ShiftInViewFeedControlsRepository {
    private val db = ShiftInViewFirebase.db
    private fun uid() = ShiftInViewSession.readableUid()

    fun load(done: (ShiftInViewFeedControls) -> Unit) {
        val userId = uid() ?: return done(ShiftInViewFeedControls())
        db.document("users/$userId/preferences/feedControls").get()
            .addOnSuccessListener { d ->
                done(ShiftInViewFeedControls(
                    scope = d.getString("scope")?.takeIf { it == "local" || it == "global" } ?: "global",
                    localRegions = ShiftInViewDataPolicy.strings(d.get("localRegions")).take(8),
                    muteWords = ShiftInViewDataPolicy.strings(d.get("muteWords")).take(30),
                    boostWords = ShiftInViewDataPolicy.strings(d.get("boostWords")).take(30),
                    preferPrimaryResearchOfficial = d.getBoolean("preferPrimaryResearchOfficial") == true,
                ))
            }.addOnFailureListener { done(ShiftInViewFeedControls()) }
    }

    fun save(value: ShiftInViewFeedControls, done: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return done(false)
        val data = mapOf(
            "scope" to if (value.scope == "local") "local" else "global",
            "localRegions" to clean(value.localRegions, 8),
            "muteWords" to clean(value.muteWords, 30),
            "boostWords" to clean(value.boostWords, 30),
            "preferPrimaryResearchOfficial" to value.preferPrimaryResearchOfficial,
            "updatedAt" to com.google.firebase.Timestamp.now(),
        )
        db.document("users/$userId/preferences/feedControls").set(data, SetOptions.merge())
            .addOnSuccessListener { ShiftInViewFeedStateRepository.invalidate(); done(true) }
            .addOnFailureListener { if (ShiftInViewSession.isPreview()) { ShiftInViewFeedStateRepository.invalidate(); done(true) } else done(false) }
    }

    private fun clean(values: List<String>, max: Int) = values.map { it.trim() }.filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }.take(max)
}
