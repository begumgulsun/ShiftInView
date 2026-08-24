package com.shiftinview.app

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.RemoteViews
import java.text.DateFormat
import java.util.Date

/** Cached high-signal snapshot for the home-screen widget. It contains only ShiftInView metadata. */
data class ShiftInViewQuickGlanceItem(val clusterId: String, val title: String, val signalScore: Double)

object ShiftInViewQuickGlanceRepository {
    private const val PREFS = "shiftinview_quick_glance_widget"
    private const val UPDATED = "updated_at"
    private const val MODE = "mode"
    const val MODE_HIGH_SIGNAL = "high_signal"
    const val MODE_FOR_YOU = "for_you"
    const val MODE_FOLLOWING = "following"

    fun mode(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(MODE, MODE_HIGH_SIGNAL) ?: MODE_HIGH_SIGNAL
    fun setMode(context: Context, value: String) {
        val safe = value.takeIf { it in setOf(MODE_HIGH_SIGNAL, MODE_FOR_YOU, MODE_FOLLOWING) } ?: MODE_HIGH_SIGNAL
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(MODE, safe).apply()
        refresh(context)
    }

    fun refresh(context: Context, done: ((Boolean) -> Unit)? = null) {
        fun commit(items: List<ShiftInViewQuickGlanceItem>) {
            if (items.isNotEmpty()) save(context, items)
            updateAll(context)
            done?.invoke(items.isNotEmpty())
        }
        when (mode(context)) {
            MODE_FOR_YOU -> ShiftInViewProductRepository.loadPersonalizedClusters(20) { rows ->
                commit(rows.take(3).map { ShiftInViewQuickGlanceItem(it.cluster.id, it.cluster.title, it.cluster.signalScore) })
            }
            MODE_FOLLOWING -> ShiftInViewProductRepository.loadFollowingClusters(20) { rows ->
                commit(rows.take(3).map { ShiftInViewQuickGlanceItem(it.cluster.id, it.cluster.title, it.cluster.signalScore) })
            }
            else -> ShiftInViewContentRepository.loadClusters { rows ->
                commit(rows.sortedWith(compareByDescending<ShiftInViewStoryCluster> { it.signalScore }.thenByDescending { it.updatedAt?.seconds ?: 0L })
                    .take(3).map { ShiftInViewQuickGlanceItem(it.id, it.title, it.signalScore) })
            }
        }
    }

    fun updateFromRows(context: Context, rows: List<ShiftInViewRankedCluster>) {
        val items = rows.take(3).map { ShiftInViewQuickGlanceItem(it.cluster.id, it.cluster.title, it.cluster.signalScore) }
        if (items.isNotEmpty()) {
            save(context, items)
            updateAll(context)
        }
    }

    fun load(context: Context): Pair<List<ShiftInViewQuickGlanceItem>, Long> {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val rows = (0..2).mapNotNull { index ->
            val id = p.getString("id_$index", "").orEmpty()
            if (id.isBlank()) null else ShiftInViewQuickGlanceItem(
                id,
                p.getString("title_$index", "").orEmpty(),
                java.lang.Double.longBitsToDouble(p.getLong("score_$index", 0L)),
            )
        }
        return rows to p.getLong(UPDATED, 0L)
    }

    private fun save(context: Context, items: List<ShiftInViewQuickGlanceItem>) {
        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        for (index in 0..2) { edit.remove("id_$index").remove("title_$index").remove("score_$index") }
        items.take(3).forEachIndexed { index, item ->
            edit.putString("id_$index", item.clusterId)
            edit.putString("title_$index", item.title)
            edit.putLong("score_$index", java.lang.Double.doubleToRawLongBits(item.signalScore))
        }
        edit.putLong(UPDATED, System.currentTimeMillis()).apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        updateAll(context)
    }

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, ShiftInViewQuickGlanceWidgetProvider::class.java))
        ids.forEach { ShiftInViewQuickGlanceWidgetProvider.render(context, manager, it) }
    }
}

