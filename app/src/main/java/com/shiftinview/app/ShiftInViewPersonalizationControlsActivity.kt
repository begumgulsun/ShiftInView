package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.widget.LinearLayout

class ShiftInViewPersonalizationControlsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Recommendation controls",
            ShiftInViewI18n.t(this, "Review hidden sources and reset learned recommendation tuning without deleting your follows or saved items."),
        )
        finishShiftScreen(root)

        body.addView(ShiftInViewUi.section(this, "Hidden sources"))
        val hidden = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(hidden)
        loadHidden(hidden)

        body.addView(ShiftInViewUi.section(this, "Muted topics"))
        val muted = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(muted)
        loadMuted(muted)

        body.addView(ShiftInViewUi.section(this, "Recommendation tuning"))
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                ShiftInViewI18n.t(this, "Resetting tuning clears More/Less feedback only. Interests, follows, saved items and hidden sources are kept."),
                true,
            )
        )
        body.addView(ShiftInViewUi.button(this, "Reset recommendation tuning") {
            ShiftInViewPersonalizationRepository.resetRecommendationTuning { ok ->
                shiftToast(ShiftInViewI18n.t(this, if (ok) "Recommendation tuning reset" else "Could not reset recommendations"))
            }
        })

        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Temporary private reading", "Geçici özel okuma")))
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "Use this when you want to research something without teaching ShiftInView that it is a new long-term interest. It lasts only until the app process closes or you turn it off.",
            "Bir konuyu araştırırken ShiftInView'e bunun yeni ve kalıcı ilgi alanın olduğunu öğretmek istemiyorsan kullan. Uygulama kapanana veya sen kapatana kadar sürer."), true))
        val privateReading = android.widget.CheckBox(this).apply {
            text = ShiftInViewProductCopy.text(this@ShiftInViewPersonalizationControlsActivity, "This session should not affect my reading history", "Bu oturum okuma geçmişimi etkilemesin")
            isChecked = ShiftInViewPrivateReadingSession.isPaused()
            minHeight = ShiftInViewUi.dp(this@ShiftInViewPersonalizationControlsActivity, 48)
            setOnCheckedChangeListener { _, checked ->
                ShiftInViewPrivateReadingSession.setPaused(checked)
                shiftToast(ShiftInViewProductCopy.text(this@ShiftInViewPersonalizationControlsActivity,
                    if (checked) "Temporary private reading is on" else "Normal reading history is on",
                    if (checked) "Geçici özel okuma açık" else "Normal okuma geçmişi açık"))
            }
        }
        body.addView(privateReading)

        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Reading history", "Okuma geçmişi")))
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "Reading history helps personalize recommendations and private progress. You can clear it without deleting follows, saved items, posts or collections.",
            "Okuma geçmişi önerileri ve kişisel ilerlemeyi uyarlamaya yardımcı olur. Takiplerini, kayıtlarını, postlarını veya koleksiyonlarını silmeden temizleyebilirsin."), true))
        body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Clear reading history", "Okuma geçmişini temizle")) {
            AlertDialog.Builder(this)
                .setTitle(ShiftInViewProductCopy.text(this, "Clear reading history?", "Okuma geçmişi temizlensin mi?"))
                .setMessage(ShiftInViewProductCopy.text(this, "This resets history-based recommendations and reading-related milestone progress. Explicit follows and saved items stay intact.", "Bu işlem geçmişe dayalı önerileri ve okumayla ilgili milestone ilerlemesini sıfırlar. Açık takiplerin ve kayıtların korunur."))
                .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
                .setPositiveButton(ShiftInViewProductCopy.text(this, "Clear", "Temizle")) { _, _ ->
                    ShiftInViewPersonalizationRepository.clearReadingHistory { ok ->
                        shiftToast(ShiftInViewProductCopy.text(this, if (ok) "Reading history cleared" else "Could not clear reading history", if (ok) "Okuma geçmişi temizlendi" else "Okuma geçmişi temizlenemedi"))
                    }
                }.show()
        })
    }

    private fun loadMuted(host: LinearLayout) {
        ShiftInViewMuteRepository.loadActive { rows ->
            host.removeAllViews()
            if (rows.isEmpty()) { host.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No muted topics."), true)); return@loadActive }
            rows.forEach { mute -> host.addView(ShiftInViewUi.quietButton(this, "${mute.label} • ${ShiftInViewI18n.t(this, "Tap to unmute")}") {
                ShiftInViewMuteRepository.unmute(mute.type, mute.label) { if (it) loadMuted(host) }
            }) }
        }
    }

    private fun loadHidden(host: LinearLayout) {
        ShiftInViewPersonalizationRepository.loadHiddenSources { rows ->
            host.removeAllViews()
            if (rows.isEmpty()) {
                host.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No hidden sources."), true))
                return@loadHiddenSources
            }
            rows.forEach { source ->
                host.addView(
                    ShiftInViewUi.quietButton(this, "${source.source}${if (source.domain.isBlank()) "" else " • ${source.domain}"}\n${ShiftInViewI18n.t(this, "Tap to unhide")}") {
                        ShiftInViewPersonalizationRepository.unhideSource(source.id) { if (it) loadHidden(host) }
                    }
                )
            }
        }
    }
}
