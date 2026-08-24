package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup

class ShiftInViewFeedControlsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Feed controls",
            ShiftInViewI18n.t(this, "Tune coverage without changing ShiftInView's evidence or Signal Score."),
        )
        finishShiftScreen(root)
        ShiftInViewFeedControlsRepository.load { current ->
            body.addView(ShiftInViewUi.section(this, "Coverage scope"))
            body.addView(ShiftInViewUi.bodyText(this, "Global keeps worldwide coverage. Local focus keeps global coverage available but boosts sources whose country/region metadata matches your focus.", true))
            val scope = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
            val global = RadioButton(this).apply { text = ShiftInViewI18n.t(this@ShiftInViewFeedControlsActivity, "Global"); isChecked = current.scope != "local" }
            val local = RadioButton(this).apply { text = ShiftInViewI18n.t(this@ShiftInViewFeedControlsActivity, "Local focus"); isChecked = current.scope == "local" }
            scope.addView(global); scope.addView(local); body.addView(scope)
            val regions = EditText(this).apply {
                hint = ShiftInViewI18n.t(this@ShiftInViewFeedControlsActivity, "Countries/regions, comma separated")
                setText(current.localRegions.joinToString(", "))
            }
            body.addView(regions)

            body.addView(ShiftInViewUi.section(this, "Keyword controls"))
            body.addView(ShiftInViewUi.bodyText(this, "Muted words hide matching developments from your personal feed. Boosted words raise matching developments only for you.", true))
            val mute = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewFeedControlsActivity, "Muted words, comma separated"); setText(current.muteWords.joinToString(", ")) }
            val boost = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewFeedControlsActivity, "Boosted words, comma separated"); setText(current.boostWords.joinToString(", ")) }
            body.addView(mute); body.addView(boost)

            body.addView(ShiftInViewUi.section(this, "Source preference"))
            val prefer = CheckBox(this).apply {
                text = ShiftInViewI18n.t(this@ShiftInViewFeedControlsActivity, "Prefer primary, research and official sources")
                isChecked = current.preferPrimaryResearchOfficial
            }
            body.addView(prefer)
            body.addView(ShiftInViewUi.bodyText(this, "Source type is a provenance indicator, not a blanket trust score. Preference affects only your ranking.", true))

            body.addView(ShiftInViewUi.button(this, "Save feed controls") {
                val split: (String) -> List<String> = { raw -> raw.split(",").map(String::trim).filter(String::isNotBlank) }
                ShiftInViewFeedControlsRepository.save(ShiftInViewFeedControls(
                    scope = if (local.isChecked) "local" else "global",
                    localRegions = split(regions.text.toString()),
                    muteWords = split(mute.text.toString()),
                    boostWords = split(boost.text.toString()),
                    preferPrimaryResearchOfficial = prefer.isChecked,
                )) { ok -> shiftToast(ShiftInViewI18n.t(this, if (ok) "Feed controls saved" else "Could not save feed controls")) }
            })
        }
    }
}
