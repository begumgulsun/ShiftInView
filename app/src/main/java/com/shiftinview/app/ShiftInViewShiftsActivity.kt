package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.TimeZone

/** Dedicated home for finite Daily/Weekly Shift briefings and their delivery preferences. */
class ShiftInViewShiftsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Daily & Weekly Shift",
            "Finite intelligence briefings built from unique developments — not an endless feed."
        )
        finishShiftScreen(root)

        val daily = CheckBox(this).apply { text = ShiftInViewI18n.t(this@ShiftInViewShiftsActivity, "Daily Shift"); minHeight = ShiftInViewUi.dp(this@ShiftInViewShiftsActivity, 48) }
        val weekly = CheckBox(this).apply { text = ShiftInViewI18n.t(this@ShiftInViewShiftsActivity, "Weekly Shift"); minHeight = ShiftInViewUi.dp(this@ShiftInViewShiftsActivity, 48) }
        val hour = EditText(this).apply {
            hint = ShiftInViewI18n.t(this@ShiftInViewShiftsActivity, "Delivery hour (0–23)")
            inputType = InputType.TYPE_CLASS_NUMBER
            maxLines = 1
            setText("8")
        }
        val zone = TextView(this)

        body.addView(ShiftInViewUi.section(this, "Delivery"))
        body.addView(daily); body.addView(weekly); body.addView(hour); body.addView(zone)
        body.addView(ShiftInViewUi.button(this, "Save preferences") {
            val selectedHour = hour.text.toString().toIntOrNull()
            if (selectedHour == null || selectedHour !in 0..23) {
                shiftToast(ShiftInViewI18n.t(this, "Enter an hour from 0 to 23.")); return@button
            }
            ShiftInViewDigestRepository.setPreferences(daily.isChecked, weekly.isChecked, selectedHour, TimeZone.getDefault().id) { ok ->
                shiftToast(ShiftInViewI18n.t(this, if (ok) "Saved" else "Could not save"))
            }
        })

        body.addView(ShiftInViewUi.section(this, "Recent shifts"))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(list)

        ShiftInViewDigestRepository.loadPreferences { prefs ->
            daily.isChecked = prefs.dailyEnabled
            weekly.isChecked = prefs.weeklyEnabled
            hour.setText(prefs.localHour.toString())
            zone.text = ShiftInViewI18n.t(this, "Time zone: {zone}").replace("{zone}", prefs.timeZone)
        }
        ShiftInViewDigestRepository.loadDigests { rows ->
            list.removeAllViews()
            if (rows.isEmpty()) {
                list.addView(ShiftInViewUi.emptyState(this, "No shifts yet", "Your generated Daily and Weekly Shift briefings will appear here."))
            } else rows.forEach { digest ->
                val count = maxOf(digest.clusterIds.size, digest.articleIds.size)
                val card = ShiftInViewUi.sectionCard(this, digest.title, "$count ${ShiftInViewI18n.t(this, "developments")}")
                card.addView(ShiftInViewUi.pill(this, if (digest.kind == "weekly") "Weekly Shift" else "Daily Shift", "accent"))
                card.setOnClickListener { startActivity(Intent(this, ShiftInViewDigestDetailActivity::class.java).putExtra("digestId", digest.id)) }
                ShiftInViewUi.addCard(list, card, this)
            }
        }
    }
}
