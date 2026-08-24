package com.shiftinview.app

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class ShiftInViewEcosystemActivity : Activity() {
    private lateinit var body: LinearLayout
    private var label = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        label = intent.getStringExtra("label").orEmpty()

        val subtitle = if (label.isBlank()) {
            "Evidence-backed relationships around this entity. Relationships are temporal and may expire as evidence changes."
        } else {
            "${ShiftInViewI18n.t(this, "Evidence")}: $label"
        }
        val (root, content) = ShiftInViewUi.detailScreen(this, "Ecosystem", subtitle)
        body = content
        finishShiftScreen(root)
        render()
    }

    private fun render() {
        ShiftInViewFinalQualityRepository.loadEntityRelations(label) { relations ->
            if (relations.isEmpty()) {
                body.addView(
                    ShiftInViewUi.emptyState(
                        this,
                        "No verified relationship map yet",
                        "ShiftInView only draws relationships that carry explicit structured evidence. It will not invent a graph to fill the screen."
                    )
                )
                return@loadEntityRelations
            }

            body.addView(
                ShiftInViewEcosystemGraphView(this, label, relations),
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ShiftInViewUi.dp(this, GRAPH_HEIGHT_DP)
                )
            )
            body.addView(ShiftInViewUi.section(this, "Relationship evidence"))

            relations.take(MAX_VISIBLE_RELATIONS).forEach { relation ->
                val direction = "${relation.sourceEntity} → ${relation.targetEntity}"
                val evidenceCount = relation.evidenceCount
                    .coerceAtLeast(relation.evidenceArticleIds.size.toLong())
                val evidenceLabel = ShiftInViewI18n.t(this, "evidence item(s)")
                ShiftInViewUi.addCard(
                    body,
                    ShiftInViewUi.metricCard(
                        this,
                        relation.relationType.replace('_', ' ').uppercase(),
                        direction,
                        "${ShiftInViewI18n.t(this, ShiftInViewUi.confidenceBand(relation.confidence))} • " +
                            "$evidenceCount $evidenceLabel"
                    ),
                    this
                )
            }
        }
    }

    private companion object {
        const val GRAPH_HEIGHT_DP = 360
        const val MAX_VISIBLE_RELATIONS = 12
    }
}

private class ShiftInViewEcosystemGraphView(
    activity: Activity,
    private val center: String,
    private val relations: List<ShiftInViewEntityRelation>
) : View(activity) {
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = ShiftInViewUi.dp(activity, 12).toFloat()
        color = ShiftInViewUi.textColor(activity)
    }
    private val relationPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = ShiftInViewUi.dp(activity, 10).toFloat()
        color = ShiftInViewUi.mutedColor(activity)
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ShiftInViewUi.dp(activity, 1).toFloat()
        color = ShiftInViewUi.mutedColor(activity)
        alpha = 110
    }
    private val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ShiftInViewUi.surfaceColor(activity)
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ShiftInViewUi.dp(activity, 1).toFloat()
        color = ShiftInViewUi.accentColor(activity)
        alpha = 150
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val activity = context as Activity
        canvas.drawColor(ShiftInViewUi.backgroundColor(activity))

        val centerX = width / 2f
        val centerY = height / 2f
        val visible = relations.filter { it.active }.take(MAX_GRAPH_RELATIONS)
        val radius = min(width, height) * 0.34f

        drawNode(canvas, centerX, centerY, center, primary = true)
        visible.forEachIndexed { index, relation ->
            val other = if (relation.sourceEntity.equals(center, ignoreCase = true)) {
                relation.targetEntity
            } else {
                relation.sourceEntity
            }
            val angle = -Math.PI / 2 + Math.PI * 2 * index / visible.size.coerceAtLeast(1)
            val x = centerX + (cos(angle) * radius).toFloat()
            val y = centerY + (sin(angle) * radius).toFloat()

            canvas.drawLine(centerX, centerY, x, y, linePaint)
            canvas.drawText(
                shorten(relation.relationType.replace('_', ' '), 14),
                (centerX + x) / 2,
                (centerY + y) / 2,
                relationPaint
            )
            drawNode(canvas, x, y, other, primary = false)
        }
    }

    private fun drawNode(
        canvas: Canvas,
        x: Float,
        y: Float,
        label: String,
        primary: Boolean
    ) {
        val activity = context as Activity
        val width = ShiftInViewUi.dp(activity, if (primary) 126 else 112).toFloat()
        val height = ShiftInViewUi.dp(activity, 48).toFloat()
        val bounds = RectF(x - width / 2, y - height / 2, x + width / 2, y + height / 2)

        canvas.drawRoundRect(bounds, 18f, 18f, nodePaint)
        canvas.drawRoundRect(bounds, 18f, 18f, borderPaint)

        val text = shorten(label, 18)
        val textWidth = labelPaint.measureText(text)
        canvas.drawText(text, x - textWidth / 2, y + 4, labelPaint)
    }

    private fun shorten(value: String, maxLength: Int): String =
        if (value.length <= maxLength) value else value.take(maxLength - 1) + "…"

    private companion object {
        const val MAX_GRAPH_RELATIONS = 9
    }
}
