package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner

class ShiftInViewFollowingActivity : Activity() {
    private lateinit var followingContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Following",
            "Topics, entities and sources you explicitly follow."
        )

        val inputRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val typeCodes = listOf("topic", "entity", "source")
        val typeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@ShiftInViewFollowingActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("Topic", "Entity", "Source").map { ShiftInViewI18n.t(this@ShiftInViewFollowingActivity, it) }
            )
            minimumHeight = ShiftInViewUi.dp(this@ShiftInViewFollowingActivity, 48)
        }
        val labelInput = EditText(this).apply {
            hint = ShiftInViewI18n.t(this@ShiftInViewFollowingActivity, "NVIDIA, Humanoid Robotics or OpenAI Blog")
            minHeight = ShiftInViewUi.dp(this@ShiftInViewFollowingActivity, 48)
            maxLines = 2
        }
        inputRow.addView(
            typeSpinner,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.3f)
        )
        inputRow.addView(
            labelInput,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.7f)
        )
        body.addView(inputRow)
        body.addView(
            ShiftInViewUi.button(this, "Follow") {
                ShiftInViewPersonalizationActionRepository.follow(
                    typeCodes[typeSpinner.selectedItemPosition],
                    labelInput.text.toString()
                ) { followed ->
                    if (followed) {
                        labelInput.text?.clear()
                        refresh()
                    }
                }
            }
        )

        followingContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(followingContainer)
        finishShiftScreen(root)
        refresh()
    }

    private fun refresh() {
        followingContainer.removeAllViews()
        ShiftInViewPersonalizationActionRepository.loadFollowing { rows ->
            rows.forEach { (_, type, label) ->
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                val typeLabel = ShiftInViewI18n.t(this, when (type) { "topic" -> "Topic"; "source" -> "Source"; else -> "Entity" })
                row.addView(
                    ShiftInViewUi.button(this, "$typeLabel: $label") {
                        if (type == "source") {
                            startActivity(Intent(this, ShiftInViewAdvancedSearchActivity::class.java).putExtra("source", label))
                        } else {
                            startActivity(
                                Intent(this, ShiftInViewEntityPageActivity::class.java)
                                    .putExtra("type", type)
                                    .putExtra("label", label)
                            )
                        }
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
                row.addView(
                    ShiftInViewUi.quietButton(this, "Unfollow") {
                        ShiftInViewPersonalizationActionRepository.unfollow(type, label) { refresh() }
                    }
                )
                followingContainer.addView(row)
            }
        }
    }
}
