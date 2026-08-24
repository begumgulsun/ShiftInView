package com.shiftinview.app

/**
 * Closed-preview mirror of the server mention gate. Production mentions are still
 * revalidated by Cloud Functions. This exists so the offline preview demonstrates the
 * same Everyone / Connections / Off and block semantics instead of bypassing them.
 */
object ShiftInViewMentionPreviewPolicy {
    private val db get() = ShiftInViewFirebase.db

    fun resolveAllowedHandles(authorUid: String, handles: List<String>, done: (List<ShiftInViewMentionCandidate>) -> Unit) {
        val clean = handles.map { it.trim().lowercase().removePrefix("@") }.filter { it.length >= 2 }.distinct().take(8)
        if (clean.isEmpty()) return done(emptyList())
        val results = mutableListOf<ShiftInViewMentionCandidate>()
        var pending = clean.size
        clean.forEach { handle ->
            db.document("profileHandles/$handle").get().addOnCompleteListener { handleTask ->
                val targetUid = handleTask.result?.getString("uid").orEmpty()
                if (targetUid.isBlank() || targetUid == authorUid) {
                    if (--pending == 0) done(results)
                    return@addOnCompleteListener
                }
                isAllowed(authorUid, targetUid) { allowed ->
                    if (!allowed) {
                        if (--pending == 0) done(results)
                        return@isAllowed
                    }
                    db.document("publicProfiles/$targetUid").get().addOnCompleteListener { profileTask ->
                        val profile = profileTask.result
                        if (profile?.exists() == true && profile.getString("status") != "suspended") {
                            results += ShiftInViewMentionCandidate(
                                uid = targetUid,
                                displayName = profile.getString("displayName") ?: "Reader",
                                handle = profile.getString("handle") ?: handle,
                            )
                        }
                        if (--pending == 0) done(results)
                    }
                }
            }
        }
    }

    private fun isAllowed(authorUid: String, targetUid: String, done: (Boolean) -> Unit) {
        db.document("users/$authorUid/blockedUsers/$targetUid").get().addOnCompleteListener { aBlock ->
            if (aBlock.result?.exists() == true) return@addOnCompleteListener done(false)
            db.document("users/$targetUid/blockedUsers/$authorUid").get().addOnCompleteListener { tBlock ->
                if (tBlock.result?.exists() == true) return@addOnCompleteListener done(false)
                db.document("users/$targetUid/preferences/social").get().addOnCompleteListener { prefTask ->
                    val privacy = ShiftInViewMentionPrivacy.fromWire(prefTask.result?.getString("mentionPrivacy"))
                    when (privacy) {
                        ShiftInViewMentionPrivacy.OFF -> done(false)
                        ShiftInViewMentionPrivacy.EVERYONE -> done(true)
                        ShiftInViewMentionPrivacy.CONNECTIONS -> {
                            db.document("userFollows/${authorUid}_${targetUid}").get().addOnCompleteListener { forward ->
                                if (forward.result?.exists() != true) return@addOnCompleteListener done(false)
                                db.document("userFollows/${targetUid}_${authorUid}").get().addOnCompleteListener { reverse ->
                                    done(reverse.result?.exists() == true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
