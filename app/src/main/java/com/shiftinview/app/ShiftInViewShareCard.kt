package com.shiftinview.app

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object ShiftInViewShareCard {
    fun share(activity: Activity, cluster: ShiftInViewStoryCluster, summary: String, sourceUrl: String = "") {
            val title = ShiftInViewDevelopmentPresentation.title(activity, cluster)
            val visibleSummary = ShiftInViewDevelopmentPresentation.summary(activity, cluster, summary)
            val bitmap = render(activity, cluster, title, visibleSummary)
            val file = File(activity.cacheDir, "shiftinview-share-${cluster.id.take(40)}.png")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.shiftinview.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); putExtra(Intent.EXTRA_TEXT, buildString { append(ShiftInViewShare.portableDevelopmentLink(activity, cluster.id, sourceUrl)); append("\nShiftInView") }); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(intent, ShiftInViewI18n.t(activity, "Share summary card")))
    }

    fun save(activity: Activity, cluster: ShiftInViewStoryCluster, summary: String) {
            val title = ShiftInViewDevelopmentPresentation.title(activity, cluster)
            val visibleSummary = ShiftInViewDevelopmentPresentation.summary(activity, cluster, summary)
            val bitmap = render(activity, cluster, title, visibleSummary)
            val name = "ShiftInView-${cluster.id.take(32)}-${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                val dir = File(activity.getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES), "ShiftInView").apply { mkdirs() }
                val file = File(dir, name)
                runCatching { FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
                    .onSuccess {
                        android.media.MediaScannerConnection.scanFile(activity, arrayOf(file.absolutePath), arrayOf("image/png"), null)
                        activity.shiftToast(ShiftInViewI18n.t(activity, "Summary card saved"))
                    }
                    .onFailure { activity.shiftToast(ShiftInViewI18n.t(activity, "Could not save image")) }
                return
            }
            val resolver = activity.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ShiftInView")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri == null) {
                activity.shiftToast(ShiftInViewI18n.t(activity, "Could not save image"))
                return
            }
            runCatching {
                resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0); resolver.update(uri, values, null, null)
            }.onSuccess {
                activity.shiftToast(ShiftInViewI18n.t(activity, "Summary card saved"))
            }.onFailure {
                resolver.delete(uri, null, null)
                activity.shiftToast(ShiftInViewI18n.t(activity, "Could not save image"))
            }
    }

    private fun render(activity: Activity, cluster: ShiftInViewStoryCluster, title: String, summary: String): Bitmap {
        val width = 1080
        val height = 1350
        val margin = 86
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(248, 249, 251))

        val brand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(22, 35, 58); textSize = 42f; typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText("ShiftInView", margin.toFloat(), 110f, brand)
        val line = Paint().apply { color = Color.rgb(210, 215, 223); strokeWidth = 3f }
        canvas.drawLine(margin.toFloat(), 145f, (width - margin).toFloat(), 145f, line)

        var y = 215
        y += drawText(canvas, title, margin, y, width - margin * 2, 58f, true, Color.rgb(24, 29, 38)) + 36
        val signal = "${ShiftInViewI18n.t(activity, "Signal")}: ${ShiftInViewUi.signalBand(activity, cluster.signalScore)}"
        y += drawText(canvas, signal, margin, y, width - margin * 2, 32f, true, Color.rgb(52, 69, 92)) + 32
        if (summary.isNotBlank()) {
            y += drawText(canvas, summary.take(720), margin, y, width - margin * 2, 35f, false, Color.rgb(48, 54, 64)) + 38
        }
        if (cluster.lastMaterialChangeSummary.isNotBlank() && y < 1120) {
            y += drawText(canvas, ShiftInViewI18n.t(activity, "Latest meaningful change"), margin, y, width - margin * 2, 30f, true, Color.rgb(52, 69, 92)) + 12
            drawText(canvas, ShiftInViewMaterialChangePresenter.summary(activity, cluster.lastMaterialChangeKinds, cluster.lastMaterialChangeSummary).take(420), margin, y, width - margin * 2, 31f, false, Color.rgb(48, 54, 64))
        }
        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(100, 108, 120); textSize = 25f }
        canvas.drawText("ShiftInView · ${ShiftInViewI18n.t(activity, "Shared summary")}", margin.toFloat(), 1280f, footer)
        return bitmap
    }

    private fun drawText(canvas: Canvas, text: String, x: Int, y: Int, width: Int, size: Float, bold: Boolean, color: Int): Int {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; this.color = color; typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setMaxLines(8)
            .build()
        canvas.save(); canvas.translate(x.toFloat(), y.toFloat()); layout.draw(canvas); canvas.restore()
        return layout.height
    }
}
