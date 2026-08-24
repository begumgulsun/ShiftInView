package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import java.io.IOException
import java.util.TimeZone

class ShiftInViewPrivacyAccountActivity : Activity() {
    private lateinit var push: CheckBox
    private lateinit var breaking: CheckBox
    private lateinit var research: CheckBox
    private lateinit var forecasts: CheckBox
    private lateinit var social: CheckBox
    private lateinit var digests: CheckBox
    private lateinit var mentions: CheckBox
    private lateinit var followers: CheckBox
    private lateinit var savedSearches: CheckBox
    private lateinit var materialChanges: CheckBox
    private lateinit var coauthors: CheckBox
    private lateinit var quiet: CheckBox
    private lateinit var quietStart: EditText
    private lateinit var quietEnd: EditText
    private lateinit var status: TextView
    private lateinit var mentionPrivacy: RadioGroup

    private var pendingExport: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Privacy & account",
            "Notification control, downloadable private export and account deletion."
        )

        push = preferenceCheckBox("Push notifications")
        breaking = preferenceCheckBox("Breaking / high-signal updates")
        research = preferenceCheckBox("Research room updates")
        forecasts = preferenceCheckBox("Forecast resolution updates")
        social = preferenceCheckBox("Social updates")
        digests = preferenceCheckBox(ShiftInViewProductCopy.text(this, "Daily & Weekly Shift", "Günlük ve Haftalık Shift"))
        mentions = preferenceCheckBox(ShiftInViewProductCopy.text(this, "Mentions & replies", "Etiketlemeler ve yanıtlar"))
        followers = preferenceCheckBox(ShiftInViewProductCopy.text(this, "New followers", "Yeni takipçiler"))
        savedSearches = preferenceCheckBox(ShiftInViewProductCopy.text(this, "Saved-search matches", "Kayıtlı arama eşleşmeleri"))
        materialChanges = preferenceCheckBox(ShiftInViewProductCopy.text(this, "Meaningful changes", "Anlamlı değişiklikler"))
        coauthors = preferenceCheckBox(ShiftInViewProductCopy.text(this, "Co-author invitations", "Ortak yazar davetleri"))
        quiet = preferenceCheckBox("Quiet hours")
        quietStart = timeInput("Quiet start (HH:mm)", DEFAULT_QUIET_START)
        quietEnd = timeInput("Quiet end (HH:mm)", DEFAULT_QUIET_END)
        status = TextView(this).apply {
            setTextColor(ShiftInViewUi.mutedColor(this@ShiftInViewPrivacyAccountActivity))
        }

        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "Recommended defaults keep high-signal changes and direct interactions on, while ambient social, research, forecast and digest traffic stays opt-in.",
            "Önerilen varsayılanlar yüksek sinyalli değişiklikleri ve doğrudan etkileşimleri açık tutar; genel sosyal, araştırma, tahmin ve özet trafiği ise isteğe bağlıdır."), true))
        listOf(push, breaking, research, forecasts, social, digests, mentions, followers, savedSearches, materialChanges, coauthors, quiet, quietStart, quietEnd).forEach(body::addView)
        body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Use recommended defaults", "Önerilen varsayılanları kullan")) {
            push.isChecked = true; breaking.isChecked = true; materialChanges.isChecked = true; mentions.isChecked = true; coauthors.isChecked = true
            research.isChecked = false; forecasts.isChecked = false; social.isChecked = false; digests.isChecked = false; followers.isChecked = false; savedSearches.isChecked = false
        })
        body.addView(
            ShiftInViewUi.button(this, "Save notification preferences") { savePreferences() }
        )

        body.addView(ShiftInViewUi.section(this, "Mention privacy"))
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                ShiftInViewI18n.t(this, "Choose who can create a real @mention of you. Disallowed @handles remain plain text and do not notify you."),
                muted = true,
            )
        )
        mentionPrivacy = RadioGroup(this).apply {
            orientation = RadioGroup.VERTICAL
            addView(mentionOption(ShiftInViewMentionPrivacy.EVERYONE, "Everyone"))
            addView(mentionOption(ShiftInViewMentionPrivacy.CONNECTIONS, "Connections only"))
            addView(mentionOption(ShiftInViewMentionPrivacy.OFF, "Off"))
        }
        body.addView(mentionPrivacy)
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                ShiftInViewI18n.t(this, "Connections means people you follow who also follow you back."),
                muted = true,
            )
        )
        body.addView(ShiftInViewUi.button(this, "Save mention privacy") { saveMentionPrivacy() })

        body.addView(ShiftInViewUi.section(this, "Your data"))
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                "Co-reading uses cohort-level aggregate relationships; your personal reading history stays private.",
                muted = true
            )
        )
        body.addView(
            ShiftInViewUi.button(this, "Prepare a fresh data export") {
                ShiftInViewAccountRepository.requestDataExport { queued ->
                    show(if (queued) "Export queued." else "Could not queue export.")
                }
            }
        )

        body.addView(ShiftInViewUi.section(this, "Ready exports"))
        val exports = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(exports)
        loadExports(exports)

        body.addView(ShiftInViewUi.section(this, "Session"))
        body.addView(ShiftInViewUi.quietButton(this, "Sign out") {
            if (ShiftInViewSession.isPreview()) {
                show("The closed preview does not use a production sign-in session.")
            } else {
                ShiftInViewOfflinePackRepository.clear(this)
                ShiftInViewUserRepository.signOut()
                ShiftInViewGoogleSignIn.clearCredentialState(this)
                startActivity(Intent(this, ShiftInViewAuthActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK))
                finish()
            }
        })
        body.addView(
            ShiftInViewUi.button(this, "Delete my account and app data") { confirmDelete() }
        )
        body.addView(status)

        finishShiftScreen(root)
        loadPreferences()
        loadMentionPrivacy()
    }

    @Deprecated("Legacy Activity result bridge retained until the app-wide detail screens move to ComponentActivity.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != EXPORT_REQUEST_CODE || resultCode != RESULT_OK) return
        val destination = data?.data ?: return

        try {
            contentResolver.openOutputStream(destination)?.use { output ->
                output.write(pendingExport.orEmpty().toByteArray())
            }
            show("Export saved.")
        } catch (_: IOException) {
            show("Could not save export.")
        } catch (_: SecurityException) {
            show("Could not save export.")
        } finally {
            pendingExport = null
        }
    }

    private fun preferenceCheckBox(label: String) = CheckBox(this).apply {
        text = ShiftInViewI18n.t(this@ShiftInViewPrivacyAccountActivity, label)
        minHeight = ShiftInViewUi.dp(this@ShiftInViewPrivacyAccountActivity, MIN_TOUCH_TARGET_DP)
    }

    private fun timeInput(label: String, defaultValue: String) = EditText(this).apply {
        hint = ShiftInViewI18n.t(this@ShiftInViewPrivacyAccountActivity, label)
        setText(defaultValue)
        minHeight = ShiftInViewUi.dp(this@ShiftInViewPrivacyAccountActivity, MIN_TOUCH_TARGET_DP)
        maxLines = 1
    }

    private fun mentionOption(value: ShiftInViewMentionPrivacy, label: String) = RadioButton(this).apply {
        id = value.ordinal + MENTION_RADIO_ID_BASE
        text = ShiftInViewI18n.t(this@ShiftInViewPrivacyAccountActivity, label)
        minHeight = ShiftInViewUi.dp(this@ShiftInViewPrivacyAccountActivity, MIN_TOUCH_TARGET_DP)
    }

    private fun loadMentionPrivacy() {
        ShiftInViewMentionRepository.loadPrivacy { privacy ->
            if (privacy == null) return@loadPrivacy
            mentionPrivacy.check(privacy.ordinal + MENTION_RADIO_ID_BASE)
        }
    }

    private fun saveMentionPrivacy() {
        val selected = when (mentionPrivacy.checkedRadioButtonId - MENTION_RADIO_ID_BASE) {
            ShiftInViewMentionPrivacy.CONNECTIONS.ordinal -> ShiftInViewMentionPrivacy.CONNECTIONS
            ShiftInViewMentionPrivacy.OFF.ordinal -> ShiftInViewMentionPrivacy.OFF
            else -> ShiftInViewMentionPrivacy.EVERYONE
        }
        ShiftInViewMentionRepository.savePrivacy(selected) { ok ->
            show(if (ok) "Mention privacy saved." else "Could not save mention privacy.")
        }
    }

    private fun loadExports(container: LinearLayout) {
        ShiftInViewAccountRepository.loadReadyExports { rows ->
            if (rows.isEmpty()) {
                container.addView(ShiftInViewUi.bodyText(this, "No ready export yet.", muted = true))
                return@loadReadyExports
            }

            rows.forEach { export ->
                container.addView(
                    ShiftInViewUi.button(
                        this,
                        "${ShiftInViewI18n.t(this, "Download")} ${export.id.take(12)}… • ${export.bytes} bytes"
                    ) {
                        ShiftInViewAccountRepository.loadExportJson(export.id) { json ->
                            if (json == null) {
                                show("Could not load export.")
                            } else {
                                pendingExport = json
                                openExportDestination(export.id)
                            }
                        }
                    }
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun openExportDestination(exportId: String) {
        startActivityForResult(
            Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(Intent.EXTRA_TITLE, "shiftinview-export-$exportId.json")
            },
            EXPORT_REQUEST_CODE
        )
    }

    private fun loadPreferences() {
        ShiftInViewUserRepository.loadNotificationPreferences { preferences ->
            if (preferences == null) {
                show("Sign in to manage account settings.")
                return@loadNotificationPreferences
            }
            push.isChecked = preferences.pushEnabled
            breaking.isChecked = preferences.breakingNews
            research.isChecked = preferences.roomUpdates
            forecasts.isChecked = preferences.forecastUpdates
            social.isChecked = preferences.socialUpdates
            digests.isChecked = preferences.digestUpdates
            mentions.isChecked = preferences.mentionUpdates
            followers.isChecked = preferences.followerUpdates
            savedSearches.isChecked = preferences.savedSearchUpdates
            materialChanges.isChecked = preferences.materialChangeUpdates
            coauthors.isChecked = preferences.coauthorUpdates
            quiet.isChecked = preferences.quietHoursEnabled
            quietStart.setText(preferences.quietStart)
            quietEnd.setText(preferences.quietEnd)
        }
    }

    private fun savePreferences() {
        if (!ShiftInViewUserRepository.isSignedIn()) {
            show("Sign in first.")
            return
        }
        val start = quietStart.text.toString().trim()
        val end = quietEnd.text.toString().trim()
        if (!TIME_PATTERN.matches(start) || !TIME_PATTERN.matches(end)) {
            show("Use HH:mm.")
            return
        }

        val preferences = ShiftInViewUserRepository.NotificationPreferences(
            pushEnabled = push.isChecked,
            breakingNews = breaking.isChecked,
            roomUpdates = research.isChecked,
            forecastUpdates = forecasts.isChecked,
            socialUpdates = social.isChecked,
            digestUpdates = digests.isChecked,
            mentionUpdates = mentions.isChecked,
            followerUpdates = followers.isChecked,
            savedSearchUpdates = savedSearches.isChecked,
            materialChangeUpdates = materialChanges.isChecked,
            coauthorUpdates = coauthors.isChecked,
            quietHoursEnabled = quiet.isChecked,
            quietStart = start,
            quietEnd = end
        )
        ShiftInViewUserRepository.saveNotificationPreferences(
            preferences = preferences,
            timeZone = TimeZone.getDefault().id
        ) { saved ->
            show(if (saved) "Preferences saved." else "Could not save.")
        }
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setTitle(ShiftInViewI18n.t(this, "Delete account?"))
            .setMessage(
                ShiftInViewI18n.t(
                    this,
                    "This queues irreversible deletion of your ShiftInView account and private app data."
                )
            )
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(this, "Delete")) { _, _ ->
                ShiftInViewAccountRepository.requestAccountDeletion { queued ->
                    if (queued) {
                        ShiftInViewOfflinePackRepository.clear(this)
                        ShiftInViewUserRepository.signOut()
                        show("Deletion queued and you have been signed out.")
                    } else {
                        show("Could not queue deletion.")
                    }
                }
            }
            .show()
    }

    private fun show(message: String) {
        val localized = ShiftInViewI18n.t(this, message)
        status.text = localized
        Toast.makeText(this, localized, Toast.LENGTH_LONG).show()
    }

    private companion object {
        const val EXPORT_REQUEST_CODE = 901
        const val MIN_TOUCH_TARGET_DP = 48
        const val DEFAULT_QUIET_START = "22:00"
        const val DEFAULT_QUIET_END = "08:00"
        const val MENTION_RADIO_ID_BASE = 7_300
        val TIME_PATTERN = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
    }
}
