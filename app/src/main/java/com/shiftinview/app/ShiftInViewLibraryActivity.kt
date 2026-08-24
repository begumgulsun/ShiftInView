package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.ArrayAdapter

class ShiftInViewLibraryActivity : Activity() {
    private lateinit var host: LinearLayout
    private lateinit var query: EditText
    private lateinit var sort: Spinner
    private lateinit var viewModes: RadioGroup
    private lateinit var viewModeHost: LinearLayout
    private var mode = Mode.SAVED
    private var savedCache: List<ShiftInViewLibraryItem> = emptyList()
    private var recentCache: List<ShiftInViewLibraryItem> = emptyList()
    private var visibleItemLimit = INITIAL_VISIBLE_ITEMS
    private var savedView = ViewMode.CARDS

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShiftInViewAdaptiveHome.record(this, "library")
        savedView = loadViewMode()
        mode = when (intent.getStringExtra("openMode")) { "collections" -> Mode.COLLECTIONS; "recent" -> Mode.RECENT; else -> Mode.SAVED }
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Library",
            ShiftInViewI18n.t(this, "Saved developments, collections and your recent viewing history."),
        )
        finishShiftScreen(root)
        body.addView(buildTabs())
        query = EditText(this).apply {
            hint = ShiftInViewI18n.t(this@ShiftInViewLibraryActivity, "Search Library")
            minHeight = ShiftInViewUi.dp(this@ShiftInViewLibraryActivity, 48)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) { visibleItemLimit = INITIAL_VISIBLE_ITEMS; renderCached() }
            })
        }
        sort = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@ShiftInViewLibraryActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("Recently saved", "Recently updated", "Highest signal", "Changed since saved").map { ShiftInViewI18n.t(this@ShiftInViewLibraryActivity, it) }
            )
            setOnItemSelectedListener(object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) { visibleItemLimit = INITIAL_VISIBLE_ITEMS; renderCached() }
            })
        }
        body.addView(query)
        body.addView(sort)
        viewModes = buildViewModes()
        viewModeHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(ShiftInViewUi.section(this@ShiftInViewLibraryActivity, "View saved as"))
            addView(viewModes)
        }
        body.addView(viewModeHost)
        host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(host)
        render()
    }

    private fun buildTabs(): RadioGroup = RadioGroup(this).apply {
        orientation = LinearLayout.HORIZONTAL
        listOf(Mode.SAVED to "Saved", Mode.COLLECTIONS to "Collections", Mode.RECENT to "Recently viewed").forEach { (value, label) ->
            addView(RadioButton(this@ShiftInViewLibraryActivity).apply {
                text = ShiftInViewI18n.t(this@ShiftInViewLibraryActivity, label)
                isChecked = value == mode
                minHeight = ShiftInViewUi.dp(this@ShiftInViewLibraryActivity, 48)
                setOnClickListener { mode = value; visibleItemLimit = INITIAL_VISIBLE_ITEMS; render() }
            })
        }
    }

    private fun buildViewModes(): RadioGroup = RadioGroup(this).apply {
        orientation = LinearLayout.HORIZONTAL
        listOf(
            ViewMode.CARDS to "Cards",
            ViewMode.COMPACT to "Compact",
            ViewMode.HEADLINES to "Headlines",
        ).forEach { (value, label) ->
            addView(RadioButton(this@ShiftInViewLibraryActivity).apply {
                text = ShiftInViewI18n.t(this@ShiftInViewLibraryActivity, label)
                isChecked = value == savedView
                minHeight = ShiftInViewUi.dp(this@ShiftInViewLibraryActivity, 48)
                setOnClickListener {
                    savedView = value
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(PREF_VIEW_MODE, value.name).apply()
                    visibleItemLimit = INITIAL_VISIBLE_ITEMS
                    renderCached()
                }
            })
        }
    }

    private fun loadViewMode(): ViewMode {
        val raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(PREF_VIEW_MODE, ViewMode.CARDS.name)
        return runCatching { ViewMode.valueOf(raw.orEmpty()) }.getOrDefault(ViewMode.CARDS)
    }

    private fun render() {
        if (!::host.isInitialized) return
        host.removeAllViews()
        val showSearch = mode != Mode.COLLECTIONS
        query.visibility = if (showSearch) View.VISIBLE else View.GONE
        sort.visibility = if (showSearch) View.VISIBLE else View.GONE
        viewModeHost.visibility = if (mode == Mode.SAVED) View.VISIBLE else View.GONE
        when (mode) {
            Mode.SAVED -> renderSaved()
            Mode.COLLECTIONS -> renderCollections()
            Mode.RECENT -> renderRecent()
        }
    }

    private fun renderSaved() {
        host.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "Loading saved developments…"), true))
        ShiftInViewLibraryRepository.loadSaved { rows -> savedCache = rows; renderCached() }
    }

    private fun renderRecent() {
        host.addView(ShiftInViewUi.quietButton(this, "Clear recently viewed") {
            ShiftInViewLibraryRepository.clearViewHistory { if (it) { recentCache = emptyList(); renderRecent() } }
        })
        host.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "Loading recent developments…"), true))
        ShiftInViewLibraryRepository.loadRecent { rows -> recentCache = rows; renderCached() }
    }

    private fun renderCached() {
        if (!::host.isInitialized || mode == Mode.COLLECTIONS) return
        host.removeAllViews()
        if (mode == Mode.RECENT) {
            host.addView(ShiftInViewUi.quietButton(this, "Clear recently viewed") {
                ShiftInViewLibraryRepository.clearViewHistory { if (it) { recentCache = emptyList(); renderCached() } }
            })
        }
        val source = if (mode == Mode.SAVED) savedCache else recentCache
        val needle = query.text?.toString().orEmpty().trim().lowercase()
        var rows = source.filter { item ->
            needle.isBlank() || listOf(item.title, item.note, item.eventType).plus(item.topics).plus(item.entities)
                .any { it.lowercase().contains(needle) }
        }
        rows = when (sort.selectedItemPosition) {
            1 -> rows.sortedByDescending { it.lastMaterialChangeAt?.seconds ?: 0L }
            2 -> rows.sortedByDescending { it.signalScore }
            3 -> rows.filter { item ->
                val saved = item.savedAt?.seconds ?: Long.MAX_VALUE
                (item.lastMaterialChangeAt?.seconds ?: 0L) > saved
            }.sortedByDescending { it.lastMaterialChangeAt?.seconds ?: 0L }
            else -> rows.sortedByDescending { (if (mode == Mode.SAVED) it.savedAt else it.lastViewedAt)?.seconds ?: 0L }
        }
        if (rows.isEmpty()) {
            host.addView(ShiftInViewUi.emptyState(this, if (mode == Mode.SAVED) "Nothing saved yet" else "No recent developments yet", if (needle.isBlank()) "Your Library will build as you use ShiftInView." else "Try a different search."))
            return
        }
        val visibleRows = rows.take(visibleItemLimit)
        visibleRows.forEach { addItem(it, allowUnsave = mode == Mode.SAVED) }
        if (visibleRows.size < rows.size) {
            host.addView(ShiftInViewUi.quietButton(this, "Show more") {
                visibleItemLimit += VISIBLE_ITEM_STEP
                renderCached()
            })
        }
    }

    private fun renderCollections() {
        val input = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewLibraryActivity, "Collection name"); minHeight = ShiftInViewUi.dp(this@ShiftInViewLibraryActivity, 48); maxLines = 1 }
        host.addView(input)
        host.addView(ShiftInViewUi.button(this, "Create collection") {
            ShiftInViewCollectionRepository.createCollection(input.text.toString()) { id ->
                if (id == null) shiftToast(ShiftInViewI18n.t(this, "Could not create collection")) else { input.setText(""); renderCollectionsList() }
            }
        })
        renderCollectionsList()
    }

    private fun renderCollectionsList() {
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; tag = COLLECTION_LIST_TAG }
        host.findViewWithTag<View>(COLLECTION_LIST_TAG)?.let(host::removeView)
        host.addView(list)
        ShiftInViewCollectionRepository.loadCollections { own ->
            ShiftInViewCollectionRepository.loadSharedWithMe { shared ->
                val rows = (own + shared).distinctBy { "${it.ownerUid}:${it.id}" }
                if (rows.isEmpty()) {
                    list.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No collections yet."), true)); return@loadSharedWithMe
                }
                rows.forEach { collection ->
                    val visibility = when (collection.visibility) { "public" -> "Public"; "shared" -> "Shared"; else -> "Private" }
                    list.addView(ShiftInViewUi.quietButton(this, "${collection.name} • ${collection.itemCount} • ${ShiftInViewI18n.t(this, visibility)}") {
                        startActivity(Intent(this, ShiftInViewCollectionDetailActivity::class.java)
                            .putExtra("collectionId", collection.id)
                            .putExtra("collectionName", collection.name)
                            .putExtra("ownerUid", collection.ownerUid))
                    })
                }
            }
        }
    }

    private fun addItem(item: ShiftInViewLibraryItem, allowUnsave: Boolean) {
        val changedSinceSaved = item.savedAt != null && item.lastMaterialChangeAt != null && item.lastMaterialChangeAt.seconds > item.savedAt.seconds
        val details = buildList {
            add("${ShiftInViewI18n.eventType(this@ShiftInViewLibraryActivity, item.eventType)} • ${ShiftInViewUi.signalBand(this@ShiftInViewLibraryActivity, item.signalScore)}")
            if (changedSinceSaved) add(ShiftInViewI18n.t(this@ShiftInViewLibraryActivity, "Updated since you saved this"))
            if (changedSinceSaved && item.lastMaterialChangeSummary.isNotBlank()) add(ShiftInViewMaterialChangePresenter.summary(this@ShiftInViewLibraryActivity, item.lastMaterialChangeKinds, item.lastMaterialChangeSummary))
            if (item.note.isNotBlank()) add("${ShiftInViewI18n.t(this@ShiftInViewLibraryActivity, "Note")}: ${item.note}")
        }.joinToString("\n")
        val displayDetails = when (savedView) {
            ViewMode.CARDS -> details
            ViewMode.COMPACT -> buildList {
                add("${ShiftInViewI18n.eventType(this@ShiftInViewLibraryActivity, item.eventType)} • ${ShiftInViewUi.signalBand(this@ShiftInViewLibraryActivity, item.signalScore)}")
                if (changedSinceSaved) add(ShiftInViewI18n.t(this@ShiftInViewLibraryActivity, "Updated since you saved this"))
                if (item.note.isNotBlank()) add("${ShiftInViewI18n.t(this@ShiftInViewLibraryActivity, "Note")}: ${item.note.take(80)}")
            }.joinToString("\n")
            ViewMode.HEADLINES -> "${ShiftInViewI18n.eventType(this@ShiftInViewLibraryActivity, item.eventType)} • ${ShiftInViewUi.signalBand(this@ShiftInViewLibraryActivity, item.signalScore)}"
        }
        val card = ShiftInViewUi.sectionCard(this, ShiftInViewDevelopmentPresentation.title(this, item), displayDetails)
        if (savedView == ViewMode.CARDS) {
            val artwork = ShiftInViewArtworkView(this).apply {
                bind(item.topics.firstOrNull() ?: item.entities.firstOrNull(), item.eventType, item.title)
                contentDescription = ShiftInViewI18n.t(this@ShiftInViewLibraryActivity, "Editorial visual for this development")
            }
            card.addView(
                artwork,
                0,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this, 132)).apply {
                    bottomMargin = ShiftInViewUi.dp(this@ShiftInViewLibraryActivity, 12)
                },
            )
        }
        if (savedView != ViewMode.HEADLINES) {
            val labelRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            ShiftInViewLabels.forLibraryItem(item).forEach { label -> labelRow.addView(ShiftInViewUi.pill(this@ShiftInViewLibraryActivity, label.text, label.tone)) }
            card.addView(android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(labelRow) })
        }
        val tags = ShiftInViewTags.typed(item.topics, item.entities, item.eventType, max = if (savedView == ViewMode.CARDS) 5 else 3)
        if (tags.isNotEmpty()) card.addView(ShiftInViewUi.typedTagStrip(this, tags))
        card.setOnClickListener { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", item.clusterId)) }
        if (allowUnsave && savedView != ViewMode.HEADLINES) {
            card.addView(ShiftInViewUi.quietButton(this, "Add or edit note") { showNoteDialog(item) })
            card.addView(ShiftInViewUi.quietButton(this, "Remove from saved") {
                ShiftInViewLibraryRepository.loadCluster(item.clusterId) { cluster ->
                    ShiftInViewLibraryRepository.unsave(item.clusterId) { ok ->
                        if (ok) { renderSaved(); if (cluster != null) ShiftInViewUndo.show(this, "Removed from saved") { ShiftInViewLibraryRepository.save(cluster) { renderSaved() } } }
                    }
                }
            })
        } else if (allowUnsave && savedView == ViewMode.HEADLINES) {
            card.addView(ShiftInViewUi.quietButton(this, "Remove from saved") {
                ShiftInViewLibraryRepository.unsave(item.clusterId) { ok -> if (ok) renderSaved() }
            })
        }
        ShiftInViewUi.addCard(host, card, this)
    }

    private fun showNoteDialog(item: ShiftInViewLibraryItem) {
        val input = EditText(this).apply { setText(item.note); hint = ShiftInViewI18n.t(this@ShiftInViewLibraryActivity, "Private note") }
        android.app.AlertDialog.Builder(this)
            .setTitle(ShiftInViewI18n.t(this, "Add or edit note")).setView(input)
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ -> ShiftInViewLibraryRepository.setSavedNote(item.clusterId, input.text.toString()) { if (it) renderSaved() } }
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }

    private enum class Mode { SAVED, COLLECTIONS, RECENT }
    private enum class ViewMode { CARDS, COMPACT, HEADLINES }
    private companion object {
        const val PREFS = "shiftinview_library_ui"
        const val PREF_VIEW_MODE = "saved_view_mode"
        const val COLLECTION_LIST_TAG = "shiftinview_collection_list"
        const val INITIAL_VISIBLE_ITEMS = 40
        const val VISIBLE_ITEM_STEP = 40
    }
}
