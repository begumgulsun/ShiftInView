package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import java.io.OutputStream

/** Exports a ShiftInView development brief, never the publisher's full copyrighted article body. */
object ShiftInViewPdfExporter {
    private var pending: Pending? = null
    private data class Pending(val cluster: ShiftInViewStoryCluster, val article: ShiftInViewArticleCard?, val insight: ShiftInViewArticleInsight?)

    fun chooseDestination(activity: Activity, cluster: ShiftInViewStoryCluster, article: ShiftInViewArticleCard?, insight: ShiftInViewArticleInsight?) {
        pending = Pending(cluster, article, insight)
        val safe = cluster.title.replace(Regex("[^A-Za-z0-9_-]+"), "-").trim('-').take(48).ifBlank { "development" }
        activity.startActivityForResult(
            Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/pdf"
                putExtra(Intent.EXTRA_TITLE, "ShiftInView-$safe.pdf")
            },
            REQUEST_CODE,
        )
    }

    fun handleResult(activity: Activity, requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode != REQUEST_CODE) return false
        val item = pending.also { pending = null } ?: return true
        if (resultCode != Activity.RESULT_OK) return true
        val uri = data?.data ?: return true
        val ok = runCatching {
            activity.contentResolver.openOutputStream(uri)?.use { out -> write(out, item) } ?: error("No output stream")
        }.isSuccess
        activity.shiftToast(ShiftInViewI18n.t(activity, if (ok) "PDF saved" else "Could not save PDF"))
        return true
    }

    private fun write(out: OutputStream, item: Pending) {
        val pdf = PdfDocument()
        var page: PdfDocument.Page? = null
        try {
            val pageWidth = 595
            val pageHeight = 842
            val left = 44f
            val right = 44f
            val bottom = 52f
            val bodyWidth = pageWidth - left - right
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 21f; isFakeBoldText = true }
            val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13f; isFakeBoldText = true }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f }
            var pageNumber = 0
            var y = 0f

            fun newPage() {
                page?.let(pdf::finishPage)
                pageNumber += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                y = 50f
                page!!.canvas.drawText("ShiftInView", left, y, hPaint)
                page!!.canvas.drawText("Development intelligence brief", left, y + 16f, mutedPaint)
                y += 42f
            }

            fun ensure(height: Float) { if (page == null || y + height > pageHeight - bottom) newPage() }
            fun lines(text: String, paint: Paint): List<String> {
                val words = text.replace("\n", " \n ").split(Regex("\\s+"))
                val outLines = mutableListOf<String>(); var line = ""
                for (word in words) {
                    if (word == "\\n") { if (line.isNotBlank()) outLines += line; line = ""; continue }
                    val next = if (line.isBlank()) word else "$line $word"
                    if (paint.measureText(next) <= bodyWidth) line = next else { if (line.isNotBlank()) outLines += line; line = word }
                }
                if (line.isNotBlank()) outLines += line
                return outLines
            }
            fun paragraph(text: String, paint: Paint = bodyPaint, gap: Float = 10f) {
                if (text.isBlank()) return
                for (line in lines(text, paint)) { ensure(16f); page!!.canvas.drawText(line, left, y, paint); y += 14f }
                y += gap
            }
            fun heading(text: String) { ensure(25f); page!!.canvas.drawText(text, left, y, hPaint); y += 19f }

            newPage()
            for (line in lines(item.cluster.title, titlePaint)) { ensure(27f); page!!.canvas.drawText(line, left, y, titlePaint); y += 25f }
            y += 8f
            paragraph("${item.cluster.eventType} • ${item.cluster.sourceCount} sources • Signal ${"%.0f".format(item.cluster.signalScore)}", mutedPaint)
            val tags = (item.cluster.topics.map { "#$it" } + item.cluster.entities.map { "#$it" }).distinct().joinToString("  ")
            paragraph(tags, mutedPaint)
            item.article?.summary?.takeIf(String::isNotBlank)?.let { heading("Summary"); paragraph(it) }
            item.insight?.let { insight ->
                if (insight.whyItMatters.isNotBlank()) { heading("Why it matters"); paragraph(insight.whyItMatters) }
                if (insight.whatChanges.isNotBlank()) { heading("What changes"); paragraph(insight.whatChanges) }
                if (insight.whatToWatchNext.isNotBlank()) { heading("What to watch next"); paragraph(insight.whatToWatchNext) }
            }
            heading("Evidence context")
            paragraph("ShiftInView separates intelligence assessment from reader popularity. This PDF contains ShiftInView's own development summary and metadata, not the publisher's full article body.")
            item.article?.let { article ->
                paragraph("Primary source: ${article.sourceName}\n${article.canonicalUrl.ifBlank { article.sourceUrl }}", mutedPaint)
            }
            page?.let(pdf::finishPage); page = null
            pdf.writeTo(out)
        } finally { runCatching { page?.let(pdf::finishPage) }; pdf.close() }
    }

    const val REQUEST_CODE = 9421
}
