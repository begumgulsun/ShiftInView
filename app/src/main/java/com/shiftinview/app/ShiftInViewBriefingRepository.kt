package com.shiftinview.app

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions

object ShiftInViewBriefingRepository {
    private val auth = ShiftInViewFirebase.auth
    private val db = ShiftInViewFirebase.db
    private val functions = ShiftInViewFirebase.functions

    @Volatile private var sessionStarted = false
    @Volatile private var previousVisitSeconds: Long? = null
    @Volatile private var caughtUpSeconds: Long? = null

    private fun uid(): String? = ShiftInViewSession.readableUid()

    fun beginSession(onReady: (Long?) -> Unit = {}) {
        val userId = uid() ?: return onReady(null)
        if (sessionStarted) return onReady(effectiveBaseline())
        val ref = db.document("users/$userId/preferences/session")
        if (ShiftInViewSession.isPreview()) {
            // The bundled preview intentionally has no production Firebase backend.
            // Keep briefing state local so an offline Firestore read cannot terminate
            // the app during startup. Production sessions still use the transaction
            // below and therefore retain their normal server-backed visit history.
            previousVisitSeconds = (System.currentTimeMillis() / 1000L) - DAY_SECONDS
            caughtUpSeconds = null
            sessionStarted = true
            onReady(effectiveBaseline())
            return
        }
        db.runTransaction { tx ->
            val snapshot = tx.get(ref)
            val previous = snapshot.getTimestamp("lastOpenedAt")?.seconds
            val caught = snapshot.getTimestamp("caughtUpAt")?.seconds
            tx.set(ref, mapOf("previousOpenedAt" to snapshot.getTimestamp("lastOpenedAt"), "lastOpenedAt" to FieldValue.serverTimestamp()), SetOptions.merge())
            previous to caught
        }.addOnSuccessListener { (previous, caught) ->
            previousVisitSeconds = previous; caughtUpSeconds = caught; sessionStarted = true; onReady(effectiveBaseline())
        }.addOnFailureListener { sessionStarted = true; onReady(effectiveBaseline()) }
    }

    fun markCaughtUp(onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        if (ShiftInViewSession.isPreview()) {
            // Preview mode is deliberately self-contained and offline-safe.
            caughtUpSeconds = System.currentTimeMillis() / 1000L
            onDone(true)
            return
        }
        db.document("users/$userId/preferences/session").set(mapOf("caughtUpAt" to FieldValue.serverTimestamp()), SetOptions.merge())
            .addOnSuccessListener { caughtUpSeconds = System.currentTimeMillis() / 1000L; onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    private fun effectiveBaseline(): Long? = listOfNotNull(previousVisitSeconds, caughtUpSeconds).maxOrNull()

    fun loadCatchUp(window: ShiftInViewBriefingWindow, density: ShiftInViewBriefingDensity, type: String = "", label: String = "", onResult: (ShiftInViewBriefingResult) -> Unit) {
        val now = System.currentTimeMillis() / 1_000L
        val since = when (window) {
            ShiftInViewBriefingWindow.SINCE_LAST_VISIT -> effectiveBaseline() ?: now - DAY_SECONDS
            ShiftInViewBriefingWindow.LAST_24_HOURS -> now - DAY_SECONDS
            ShiftInViewBriefingWindow.LAST_7_DAYS -> now - 7L * DAY_SECONDS
            ShiftInViewBriefingWindow.LAST_30_DAYS -> now - 30L * DAY_SECONDS
        }
        if (label.isNotBlank()) {
            ShiftInViewContentRepository.loadEntityClusters(type.ifBlank { "topic" }, label) { rows ->
                val eligible = rows.filter { materialSince(it.cluster, since) }.sortedByDescending { it.score }
                onResult(ShiftInViewBriefingResult(since, now, density, eligible.take(density.maxItems), eligible.size))
            }
            return
        }
        if (ShiftInViewSession.isPreview()) {
            fallback(since, now, density, onResult)
            return
        }
        functions.getHttpsCallable("shiftInViewBuildBriefing").call(mapOf("sinceSeconds" to since, "limit" to density.maxItems))
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *> ?: return@addOnSuccessListener fallback(since, now, density, onResult)
                val ids = (data["clusterIds"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                val total = (data["eligibleCount"] as? Number)?.toInt() ?: ids.size
                loadRows(ids) { rows -> onResult(ShiftInViewBriefingResult(since, now, density, rows, total)) }
            }
            .addOnFailureListener { fallback(since, now, density, onResult) }
    }

    private fun fallback(since: Long, now: Long, density: ShiftInViewBriefingDensity, onResult: (ShiftInViewBriefingResult) -> Unit) {
        ShiftInViewProductRepository.loadPersonalizedClusters(limit = 120) { rows ->
            val eligible = rows.filter { materialSince(it.cluster, since) }.sortedByDescending { it.score + it.cluster.materialityScore * 5.0 }
            onResult(ShiftInViewBriefingResult(since, now, density, eligible.take(density.maxItems), eligible.size))
        }
    }

    private fun materialSince(cluster: ShiftInViewStoryCluster, since: Long): Boolean {
        val material = cluster.lastMaterialChangeAt?.seconds ?: cluster.updatedAt?.seconds ?: 0L
        return material >= since && (cluster.materialityScore >= 0.2 || cluster.materialChangeCount > 0)
    }

    private fun loadRows(ids: List<String>, onResult: (List<ShiftInViewRankedCluster>) -> Unit) {
        if (ids.isEmpty()) return onResult(emptyList())
        val ordered = arrayOfNulls<ShiftInViewRankedCluster>(ids.size); var pending = ids.size
        ids.forEachIndexed { index, id ->
            ShiftInViewContentRepository.loadCluster(id) { cluster ->
                if (cluster == null) { pending--; if (pending == 0) onResult(ordered.filterNotNull()); return@loadCluster }
                ShiftInViewContentRepository.loadArticle(cluster.canonicalArticleId) { article ->
                    ordered[index] = ShiftInViewRankedCluster(cluster, article, cluster.signalScore + cluster.materialityScore * 5.0, emptyList(), "")
                    pending--; if (pending == 0) onResult(ordered.filterNotNull())
                }
            }
        }
    }

    fun previousVisitSeconds(): Long? = effectiveBaseline()
    private const val DAY_SECONDS = 24L * 60L * 60L
}
