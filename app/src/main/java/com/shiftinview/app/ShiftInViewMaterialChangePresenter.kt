package com.shiftinview.app

import android.content.Context

object ShiftInViewMaterialChangePresenter {
    fun summary(context: Context, kinds: List<String>, fallback: String): String {
        val labels = kinds.mapNotNull { kind ->
            when (kind) {
                "correction" -> ShiftInViewI18n.t(context, "A correction materially changed the development.")
                "claim_change" -> ShiftInViewI18n.t(context, "A tracked claim changed materially.")
                "expectation_or_resolution" -> ShiftInViewI18n.t(context, "An expectation or unresolved question changed status.")
                "new_information" -> ShiftInViewI18n.t(context, "Materially new information was added.")
                else -> null
            }
        }.distinct()
        return labels.joinToString(" ").ifBlank { fallback }
    }
}
