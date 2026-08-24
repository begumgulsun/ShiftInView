package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner

class ShiftInViewNotificationCenterActivity : Activity() {
    private lateinit var host: LinearLayout
    private lateinit var filter: Spinner
    private var allNotifications: List<ShiftInViewUserRepository.NotificationItem> = emptyList()
    private val filterKeys = listOf("all", "unread", "for_you", "social", "research", "system")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = ShiftInViewProductCopy
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Notifications",
            "Open the exact development, digest, research update or export that generated the notification."
        )
        finishShiftScreen(root)

        filter = Spinner(this).apply {
            adapter = ArrayAdapter(this@ShiftInViewNotificationCenterActivity, android.R.layout.simple_spinner_dropdown_item, listOf(
                c.text(this@ShiftInViewNotificationCenterActivity,"All","Tümü"),
                c.text(this@ShiftInViewNotificationCenterActivity,"Unread","Okunmamış"),
                c.text(this@ShiftInViewNotificationCenterActivity,"For you","Senin için"),
                c.text(this@ShiftInViewNotificationCenterActivity,"Social","Sosyal"),
                c.text(this@ShiftInViewNotificationCenterActivity,"Research","Araştırma"),
                c.text(this@ShiftInViewNotificationCenterActivity,"System","Sistem"),
            ))
        }
        body.addView(filter)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(ShiftInViewUi.quietButton(this, c.text(this,"Apply filter","Filtreyi uygula")) { render() }, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(ShiftInViewUi.quietButton(this, c.text(this,"Mark all read","Tümünü okundu işaretle")) {
            ShiftInViewUserRepository.markAllNotificationsRead { if (it) load() }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        body.addView(actions)
        host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(host)
        load()
    }

    private fun load() {
        host.removeAllViews()
        ShiftInViewUserRepository.loadNotifications { notifications ->
            if (notifications == null) {
                host.addView(ShiftInViewUi.bodyText(this, "Sign in to view notifications.", true))
                return@loadNotifications
            }
            allNotifications = notifications
            render()
        }
    }

    private fun render() {
        host.removeAllViews()
        val key = filterKeys.getOrElse(filter.selectedItemPosition) { "all" }
        val rows = allNotifications.filter { item ->
            when (key) {
                "unread" -> !item.read
                "for_you" -> item.systemKind in setOf("saved_search_match", "alert_match", "material_change", "digest_ready")
                "social" -> item.systemKind in setOf("mention", "new_follower", "coauthor_invite") || item.systemKind.contains("comment") || item.systemKind.contains("reply")
                "research" -> item.systemKind == "research_room_update" || item.systemKind.contains("forecast") || item.systemKind.contains("watch_question")
                "system" -> item.systemKind in setOf("export_ready", "account_notice", "security_notice")
                else -> true
            }
        }
        val unread = allNotifications.count { !it.read }
        host.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "$unread unread • ${rows.size} shown", "$unread okunmamış • ${rows.size} gösteriliyor"), true))
        if (rows.isEmpty()) {
            host.addView(ShiftInViewUi.emptyState(this, ShiftInViewProductCopy.text(this,"Nothing here","Burada bir şey yok"), ShiftInViewProductCopy.text(this,"Try another notification filter.","Başka bir bildirim filtresi dene.")))
            return
        }
        rows.forEach { notification ->
            val title = localizedTitle(notification)
            val message = localizedBody(notification)
            val unreadPrefix = if (notification.read) "" else "• "
            host.addView(
                ShiftInViewUi.button(this, "$unreadPrefix$title\n$message") {
                    ShiftInViewUserRepository.markNotificationRead(notification.id)
                    startActivity(ShiftInViewNotificationRouter.intentFor(this, notification.data))
                }
            )
        }
    }

    private fun localizedTitle(item: ShiftInViewUserRepository.NotificationItem): String =
        when (item.systemKind) {
            "export_ready" -> ShiftInViewI18n.t(this, "Your ShiftInView data export is ready")
            "digest_ready" -> ShiftInViewI18n.t(this, if (item.digestKind == "weekly") "Weekly Shift" else "Daily Shift")
            "new_follower" -> ShiftInViewI18n.t(this, "New follower")
            "mention" -> ShiftInViewI18n.t(this, "You were mentioned")
            "coauthor_invite" -> ShiftInViewI18n.t(this, "Co-author invitation")
            "saved_search_match" -> ShiftInViewI18n.t(this, "New saved-search match")
            "alert_match" -> {
                val label = item.data["alertLabel"].orEmpty()
                val event = ShiftInViewI18n.eventType(this, item.data["eventType"].orEmpty())
                if (label.isBlank()) item.title else "$label: $event"
            }
            else -> item.title
        }

    private fun localizedBody(item: ShiftInViewUserRepository.NotificationItem): String =
        when (item.systemKind) {
            "export_ready" -> ShiftInViewI18n.t(this, "Your private export has been prepared.")
            "digest_ready" -> "${item.itemCount} ${ShiftInViewI18n.t(this, "unique developments worth knowing are ready.")}" 
            "new_follower" -> {
                val name = item.data["followerName"].orEmpty().ifBlank { ShiftInViewI18n.t(this, "A reader") }
                val handle = item.data["followerHandle"].orEmpty()
                if (handle.isBlank()) "$name ${ShiftInViewI18n.t(this, "followed you.")}" else "$name (@$handle) ${ShiftInViewI18n.t(this, "followed you.")}" 
            }
            "mention" -> {
                val name = item.data["mentionAuthorName"].orEmpty().ifBlank { ShiftInViewI18n.t(this, "A reader") }
                val handle = item.data["mentionAuthorHandle"].orEmpty()
                val context = item.data["mentionContext"].orEmpty()
                val action = ShiftInViewI18n.t(this, if (context == "share") "mentioned you in a share." else "mentioned you in a comment.")
                if (handle.isBlank()) "$name $action" else "$name (@$handle) $action"
            }
            else -> item.body
        }
}
