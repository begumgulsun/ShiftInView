package com.shiftinview.app

import android.content.Context
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import java.security.MessageDigest

/**
 * On-device translation for ShiftInView's short presentation layer only.
 * Full source articles stay untouched and always remain accessible in their original language.
 */
object ShiftInViewTranslationManager {
    data class Presentation(val title: String, val summary: String, val translated: Boolean)

    fun translateText(context: Context, text: String, onResult: (String, Boolean) -> Unit) {
        if (text.isBlank()) return onResult(text, false)
        translatePresentation(context, text, "") { result -> onResult(result.title, result.translated) }
    }

    fun translatePresentation(context: Context, title: String, summary: String, onResult: (Presentation) -> Unit) {
        if (title.isBlank()) return onResult(Presentation(title, summary, false))
        val target = if (ShiftInViewI18n.isTurkish(context)) TranslateLanguage.TURKISH else TranslateLanguage.ENGLISH
        val prefs = context.getSharedPreferences("shiftinview_translation_cache", Context.MODE_PRIVATE)
        val key = hash("$target\n$title\n$summary")
        val cachedTitle = prefs.getString("${key}_title", null)
        if (cachedTitle != null) return onResult(Presentation(cachedTitle, prefs.getString("${key}_summary", summary).orEmpty(), true))

        val joined = listOf(title, summary).filter(String::isNotBlank).joinToString("\n")
        LanguageIdentification.getClient().identifyLanguage(joined)
            .addOnSuccessListener { languageTag ->
                val source = TranslateLanguage.fromLanguageTag(languageTag)
                if (source == null || source == target || languageTag == "und") return@addOnSuccessListener onResult(Presentation(title, summary, false))
                val translator = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build())
                translator.downloadModelIfNeeded(DownloadConditions.Builder().requireWifi().build())
                    .continueWithTask { translator.translate(joined) }
                    .addOnSuccessListener { translated ->
                        val parts = translated.split("\n", limit = 2)
                        val result = Presentation(parts.firstOrNull().orEmpty().ifBlank { title }, parts.getOrNull(1).orEmpty().ifBlank { summary }, true)
                        prefs.edit().putString("${key}_title", result.title).putString("${key}_summary", result.summary).apply()
                        onResult(result)
                    }
                    .addOnFailureListener { onResult(Presentation(title, summary, false)) }
                    .addOnCompleteListener { translator.close() }
            }
            .addOnFailureListener { onResult(Presentation(title, summary, false)) }
    }

    private fun hash(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)
}
