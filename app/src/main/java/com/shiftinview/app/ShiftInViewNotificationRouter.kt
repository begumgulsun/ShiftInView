package com.shiftinview.app

import android.content.Context
import android.content.Intent

object ShiftInViewNotificationRouter {
    fun intentFor(context: Context, data: Map<String, String>): Intent {
        val articleId = data["articleId"].orEmpty()
        val clusterId = data["clusterId"].orEmpty()
        val digestId = data["digestId"].orEmpty()
        val exportId = data["exportId"].orEmpty()
        val forecastId = data["forecastId"].orEmpty()
        val roomId = data["roomId"].orEmpty()
        val researchRoomId = data["researchRoomId"].orEmpty()
        val researchRoomOwnerUid = data["researchRoomOwnerUid"].orEmpty()
        val profileUid = data["profileUid"].orEmpty()
        val commentId = data["commentId"].orEmpty()
        val shareId = data["shareId"].orEmpty()
        val mentionContext = data["mentionContext"].orEmpty()
        val type = data["type"].orEmpty()
        val systemKind = data["systemKind"].orEmpty()

        // Route the most specific interaction first. Notification payloads often also
        // carry clusterId for context; that generic context must never steal a forecast,
        // research-room, watch-question or social deep link.
        val intent = when {
            systemKind == "coauthor_invite" && shareId.isNotBlank() -> Intent(context, ShiftInViewCoAuthorInviteActivity::class.java)
                .putExtra("shareId", shareId).putExtra("clusterId", clusterId)
            mentionContext == "post_comment" && shareId.isNotBlank() -> Intent(context, ShiftInViewPostDiscussionActivity::class.java)
                .putExtra("shareId", shareId)
                .putExtra("commentId", commentId)
            mentionContext == "comment" && clusterId.isNotBlank() -> Intent(context, ShiftInViewCommentsActivity::class.java)
                .putExtra("clusterId", clusterId)
                .putExtra("commentId", commentId)
            systemKind == "research_room_update" && researchRoomId.isNotBlank() -> Intent(context, ShiftInViewResearchRoomActivity::class.java)
                .putExtra("ownerUid", researchRoomOwnerUid)
                .putExtra("roomId", researchRoomId)
                .putExtra("name", data["researchRoomName"].orEmpty())
                .putExtra("question", data["researchRoomQuestion"].orEmpty())
                .putExtra("description", data["researchRoomDescription"].orEmpty())
                .putStringArrayListExtra("collaboratorUids", ArrayList(data["collaboratorUids"].orEmpty().split(',').filter { it.isNotBlank() }))
            forecastId.isNotBlank() -> Intent(context, ShiftInViewQualityDashboardActivity::class.java)
                .putExtra("forecastId", forecastId)
            roomId.isNotBlank() -> Intent(context, ShiftInViewWatchQuestionActivity::class.java)
                .putExtra("roomId", roomId)
            digestId.isNotBlank() -> Intent(context, ShiftInViewDigestDetailActivity::class.java)
                .putExtra("digestId", digestId)
            exportId.isNotBlank() || type == "privacy" -> Intent(context, ShiftInViewPrivacyAccountActivity::class.java)
            mentionContext == "share" && profileUid.isNotBlank() -> Intent(context, ShiftInViewPublicProfileActivity::class.java)
                .putExtra("uid", profileUid)
                .putExtra("shareId", shareId)
            type == "digest" -> Intent(context, ShiftInViewMainActivity::class.java)
                .putExtra("tab", "shifts")
            profileUid.isNotBlank() && clusterId.isBlank() -> Intent(context, ShiftInViewPublicProfileActivity::class.java)
                .putExtra("uid", profileUid)
            clusterId.isNotBlank() -> Intent(context, ShiftInViewClusterDetailActivity::class.java)
                .putExtra("clusterId", clusterId)
                .putExtra("focusSection", "change")
            articleId.isNotBlank() -> Intent(context, ShiftInViewArticleDetailActivity::class.java)
                .putExtra("articleId", articleId)
            profileUid.isNotBlank() -> Intent(context, ShiftInViewPublicProfileActivity::class.java)
                .putExtra("uid", profileUid)
            else -> Intent(context, ShiftInViewNotificationCenterActivity::class.java)
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
