package com.shiftinview.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.content.Context
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import kotlin.math.max

/**
 * Small dependency-free image pipeline for ShiftInView media.
 * Uses bounded decode + RAM cache + private disk cache so a visual feed does not repeatedly
 * download or decode full-resolution publisher images while scrolling.
 */
object ShiftInViewImageLoader {
    private val executor = Executors.newFixedThreadPool(4)
    private val main = Handler(Looper.getMainLooper())
    private val memory = object : LruCache<String, Bitmap>(32 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private const val MAX_REMOTE_BYTES = 10 * 1024 * 1024
    private const val DISK_TTL_MS = 5L * 24 * 60 * 60 * 1000


    /** Warm a small set of imminent feed images into the private disk/RAM cache without touching UI. */
    fun prefetch(context: Context, urls: List<String>) {
        val clean = urls.asSequence().map(String::trim).filter { it.startsWith("https://") }.distinct().take(8).toList()
        if (clean.isEmpty()) return
        val cacheDir = File(context.cacheDir, "shiftinview_images").apply { mkdirs() }
        val width = context.resources.displayMetrics.widthPixels.coerceIn(320, 1600)
        val height = (width * 2 / 3).coerceAtMost(1200)
        clean.forEach { value ->
            if (memory.get(value) != null) return@forEach
            executor.execute {
                loadHttps(value, cacheDir, width, height)?.let { bitmap -> memory.put(value, bitmap) }
            }
        }
    }

    fun load(view: ImageView, rawUrl: String, onVisibility: (Boolean) -> Unit = {}) {
        val value = rawUrl.trim()
        view.tag = value
        if (value.isBlank()) { view.setImageDrawable(null); onVisibility(false); return }
        if (value.startsWith("android.resource://")) {
            runCatching { view.setImageURI(Uri.parse(value)) }
                .onSuccess { onVisibility(view.drawable != null) }
                .onFailure { view.setImageDrawable(null); onVisibility(false) }
            return
        }
        memory.get(value)?.let { bitmap -> view.setImageBitmap(bitmap); onVisibility(true); return }

        val targetWidth = max(view.width, view.resources.displayMetrics.widthPixels).coerceAtMost(1600)
        val targetHeight = max(view.height, targetWidth * 2 / 3).coerceAtMost(1200)
        val cacheDir = File(view.context.cacheDir, "shiftinview_images").apply { mkdirs() }
        val resolver = view.context.contentResolver
        onVisibility(false)
        executor.execute {
            val bitmap = when {
                value.startsWith("https://") -> loadHttps(value, cacheDir, targetWidth, targetHeight)
                value.startsWith("content://") || value.startsWith("file://") -> runCatching {
                    resolver.openInputStream(Uri.parse(value))?.use { input ->
                        val bytes = input.readBytes().takeIf { it.size <= MAX_REMOTE_BYTES }
                        bytes?.let { decodeBounded(it, targetWidth, targetHeight) }
                    }
                }.getOrNull()
                else -> null
            }
            if (bitmap != null) memory.put(value, bitmap)
            main.post {
                if (view.tag == value) {
                    if (bitmap != null) view.setImageBitmap(bitmap) else view.setImageDrawable(null)
                    onVisibility(bitmap != null)
                }
            }
        }
    }

    private fun loadHttps(value: String, cacheDir: File, targetWidth: Int, targetHeight: Int): Bitmap? {
        val file = File(cacheDir, sha256(value) + ".img")
        if (file.isFile && file.length() in 1..MAX_REMOTE_BYTES.toLong() && System.currentTimeMillis() - file.lastModified() < DISK_TTL_MS) {
            decodeFileBounded(file, targetWidth, targetHeight)?.let { return it }
        }
        return runCatching {
            val connection = URL(value).openConnection() as HttpURLConnection
            connection.connectTimeout = 4_500
            connection.readTimeout = 6_500
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "ShiftInView/1.0")
            val length = connection.contentLengthLong
            if (length > MAX_REMOTE_BYTES) { connection.disconnect(); return@runCatching null }
            val bytes = connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                val out = java.io.ByteArrayOutputStream()
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_REMOTE_BYTES) return@use null
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
            connection.disconnect()
            if (bytes == null || bytes.isEmpty()) null else {
                runCatching { file.writeBytes(bytes) }
                decodeBounded(bytes, targetWidth, targetHeight)
            }
        }.getOrNull()
    }

    private fun decodeFileBounded(file: File, targetWidth: Int, targetHeight: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val options = BitmapFactory.Options().apply { inSampleSize = sample(bounds.outWidth, bounds.outHeight, targetWidth, targetHeight) }
        BitmapFactory.decodeFile(file.absolutePath, options)
    }.getOrNull()

    private fun decodeBounded(bytes: ByteArray, targetWidth: Int, targetHeight: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val options = BitmapFactory.Options().apply { inSampleSize = sample(bounds.outWidth, bounds.outHeight, targetWidth, targetHeight) }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }.getOrNull()

    private fun sample(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var value = 1
        while (width / (value * 2) >= targetWidth && height / (value * 2) >= targetHeight) value *= 2
        return value.coerceAtLeast(1)
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}
