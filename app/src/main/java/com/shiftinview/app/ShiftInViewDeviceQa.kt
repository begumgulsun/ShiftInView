package com.shiftinview.app

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioButton
import android.widget.Switch
import android.widget.TextView
import androidx.core.view.ViewCompat
import kotlin.math.max

/**
 * Device-facing quality policy shared by the UI and instrumentation tests.
 * It keeps small screens, large font scales, keyboard interaction and accessibility
 * behavior consistent without requiring each feature screen to reinvent the rules.
 */
object ShiftInViewDeviceQaPolicy {
    fun isCompact(widthDp: Int, fontScale: Float): Boolean = widthDp < 360 || fontScale >= 1.30f

    fun screenHorizontalPaddingDp(widthDp: Int, fontScale: Float): Int = when {
        widthDp < 320 -> 10
        isCompact(widthDp, fontScale) -> 12
        widthDp >= 600 -> 28
        else -> 20
    }

    fun onboardingColumns(widthDp: Int, fontScale: Float): Int = if (isCompact(widthDp, fontScale)) 1 else 2

    fun widgetItemCount(minHeightDp: Int): Int = when {
        minHeightDp < 118 -> 1
        minHeightDp < 165 -> 2
        else -> 3
    }

    fun widgetCompactHeader(minWidthDp: Int, fontScale: Float): Boolean = minWidthDp < 220 || fontScale >= 1.30f

    fun relativeLuminance(color: Int): Double {
        fun channel(value: Int): Double {
            val s = value / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        val r = channel(android.graphics.Color.red(color))
        val g = channel(android.graphics.Color.green(color))
        val b = channel(android.graphics.Color.blue(color))
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(foreground: Int, background: Int): Double {
        val a = relativeLuminance(foreground)
        val b = relativeLuminance(background)
        return (max(a, b) + 0.05) / (kotlin.math.min(a, b) + 0.05)
    }
}

object ShiftInViewDeviceQa {
    fun widthDp(context: Context): Int = context.resources.configuration.screenWidthDp.takeIf { it > 0 }
        ?: (context.resources.displayMetrics.widthPixels / context.resources.displayMetrics.density).toInt()

    fun fontScale(context: Context): Float = context.resources.configuration.fontScale.coerceAtLeast(1f)

    fun isCompact(context: Context): Boolean = ShiftInViewDeviceQaPolicy.isCompact(widthDp(context), fontScale(context))

    fun screenHorizontalPaddingDp(context: Context): Int =
        ShiftInViewDeviceQaPolicy.screenHorizontalPaddingDp(widthDp(context), fontScale(context))

    fun onboardingColumns(context: Context): Int =
        ShiftInViewDeviceQaPolicy.onboardingColumns(widthDp(context), fontScale(context))

    fun prepareActivity(activity: Activity, root: View) {
        activity.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        applyAccessibility(root)
        if (root is ViewGroup) installHierarchyAccessibility(root)
        root.post { applyAccessibility(root) }
    }

    private fun installHierarchyAccessibility(group: ViewGroup) {
        group.setOnHierarchyChangeListener(object : ViewGroup.OnHierarchyChangeListener {
            override fun onChildViewAdded(parent: View?, child: View?) {
                child ?: return
                applyAccessibility(child)
                if (child is ViewGroup) installHierarchyAccessibility(child)
            }
            override fun onChildViewRemoved(parent: View?, child: View?) = Unit
        })
        for (i in 0 until group.childCount) {
            (group.getChildAt(i) as? ViewGroup)?.let(::installHierarchyAccessibility)
        }
    }

    fun applyAccessibility(view: View) {
        when (view) {
            is EditText -> prepareEditor(view)
            is Button, is CheckBox, is RadioButton, is Switch -> {
                view.minimumHeight = max(view.minimumHeight, dp(view.context, 48))
                if (view.contentDescription.isNullOrBlank() && view is TextView && view.text.isNotBlank()) {
                    view.contentDescription = view.text
                }
            }
            is TextView -> {
                if (view.isClickable) {
                    view.minimumHeight = max(view.minimumHeight, dp(view.context, 48))
                    if (view.contentDescription.isNullOrBlank() && view.text.isNotBlank()) view.contentDescription = view.text
                }
                if (view.textSize / view.resources.displayMetrics.scaledDensity >= 17.5f && view.typeface?.isBold == true) {
                    ViewCompat.setAccessibilityHeading(view, true)
                }
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) applyAccessibility(view.getChildAt(i))
        }
    }

    private fun prepareEditor(input: EditText) {
        input.minimumHeight = max(input.minimumHeight, dp(input.context, 48))
        if (input.contentDescription.isNullOrBlank() && !input.hint.isNullOrBlank()) input.contentDescription = input.hint
        val multiline = input.minLines > 1 ||
            (input.inputType and android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        if (!multiline) {
            input.imeOptions = input.imeOptions or android.view.inputmethod.EditorInfo.IME_ACTION_DONE
            input.setOnEditorActionListener { v, actionId, _ ->
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                    v.clearFocus()
                    (v.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                        ?.hideSoftInputFromWindow(v.windowToken, 0)
                    true
                } else false
            }
        }
    }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