class ShiftInViewQuickGlanceWidgetProvider : AppWidgetProvider() {
    companion object {
        const val ACTION_REFRESH = "com.shiftinview.app.QUICK_GLANCE_REFRESH"

        fun render(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val (items, updatedAt) = ShiftInViewQuickGlanceRepository.load(context)
            val options = manager.getAppWidgetOptions(widgetId)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
            val visibleItems = ShiftInViewDeviceQaPolicy.widgetItemCount(minHeight)
            val compactHeader = ShiftInViewDeviceQaPolicy.widgetCompactHeader(minWidth, context.resources.configuration.fontScale)
            val views = RemoteViews(context.packageName, R.layout.shiftinview_widget_quick_glance)
            views.setOnClickPendingIntent(R.id.shiftinview_widget_header, openApp(context))
            val tr = ShiftInViewI18n.isTurkish(context)
            val modeLabel = when (ShiftInViewQuickGlanceRepository.mode(context)) {
                ShiftInViewQuickGlanceRepository.MODE_FOR_YOU -> if (tr) "SANA ÖZEL" else "FOR YOU"
                ShiftInViewQuickGlanceRepository.MODE_FOLLOWING -> if (tr) "TAKİP" else "FOLLOWING"
                else -> "HIGH SIGNAL"
            }
            views.setTextViewText(R.id.shiftinview_widget_header_title, if (compactHeader) "SIV • $modeLabel" else "SHIFTINVIEW • $modeLabel")
            views.setTextViewTextSize(R.id.shiftinview_widget_header_title, android.util.TypedValue.COMPLEX_UNIT_SP, if (compactHeader) 10.5f else 12f)
            views.setContentDescription(R.id.shiftinview_widget_header, ShiftInViewProductCopy.text(context, "Open ShiftInView", "ShiftInView’i aç"))
            views.setContentDescription(R.id.shiftinview_widget_refresh, ShiftInViewProductCopy.text(context, "Refresh Quick Glance", "Quick Glance’ı yenile"))
            views.setTextViewText(R.id.shiftinview_widget_empty, if (tr) "Quick Glance görünümünü hazırlamak için ShiftInView'i aç veya yenile." else "Open ShiftInView or tap refresh to prepare Quick Glance.")
            views.setOnClickPendingIntent(R.id.shiftinview_widget_refresh, refreshIntent(context, widgetId))

            val containers = intArrayOf(R.id.shiftinview_widget_item_1, R.id.shiftinview_widget_item_2, R.id.shiftinview_widget_item_3)
            val titles = intArrayOf(R.id.shiftinview_widget_title_1, R.id.shiftinview_widget_title_2, R.id.shiftinview_widget_title_3)
            val scores = intArrayOf(R.id.shiftinview_widget_signal_1, R.id.shiftinview_widget_signal_2, R.id.shiftinview_widget_signal_3)
            containers.indices.forEach { index ->
                val item = items.getOrNull(index).takeIf { index < visibleItems }
                views.setViewVisibility(containers[index], if (item == null) View.GONE else View.VISIBLE)
                if (item != null) {
                    views.setTextViewText(titles[index], item.title)
                    views.setTextViewText(scores[index], (if (tr) "Sinyal " else "Signal ") + item.signalScore.toInt())
                    views.setContentDescription(containers[index], ShiftInViewProductCopy.text(context, "Open development: ${item.title}", "Gelişmeyi aç: ${item.title}"))
                    views.setOnClickPendingIntent(containers[index], openDevelopment(context, item, widgetId * 10 + index))
                }
            }
            views.setViewVisibility(R.id.shiftinview_widget_empty, if (items.isEmpty()) View.VISIBLE else View.GONE)
            val updated = if (updatedAt > 0L) DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(updatedAt)) else "—"
            views.setTextViewText(R.id.shiftinview_widget_updated, (if (tr) "Güncellendi " else "Updated ") + updated)
            manager.updateAppWidget(widgetId, views)
        }

        private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 9010, Intent(context, ShiftInViewMainActivity::class.java), pendingFlags(update = true)
        )

        private fun openDevelopment(context: Context, item: ShiftInViewQuickGlanceItem, requestCode: Int): PendingIntent {
            val intent = Intent(context, ShiftInViewDeepLinkActivity::class.java).apply {
                data = Uri.parse("shiftinview://development/${Uri.encode(item.clusterId)}")
            }
            return PendingIntent.getActivity(context, requestCode, intent, pendingFlags(update = true))
        }

        private fun refreshIntent(context: Context, widgetId: Int): PendingIntent {
            val intent = Intent(context, ShiftInViewQuickGlanceWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            return PendingIntent.getBroadcast(context, 9100 + widgetId, intent, pendingFlags(update = true))
        }

        private fun pendingFlags(update: Boolean): Int = (if (update) PendingIntent.FLAG_UPDATE_CURRENT else 0) or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        widgetIds.forEach { render(context, manager, it) }
        val pending = goAsync()
        ShiftInViewQuickGlanceRepository.refresh(context) { pending.finish() }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        render(context, manager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val pending = goAsync()
            ShiftInViewQuickGlanceRepository.refresh(context) { pending.finish() }
        }
    }
}

