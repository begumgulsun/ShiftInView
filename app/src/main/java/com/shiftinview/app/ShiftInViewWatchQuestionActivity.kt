package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout

class ShiftInViewWatchQuestionActivity : Activity() {
    private lateinit var body: LinearLayout
    private val clusterId by lazy { intent.getStringExtra("clusterId").orEmpty() }
    private val type by lazy { intent.getStringExtra("type") ?: "topic" }
    private val label by lazy { intent.getStringExtra("label").orEmpty() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, content) = ShiftInViewUi.detailScreen(
            this,
            "Watch Questions",
            "Track a question over time and link developments as supporting, challenging or contextual evidence. This is a private research workspace, not crowd voting."
        )
        body = content
        finishShiftScreen(root)
        render()
    }

    private fun render() {
        val questionInput = EditText(this).apply {
            hint = if (label.isBlank()) {
                ShiftInViewI18n.t(this@ShiftInViewWatchQuestionActivity, "Question to track")
            } else {
                "${ShiftInViewI18n.t(this@ShiftInViewWatchQuestionActivity, "Question about")} $label"
            }
            minHeight = ShiftInViewUi.dp(this@ShiftInViewWatchQuestionActivity, 48)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE
            maxLines = 5
        }
        body.addView(questionInput)
        body.addView(
            ShiftInViewUi.button(this, "Create watch question") {
                ShiftInViewResearchQuestionRepository.create(
                    type,
                    label,
                    questionInput.text.toString()
                ) { created ->
                    if (created) recreate()
                }
            }
        )

        ShiftInViewResearchQuestionRepository.load { questions ->
            if (questions.isEmpty()) {
                body.addView(ShiftInViewUi.bodyText(this, "No watch questions yet.", muted = true))
            } else {
                questions.forEach(::renderQuestion)
            }
        }
    }

    private fun renderQuestion(question: ShiftInViewWatchQuestion) {
        ShiftInViewResearchQuestionRepository.loadEvidence(question.id) { evidence ->
            val supports = evidence.count { it.stance == "supports" }
            val challenges = evidence.count { it.stance == "challenges" }
            val context = evidence.count { it.stance == "context" }
            val detail = buildString {
                append(question.status.uppercase())
                append(" • $supports ${ShiftInViewI18n.t(this@ShiftInViewWatchQuestionActivity, "Supporting").lowercase()}")
                append(" • $challenges ${ShiftInViewI18n.t(this@ShiftInViewWatchQuestionActivity, "Challenging").lowercase()}")
                append(" • $context ${ShiftInViewI18n.t(this@ShiftInViewWatchQuestionActivity, "Context").lowercase()}")
            }
            body.addView(
                ShiftInViewUi.metricCard(
                    this,
                    question.label.ifBlank { ShiftInViewI18n.t(this, "Research question") },
                    question.question,
                    detail
                )
            )
            if (clusterId.isNotBlank()) addEvidenceActions(question.id)
        }
    }

    private fun addEvidenceActions(questionId: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        listOf(
            "supports" to "Supporting",
            "challenges" to "Challenging",
            "context" to "Context"
        ).forEach { (stance, labelText) ->
            row.addView(
                ShiftInViewUi.quietButton(this, labelText) {
                    ShiftInViewResearchQuestionRepository.addEvidence(
                        questionId,
                        clusterId,
                        stance
                    ) { added ->
                        if (added) shiftToast(successMessage(stance))
                    }
                }
            )
        }
        body.addView(row)
    }

    private fun successMessage(stance: String): String = when (stance) {
        "supports" -> "Added as supporting evidence."
        "challenges" -> "Added as challenging evidence."
        else -> "Added as context evidence."
    }
}
