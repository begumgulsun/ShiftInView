package com.shiftinview.app

import android.app.Activity
import android.speech.tts.TextToSpeech
import java.util.Locale

class ShiftInViewBriefingSpeech(private val activity: Activity) {
    private var tts: TextToSpeech? = null
    private var pendingText: String? = null

    fun speak(text: String) {
        if (text.isBlank()) return
        pendingText = text
        if (tts != null) {
            speakReady(text)
            return
        }
        tts = TextToSpeech(activity) { status ->
            if (status != TextToSpeech.SUCCESS) return@TextToSpeech
            val locale = if (ShiftInViewI18n.isTurkish(activity)) Locale("tr", "TR") else Locale.ENGLISH
            tts?.language = locale
            pendingText?.let(::speakReady)
        }
    }

    private fun speakReady(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "shiftinview_brief")
    }

    fun stop() { tts?.stop() }
    fun shutdown() { tts?.stop(); tts?.shutdown(); tts = null }
}