class ShiftInViewWidgetSetupActivity : Activity() {
    private lateinit var body: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, content) = ShiftInViewUi.detailScreen(
            this,
            ShiftInViewProductCopy.text(this, "Quick Glance widget", "Quick Glance widget'ı"),
            ShiftInViewProductCopy.text(this, "See the strongest current developments without opening the app.", "Uygulamayı açmadan en güçlü güncel gelişmeleri gör."),
        )
        body = content
        finishShiftScreen(root)
        render()
    }

    private fun render() {
        body.removeAllViews()
        val intro = ShiftInViewUi.sectionCard(this,
            ShiftInViewProductCopy.text(this, "High signal, low noise", "Yüksek sinyal, az gürültü"),
            ShiftInViewProductCopy.text(this,
                "Quick Glance keeps up to three cached ShiftInView developments on your home screen. Tap a headline to open its full development view. It does not display social popularity as evidence quality.",
                "Quick Glance ana ekranında en fazla üç ShiftInView gelişmesini önbellekten gösterir. Başlığa dokunarak gelişmenin tamamını açabilirsin. Sosyal popülerliği kanıt kalitesi gibi göstermez."))
        ShiftInViewUi.addCard(body, intro, this)

        val modeCard = ShiftInViewUi.sectionCard(this, ShiftInViewProductCopy.text(this, "What should it show?", "Ne göstermeli?"), ShiftInViewProductCopy.text(this, "Choose a calm default; you can change it anytime.", "Sakin bir varsayılan seç; istediğin zaman değiştirebilirsin."))
        val currentMode = ShiftInViewQuickGlanceRepository.mode(this)
        val modes = listOf(
            Triple(ShiftInViewQuickGlanceRepository.MODE_HIGH_SIGNAL, "High Signal", "Yüksek Sinyal"),
            Triple(ShiftInViewQuickGlanceRepository.MODE_FOR_YOU, "For You", "Sana Özel"),
            Triple(ShiftInViewQuickGlanceRepository.MODE_FOLLOWING, "Following", "Takip Ettiklerin"),
        )
        modes.forEach { (mode, en, tr) ->
            val label = (if (ShiftInViewI18n.isTurkish(this)) tr else en) + if (mode == currentMode) " ✓" else ""
            modeCard.addView(ShiftInViewUi.quietButton(this, label) { ShiftInViewQuickGlanceRepository.setMode(this, mode); render() })
        }
        ShiftInViewUi.addCard(body, modeCard, this)

        val preview = ShiftInViewUi.sectionCard(this, ShiftInViewProductCopy.text(this, "Preview", "Önizleme"), "")
        val (items, _) = ShiftInViewQuickGlanceRepository.load(this)
        if (items.isEmpty()) preview.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "Refresh once to prepare the first snapshot.", "İlk görünümü hazırlamak için bir kez yenile."), true))
        items.forEach { preview.addView(ShiftInViewUi.bodyText(this, "Signal ${it.signalScore.toInt()} • ${it.title}")) }
        ShiftInViewUi.addCard(body, preview, this)

        body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Refresh preview", "Önizlemeyi yenile")) {
            ShiftInViewQuickGlanceRepository.refresh(this) { ok -> if (ok) render() else shiftToast(ShiftInViewI18n.t(this, "Could not refresh")) }
        })
        body.addView(ShiftInViewUi.button(this, ShiftInViewProductCopy.text(this, "Add to Home screen", "Ana ekrana ekle")) { requestWidget() })
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "On this Android version, long-press your Home screen and choose Widgets → ShiftInView.", "Bu Android sürümünde ana ekrana uzun basıp Widget'lar → ShiftInView yolunu kullan."), true))
        }
    }

    private fun requestWidget() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = AppWidgetManager.getInstance(this)
            val provider = ComponentName(this, ShiftInViewQuickGlanceWidgetProvider::class.java)
            if (manager.isRequestPinAppWidgetSupported) {
                if (!manager.requestPinAppWidget(provider, null, null)) shiftToast(ShiftInViewProductCopy.text(this, "Your launcher did not accept the widget request.", "Ana ekran uygulaman widget isteğini kabul etmedi."))
            } else {
                shiftToast(ShiftInViewProductCopy.text(this, "Long-press the Home screen and add the ShiftInView widget manually.", "Ana ekrana uzun basıp ShiftInView widget'ını elle ekle."))
            }
        } else {
            shiftToast(ShiftInViewProductCopy.text(this, "Long-press the Home screen and choose Widgets → ShiftInView.", "Ana ekrana uzun basıp Widget'lar → ShiftInView yolunu kullan."))
        }
    }
}
