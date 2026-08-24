package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.text.Editable
import android.text.TextWatcher
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner

class ShiftInViewAdvancedSearchActivity : Activity() {
    private lateinit var query: EditText
    private lateinit var eventType: EditText
    private lateinit var topic: EditText
    private lateinit var entity: EditText
    private lateinit var source: EditText
    private lateinit var hashtag: EditText
    private lateinit var dateFrom: EditText
    private lateinit var dateTo: EditText
    private lateinit var country: EditText
    private lateinit var sector: EditText
    private lateinit var author: EditText
    private lateinit var signalMin: EditText
    private lateinit var sourceType: Spinner
    private lateinit var postFormat: Spinner
    private lateinit var highSignal: CheckBox
    private lateinit var primary: CheckBox
    private lateinit var alert: CheckBox
    private lateinit var sort: Spinner

    private val sortKeys = listOf("relevance", "newest", "signal")
    private val sourceTypeKeys = listOf("", "primary", "research", "government", "company_announcement", "secondary")
    private val postFormatKeys = listOf("", "discussion", "question", "takeaway", "other")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Advanced search",
            "Combine development, source, date, signal and community filters. Leave the text query blank to browse by filters only.",
        )
        finishShiftScreen(root)

        query = field("Search ShiftInView", "query")
        topic = field("Topic (optional)", "topic")
        entity = field("Entity (optional)", "entity")
        hashtag = field("Hashtag (optional)", "hashtag")
        eventType = field("Event type (optional)", "eventType")
        sector = field("Sector / category (optional)", "sector")
        source = field("Source (optional)", "source")
        country = field("Country / region (optional)", "country")
        author = field("Reader / author handle (optional)", "author")
        dateFrom = field("From date YYYY-MM-DD", "dateFrom")
        dateTo = field("To date YYYY-MM-DD", "dateTo")
        signalMin = field("Minimum Signal Score 0–100", "signalMin").apply { inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL }

        sourceType = spinner(sourceTypeKeys, "sourceType") { key -> if (key.isBlank()) ShiftInViewI18n.t(this, "Any source type") else ShiftInViewI18n.status(this, key) }
        postFormat = spinner(postFormatKeys, "postFormat") { key -> if (key.isBlank()) ShiftInViewI18n.t(this, "Any community format") else ShiftInViewI18n.t(this, key.replaceFirstChar(Char::uppercase)) }
        highSignal = CheckBox(this).apply { text = ShiftInViewI18n.t(this@ShiftInViewAdvancedSearchActivity, "High Signal only"); isChecked = intent.getBooleanExtra("highSignalOnly", false) }
        primary = CheckBox(this).apply { text = ShiftInViewI18n.t(this@ShiftInViewAdvancedSearchActivity, "Primary / research / official source available"); isChecked = intent.getBooleanExtra("primarySourceOnly", false) }
        alert = CheckBox(this).apply { text = ShiftInViewI18n.t(this@ShiftInViewAdvancedSearchActivity, "Alert me when this search has a new matching development"); isChecked = intent.getBooleanExtra("alertEnabled", false) }
        sort = Spinner(this).apply {
            adapter = ArrayAdapter(this@ShiftInViewAdvancedSearchActivity, android.R.layout.simple_spinner_dropdown_item, sortKeys.map { ShiftInViewI18n.t(this@ShiftInViewAdvancedSearchActivity, it.replaceFirstChar(Char::uppercase)) })
            setSelection(sortKeys.indexOf(intent.getStringExtra("sort").orEmpty()).takeIf { it >= 0 } ?: 0)
        }

        val suggestionHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val candidates = mutableListOf<String>()
        fun renderSuggestions(prefix: String = query.text.toString()) {
            suggestionHost.removeAllViews()
            val clean = prefix.trim()
            val recent = ShiftInViewRecentSearches.load(this)
            val matches = (recent + candidates).distinctBy { it.lowercase() }
                .filter { clean.isBlank() || it.contains(clean, ignoreCase = true) }
                .take(6)
            if (matches.isNotEmpty()) {
                suggestionHost.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, if (clean.isBlank()) "Recent & suggested" else "Suggestions", if (clean.isBlank()) "Son ve önerilen" else "Öneriler"), true))
                matches.forEach { value -> suggestionHost.addView(ShiftInViewUi.quietButton(this, value) { query.setText(value); query.setSelection(value.length) }) }
            }
        }
        ShiftInViewContentRepository.loadTrends { rows -> candidates.clear(); candidates.addAll(rows.take(24).map { it.displayName }); renderSuggestions() }
        query.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = renderSuggestions(s?.toString().orEmpty())
            override fun afterTextChanged(s: Editable?) = Unit
        })
        body.addView(suggestionHost)
        body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Clear recent searches", "Son aramaları temizle")) { ShiftInViewRecentSearches.clear(this); renderSuggestions() })

        body.addView(ShiftInViewUi.section(this, "Development"))
        listOf(query, topic, entity, hashtag, eventType, sector).forEach(body::addView)
        body.addView(ShiftInViewUi.section(this, "Source & time"))
        listOf(source, sourceType, country, dateFrom, dateTo).forEach(body::addView)
        body.addView(ShiftInViewUi.section(this, "Community"))
        listOf(author, postFormat).forEach(body::addView)
        body.addView(ShiftInViewUi.section(this, "Signal & sorting"))
        listOf(signalMin, highSignal, primary, sort).forEach(body::addView)

        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(ShiftInViewUi.button(this, "Run search") { runSearch(currentFilters(), results) })
        body.addView(alert)
        body.addView(ShiftInViewUi.quietButton(this, "Save search") {
            val filters = currentFilters()
            if (!datesAreValid(filters)) {
                shiftToast(ShiftInViewI18n.t(this, "Use valid YYYY-MM-DD dates.")); return@quietButton
            }
            if (query.text.toString().trim().length < 2 && filtersIsEmpty(filters)) {
                shiftToast(ShiftInViewI18n.t(this, "Add a query or at least one filter.")); return@quietButton
            }
            val requestedAlert = alert.isChecked
            val serverAlertSupported = supportsServerAlert(query.text.toString(), filters)
            ShiftInViewSavedSearchRepository.save(query.text.toString(), filters, requestedAlert && serverAlertSupported) { ok ->
                val message = when {
                    !ok -> "Could not save search"
                    requestedAlert && !serverAlertSupported -> "Search saved. Alerts need a text query and development-level filters; this search remains reusable without alerts."
                    else -> "Search saved"
                }
                shiftToast(ShiftInViewI18n.t(this, message))
            }
        })
        body.addView(ShiftInViewUi.quietButton(this, "View saved searches") { startActivity(Intent(this, ShiftInViewSavedSearchesActivity::class.java)) })
        body.addView(ShiftInViewUi.section(this, "Results"))
        body.addView(results)

        if (query.text.toString().trim().length >= 2 || !filtersIsEmpty(currentFilters())) runSearch(currentFilters(), results)
    }

    private fun field(hint: String, extra: String) = EditText(this).apply {
        this.hint = ShiftInViewI18n.t(this@ShiftInViewAdvancedSearchActivity, hint)
        setText(intent.getStringExtra(extra).orEmpty())
        minHeight = ShiftInViewUi.dp(this@ShiftInViewAdvancedSearchActivity, 48)
        maxLines = 2
    }

    private fun spinner(keys: List<String>, extra: String, label: (String) -> String) = Spinner(this).apply {
        adapter = ArrayAdapter(this@ShiftInViewAdvancedSearchActivity, android.R.layout.simple_spinner_dropdown_item, keys.map(label))
        setSelection(keys.indexOf(intent.getStringExtra(extra).orEmpty()).takeIf { it >= 0 } ?: 0)
    }

    private fun currentFilters() = ShiftInViewSearchFilters(
        eventType = eventType.text.toString().trim(),
        topic = topic.text.toString().trim(),
        entity = entity.text.toString().trim(),
        source = source.text.toString().trim(),
        highSignalOnly = highSignal.isChecked,
        primarySourceOnly = primary.isChecked,
        sort = sortKeys[sort.selectedItemPosition],
        hashtag = hashtag.text.toString().trim(),
        dateFrom = dateFrom.text.toString().trim(),
        dateTo = dateTo.text.toString().trim(),
        country = country.text.toString().trim(),
        sector = sector.text.toString().trim(),
        postFormat = postFormatKeys[postFormat.selectedItemPosition],
        author = author.text.toString().trim(),
        sourceType = sourceTypeKeys[sourceType.selectedItemPosition],
        signalMin = signalMin.text.toString().toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0,
    )

    private fun filtersIsEmpty(f: ShiftInViewSearchFilters) =
        f.eventType.isBlank() && f.topic.isBlank() && f.entity.isBlank() && f.source.isBlank() && !f.highSignalOnly && !f.primarySourceOnly &&
            f.hashtag.isBlank() && f.dateFrom.isBlank() && f.dateTo.isBlank() && f.country.isBlank() && f.sector.isBlank() && f.postFormat.isBlank() &&
            f.author.isBlank() && f.sourceType.isBlank() && f.signalMin <= 0.0

    private fun validDay(value: String): Boolean {
        if (value.isBlank()) return true
        return runCatching {
            val parser = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { isLenient = false }
            parser.parse(value.trim()) != null
        }.getOrDefault(false)
    }

    private fun datesAreValid(filters: ShiftInViewSearchFilters): Boolean =
        validDay(filters.dateFrom) && validDay(filters.dateTo) && (
            filters.dateFrom.isBlank() || filters.dateTo.isBlank() ||
                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { isLenient = false }.parse(filters.dateFrom)!!.time <=
                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { isLenient = false }.parse(filters.dateTo)!!.time
        )

    private fun supportsServerAlert(text: String, filters: ShiftInViewSearchFilters): Boolean =
        text.trim().length >= 2 && filters.hashtag.isBlank() && filters.author.isBlank() && filters.postFormat.isBlank() &&
            filters.country.isBlank() && filters.sourceType.isBlank() && filters.dateFrom.isBlank() && filters.dateTo.isBlank()

    private fun runSearch(filters: ShiftInViewSearchFilters, host: LinearLayout) {
        val text = query.text.toString().trim()
        if (!datesAreValid(filters)) { host.removeAllViews(); host.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "Use valid YYYY-MM-DD dates."), true)); return }
        if (text.length == 1) { host.removeAllViews(); host.addView(ShiftInViewUi.bodyText(this, "Enter at least two characters, or clear the text query and use filters.", true)); return }
        if (text.isBlank() && filtersIsEmpty(filters)) { host.removeAllViews(); host.addView(ShiftInViewUi.bodyText(this, "Add a query or at least one filter.", true)); return }
        if (text.length >= 2) ShiftInViewRecentSearches.remember(this, text)
        host.removeAllViews(); host.addView(ShiftInViewUi.bodyText(this, "Searching…", true))
        fun consume(load: ShiftInViewRankedLoad, closestFromSearch: Boolean = false) {
            val baseRows = filters.apply(load.rows)
            ShiftInViewSocialRepository.loadShareClusterIdsForFilters(filters.hashtag, filters.author, filters.postFormat) { socialIds ->
                host.removeAllViews()
                val rows = if (socialIds == null) baseRows else baseRows.filter { it.cluster.id in socialIds }
                if (load.errorMessage.isNotBlank() && rows.isNotEmpty()) host.addView(ShiftInViewUi.bodyText(this, load.errorMessage, true))
                fun render(resultRows: List<ShiftInViewRankedCluster>, closest: Boolean = false) {
                    if (closest) host.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "No exact match. Closest results:", "Tam eşleşme bulunamadı. En yakın sonuçlar:"), true))
                    resultRows.forEach { row ->
                        val card = ShiftInViewUi.clusterCard(this, row)
                        card.setOnClickListener { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", row.cluster.id)) }
                        ShiftInViewUi.addCard(host, card, this)
                    }
                }
                if (rows.isNotEmpty()) {
                    render(rows, closest = closestFromSearch)
                } else if (text.length >= 2) {
                    host.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "No exact match. Looking for the closest developments…", "Tam eşleşme yok. En yakın gelişmeler aranıyor…"), true))
                    ShiftInViewProductRepository.loadRecentClustersChecked(600, 180) { fallback ->
                        val candidates = filters.apply(fallback.rows).let { base -> if (socialIds == null) base else base.filter { it.cluster.id in socialIds } }
                            .map { row -> row to ShiftInViewSearchPolicy.similarityScore(row.cluster.title, row.cluster.eventType, row.cluster.topics, row.cluster.entities, row.cluster.sourceNames, text) }
                            .filter { it.second >= 0.30 }
                            .sortedByDescending { it.second }
                            .take(8)
                            .map { it.first }
                        host.removeAllViews()
                        if (candidates.isEmpty()) host.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "No close results found yet.", "Henüz yakın bir sonuç bulunamadı."), true)) else render(candidates, closest = true)
                    }
                } else {
                    host.addView(ShiftInViewUi.bodyText(this, "No matching developments found.", true))
                }
            }
        }
        if (text.length >= 2) {
            ShiftInViewProductRepository.searchChecked(text) { searchLoad ->
                consume(
                    ShiftInViewRankedLoad(
                        rows = searchLoad.rows,
                        partial = searchLoad.partial,
                        errorMessage = searchLoad.errorMessage,
                    ),
                    closestFromSearch = searchLoad.closestFallback,
                )
            }
        } else {
            ShiftInViewProductRepository.loadRecentClustersChecked(600, 180) { load -> consume(load) }
        }
    }
}
