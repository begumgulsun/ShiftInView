package com.shiftinview.app

import android.app.Activity
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.shape.RelativeCornerSize
import com.google.android.material.shape.ShapeAppearanceModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ShiftInViewUi {
    private const val SCREEN_HORIZONTAL_DP = 20
    private const val MIN_TOUCH_TARGET_DP = 48
    private const val CARD_RADIUS_DP = 18

    private data class Palette(
        val background: Int,
        val surface: Int,
        val text: Int,
        val muted: Int,
        val border: Int,
        val accent: Int,
        val soft: Int,
        val positive: Int,
        val warning: Int,
        val violet: Int,
        val teal: Int,
        val coral: Int,
        val sky: Int,
        val rose: Int
    )

    private fun palette(activity: Activity): Palette {
        val dark = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ShiftInViewAppearance.dynamicColorEnabled(activity)) {
            val accent = activity.getColor(if (dark) android.R.color.system_accent1_300 else android.R.color.system_accent1_700)
            val surface = activity.getColor(if (dark) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_10)
            val background = activity.getColor(if (dark) android.R.color.system_neutral1_1000 else android.R.color.system_neutral1_0)
            val text = activity.getColor(if (dark) android.R.color.system_neutral1_50 else android.R.color.system_neutral1_900)
            val muted = activity.getColor(if (dark) android.R.color.system_neutral2_300 else android.R.color.system_neutral2_700)
            val border = activity.getColor(if (dark) android.R.color.system_neutral2_700 else android.R.color.system_neutral2_100)
            val soft = activity.getColor(if (dark) android.R.color.system_accent1_900 else android.R.color.system_accent1_50)
            return Palette(
                background, surface, text, muted, border, accent, soft,
                Color.rgb(35, 145, 91), Color.rgb(190, 125, 28),
                violet = if (dark) Color.rgb(181, 156, 255) else Color.rgb(112, 83, 214),
                teal = if (dark) Color.rgb(87, 199, 177) else Color.rgb(23, 139, 122),
                coral = if (dark) Color.rgb(240, 138, 126) else Color.rgb(200, 91, 79),
                sky = if (dark) Color.rgb(116, 184, 232) else Color.rgb(43, 127, 184),
                rose = if (dark) Color.rgb(229, 140, 180) else Color.rgb(184, 92, 138)
            )
        }
        return if (dark) {
            Palette(
                background = Color.rgb(14, 17, 22),
                surface = Color.rgb(24, 28, 35),
                text = Color.rgb(242, 245, 249),
                muted = Color.rgb(166, 176, 190),
                border = Color.rgb(52, 59, 70),
                accent = Color.rgb(94, 132, 255),
                soft = Color.rgb(31, 37, 47),
                positive = Color.rgb(88, 196, 137),
                warning = Color.rgb(236, 178, 76),
                violet = Color.rgb(181, 156, 255),
                teal = Color.rgb(87, 199, 177),
                coral = Color.rgb(240, 138, 126),
                sky = Color.rgb(116, 184, 232),
                rose = Color.rgb(229, 140, 180)
            )
        } else {
            Palette(
                background = Color.rgb(247, 249, 252),
                surface = Color.WHITE,
                text = Color.rgb(19, 25, 34),
                muted = Color.rgb(91, 102, 118),
                border = Color.rgb(225, 230, 237),
                accent = Color.rgb(48, 88, 214),
                soft = Color.rgb(239, 243, 249),
                positive = Color.rgb(35, 145, 91),
                warning = Color.rgb(190, 125, 28),
                violet = Color.rgb(112, 83, 214),
                teal = Color.rgb(23, 139, 122),
                coral = Color.rgb(200, 91, 79),
                sky = Color.rgb(43, 127, 184),
                rose = Color.rgb(184, 92, 138)
            )
        }
    }


    /**
     * A restrained editorial accent system. Color adds meaning and identity without turning
     * cards into random tiles. Known technology domains receive stable hues; everything else
     * falls back to the primary indigo accent so unknown labels never look randomly colored.
     */
    fun semanticAccent(activity: Activity, key: String): Int {
        val colors = palette(activity)
        val normalized = key.lowercase(Locale.ROOT)
        return when {
            listOf("ai", "artificial", "model", "quantum", "research", "forecast", "insight").any(normalized::contains) -> colors.violet
            listOf("robot", "chip", "semiconductor", "device", "hardware", "mobility", "auto").any(normalized::contains) -> colors.accent
            listOf("climate", "bio", "health", "energy", "green", "source", "primary").any(normalized::contains) -> colors.teal
            listOf("security", "risk", "incident", "warning", "evidence", "needs").any(normalized::contains) -> colors.coral
            listOf("space", "cloud", "data", "open source", "developer").any(normalized::contains) -> colors.sky
            listOf("community", "people", "profile", "creator", "expert", "mention").any(normalized::contains) -> colors.rose
            listOf("funding", "startup", "business", "market", "updated").any(normalized::contains) -> colors.warning
            else -> colors.accent
        }
    }

    private fun isDark(activity: Activity): Boolean =
        activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    fun backgroundColor(activity: Activity) = palette(activity).background
    fun surfaceColor(activity: Activity) = palette(activity).surface
    fun textColor(activity: Activity) = palette(activity).text
    fun mutedColor(activity: Activity) = palette(activity).muted
    fun accentColor(activity: Activity) = palette(activity).accent
    fun softSurfaceColor(activity: Activity) = palette(activity).soft
    fun roundedBackground(activity: Activity, color: Int, radiusDp: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(activity, radiusDp).toFloat()
        setColor(color)
    }

    fun screen(
        activity: Activity,
        title: String,
        subtitle: String = ""
    ): Pair<ScrollView, LinearLayout> = buildScreen(activity, title, subtitle, showBack = false)

    fun detailScreen(
        activity: Activity,
        title: String,
        subtitle: String = ""
    ): Pair<ScrollView, LinearLayout> = buildScreen(activity, title, subtitle, showBack = true)

    private fun buildScreen(
        activity: Activity,
        title: String,
        subtitle: String,
        showBack: Boolean,
    ): Pair<ScrollView, LinearLayout> {
        val colors = palette(activity)
        // Keep navigation chrome outside the mutable content container. Several screens
        // re-render their content with removeAllViews(); returning a separate content
        // container guarantees that the Back affordance can never disappear during render.
        val shell = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp(activity, ShiftInViewDeviceQa.screenHorizontalPaddingDp(activity)),
                dp(activity, if (showBack) 8 else 20),
                dp(activity, ShiftInViewDeviceQa.screenHorizontalPaddingDp(activity)),
                dp(activity, 28)
            )
            setBackgroundColor(colors.background)
        }

        if (showBack) {
            val toolbar = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 0, 0, dp(activity, 12))
            }
            toolbar.addView(TextView(activity).apply {
                text = "←"
                textSize = 38f * ShiftInViewExperience.textScale(activity)
                gravity = Gravity.CENTER
                setTextColor(colors.text)
                minWidth = dp(activity, MIN_TOUCH_TARGET_DP)
                minHeight = dp(activity, MIN_TOUCH_TARGET_DP)
                contentDescription = ShiftInViewI18n.t(activity, "Back")
                setOnClickListener { activity.onBackPressed() }
            }, LinearLayout.LayoutParams(dp(activity, MIN_TOUCH_TARGET_DP), dp(activity, MIN_TOUCH_TARGET_DP)))
            toolbar.addView(TextView(activity).apply {
                text = ShiftInViewI18n.t(activity, title)
                textSize = 21f * ShiftInViewExperience.textScale(activity)
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(colors.text)
                includeFontPadding = false
                maxLines = if (ShiftInViewDeviceQa.isCompact(activity)) 3 else 2
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            shell.addView(toolbar)
        } else {
            shell.addView(TextView(activity).apply {
                text = ShiftInViewI18n.t(activity, title)
                textSize = 28f * ShiftInViewExperience.textScale(activity)
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(colors.text)
                includeFontPadding = false
            })
        }

        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        if (subtitle.isNotBlank()) {
            content.addView(TextView(activity).apply {
                text = ShiftInViewI18n.t(activity, subtitle)
                textSize = 14f * ShiftInViewExperience.textScale(activity)
                setTextColor(colors.muted)
                setPadding(0, dp(activity, if (showBack) 0 else 6), 0, dp(activity, 15))
                setLineSpacing(0f, 1.15f)
            })
        }
        shell.addView(content)

        val root = ScrollView(activity).apply {
            isFillViewport = true
            setBackgroundColor(colors.background)
            addView(shell)
        }
        return root to content
    }

    fun section(activity: Activity, title: String) = TextView(activity).apply {
        val colors = palette(activity)
        text = ShiftInViewI18n.t(activity, title)
        textSize = 18f * ShiftInViewExperience.textScale(activity)
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(colors.text)
        setPadding(0, dp(activity, 22), 0, dp(activity, 9))
        includeFontPadding = false
    }

    /** Backward-compatible semantic section heading used by detail/companion panes. */
    fun sectionTitle(activity: Activity, title: String) = section(activity, title)

    fun bodyText(activity: Activity, value: String, muted: Boolean = false) = TextView(activity).apply {
        val colors = palette(activity)
        text = ShiftInViewI18n.t(activity, value)
        textSize = 14f * ShiftInViewExperience.textScale(activity)
        setTextColor(if (muted) colors.muted else colors.text)
        setLineSpacing(0f, 1.16f)
        setPadding(0, dp(activity, 3), 0, dp(activity, 7))
    }

    fun button(activity: Activity, label: String, onClick: () -> Unit) = Button(activity).apply {
        val colors = palette(activity)
        text = ShiftInViewI18n.t(activity, label)
        isAllCaps = false
        textSize = 13f * ShiftInViewExperience.textScale(activity)
        minHeight = dp(activity, MIN_TOUCH_TARGET_DP)
        setTextColor(Color.WHITE)
        backgroundTintList = ColorStateList.valueOf(colors.accent)
        setPadding(dp(activity, 14), dp(activity, 9), dp(activity, 14), dp(activity, 9))
        contentDescription = text
        setOnClickListener {
            ShiftInViewPremiumExperience.haptic(this)
            onClick()
        }
    }

    /** Named primary-action alias retained for consumer-maturity screens. */
    fun primaryButton(activity: Activity, label: String, onClick: () -> Unit) = button(activity, label, onClick)

    fun quietButton(activity: Activity, label: String, onClick: () -> Unit) = Button(activity).apply {
        val colors = palette(activity)
        text = ShiftInViewI18n.t(activity, label)
        isAllCaps = false
        textSize = 12.5f * ShiftInViewExperience.textScale(activity)
        minHeight = dp(activity, MIN_TOUCH_TARGET_DP)
        setTextColor(colors.text)
        backgroundTintList = ColorStateList.valueOf(colors.soft)
        setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 12), dp(activity, 8))
        contentDescription = text
        setOnClickListener { onClick() }
    }


    fun actionRow(activity: Activity) = LinearLayout(activity).apply {
        orientation = if (ShiftInViewDeviceQa.isCompact(activity)) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
    }

    fun actionItemParams(activity: Activity) = LinearLayout.LayoutParams(
        if (ShiftInViewDeviceQa.isCompact(activity)) ViewGroup.LayoutParams.MATCH_PARENT else 0,
        ViewGroup.LayoutParams.WRAP_CONTENT,
        if (ShiftInViewDeviceQa.isCompact(activity)) 0f else 1f,
    ).apply { if (ShiftInViewDeviceQa.isCompact(activity)) bottomMargin = dp(activity, 4) }
    fun readerAvatar(activity: Activity, displayName: String, avatarUrl: String = "", sizeDp: Int = 56, frameId: String = "", dailyLensActive: Boolean = false) = FrameLayout(activity).apply {
        val size = dp(activity, sizeDp)
        minimumWidth = size
        minimumHeight = size
        val frame = ShiftInViewProfileIdentityPolicy.definition(frameId)
        val inset = if (frame != null) dp(activity, if (frame.rarity == "signature") 4 else 3) else 0
        val frameAccent = frame?.let { semanticAccent(activity, it.accentKey) }
        val fallback = TextView(activity).apply {
            val initials = displayName.trim().split(Regex("\\s+")).filter(String::isNotBlank).take(2)
                .joinToString("") { it.take(1).uppercase() }.ifBlank { "R" }
            text = initials
            textSize = if (sizeDp >= 80) 24f else 18f
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            val avatarAccent = semanticAccent(activity, displayName)
            setTextColor(avatarAccent)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(withAlpha(avatarAccent, if (isDark(activity)) 42 else 24)) }
        }
        val image = ShapeableImageView(activity).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            shapeAppearanceModel = ShapeAppearanceModel.builder().setAllCornerSizes(RelativeCornerSize(0.5f)).build()
            visibility = View.GONE
            contentDescription = displayName
        }
        val childSize = size - inset * 2
        addView(fallback, FrameLayout.LayoutParams(childSize, childSize, Gravity.CENTER))
        addView(image, FrameLayout.LayoutParams(childSize, childSize, Gravity.CENTER))
        if (frame != null && frameAccent != null && (sizeDp >= 64 || frame.rarity in setOf("rare", "signature"))) {
            addView(ShiftInViewIdentityFrameView(activity, frame.id, frame.rarity, frameAccent), FrameLayout.LayoutParams(size, size, Gravity.CENTER))
        }
        if (dailyLensActive) {
            val dotSize = dp(activity, if (sizeDp >= 80) 15 else 12)
            val dot = TextView(activity).apply {
                text = ""
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(semanticAccent(activity, "daily lens"))
                    setStroke(dp(activity, 2), surfaceColor(activity))
                }
                contentDescription = ShiftInViewProductCopy.text(activity, "24h Lens active", "24 Saatlik Bakış aktif")
            }
            addView(dot, FrameLayout.LayoutParams(dotSize, dotSize, Gravity.END or Gravity.BOTTOM).apply {
                marginEnd = dp(activity, 1)
                bottomMargin = dp(activity, 1)
            })
        }
        ShiftInViewImageLoader.load(image, avatarUrl) { visible -> image.visibility = if (visible) View.VISIBLE else View.GONE }
        contentDescription = buildString {
            append(displayName)
            if (frame != null) append(" · ").append(if (ShiftInViewI18n.isTurkish(activity)) frame.titleTr else frame.titleEn)
            if (dailyLensActive) append(" · ").append(ShiftInViewProductCopy.text(activity, "24h Lens active", "24 Saatlik Bakış aktif"))
        }
    }

    fun profileFramePreview(activity: Activity, displayName: String, avatarUrl: String, frameId: String, accentKey: String = "profile") = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(activity, 8), 0, dp(activity, 4))
        addView(readerAvatar(activity, displayName, avatarUrl, 64, frameId), LinearLayout.LayoutParams(dp(activity, 64), dp(activity, 64)).apply { marginEnd = dp(activity, 12) })
        val frame = ShiftInViewProfileIdentityPolicy.definition(frameId)
        val copy = frame?.let {
            val title = if (ShiftInViewI18n.isTurkish(activity)) it.titleTr else it.titleEn
            "$title · ${ShiftInViewProfileIdentityPolicy.rarityLabel(activity, it.rarity)}"
        } ?: ShiftInViewProductCopy.text(activity, "Standard identity", "Standart kimlik")
        addView(bodyText(activity, copy, true))
    }

    fun pill(activity: Activity, label: String, tone: String = "neutral") = Chip(activity).apply {
        val colors = palette(activity)
        text = ShiftInViewI18n.t(activity, label)
        isClickable = false
        isCheckable = false
        textSize = 11.5f * ShiftInViewExperience.textScale(activity)
        chipMinHeight = dp(activity, 32).toFloat()
        val semantic = semanticAccent(activity, label)
        chipBackgroundColor = ColorStateList.valueOf(
            when (tone) {
                "accent" -> withAlpha(semantic, if (isDark(activity)) 42 else 24)
                "positive" -> withAlpha(colors.positive, 28)
                "warning" -> withAlpha(colors.warning, 28)
                "violet" -> withAlpha(colors.violet, if (isDark(activity)) 42 else 24)
                "teal" -> withAlpha(colors.teal, if (isDark(activity)) 42 else 24)
                "coral" -> withAlpha(colors.coral, if (isDark(activity)) 42 else 24)
                "sky" -> withAlpha(colors.sky, if (isDark(activity)) 42 else 24)
                "rose" -> withAlpha(colors.rose, if (isDark(activity)) 42 else 24)
                else -> colors.soft
            }
        )
        setTextColor(
            when (tone) {
                "accent" -> semantic
                "positive" -> colors.positive
                "warning" -> colors.warning
                "violet" -> colors.violet
                "teal" -> colors.teal
                "coral" -> colors.coral
                "sky" -> colors.sky
                "rose" -> colors.rose
                else -> colors.text
            }
        )
        chipStrokeWidth = 0f
    }

    fun tagChip(activity: Activity, label: String, onTag: (String) -> Unit): Chip = Chip(activity).apply {
        text = "#${label.trim()}"
        isClickable = true
        isCheckable = false
        textSize = 11.5f * ShiftInViewExperience.textScale(activity)
        chipMinHeight = dp(activity, 32).toFloat()
        val accent = semanticAccent(activity, label)
        chipBackgroundColor = ColorStateList.valueOf(withAlpha(accent, if (isDark(activity)) 42 else 24))
        setTextColor(accent)
        chipStrokeWidth = 0f
        contentDescription = ShiftInViewI18n.t(activity, "Open tag") + " ${label.trim()}"
        setOnClickListener { onTag(label) }
    }

    fun tagStrip(activity: Activity, labels: List<String>, onTag: (String) -> Unit): HorizontalScrollView {
        val scroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        labels.distinctBy { it.lowercase() }.take(6).forEach { label ->
            row.addView(tagChip(activity, label, onTag), LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(activity, 6)
            })
        }
        scroll.addView(row)
        return scroll
    }


    /** Display-only tag strip for descriptive labels that are not navigation targets. */
    fun tagStrip(activity: Activity, labels: List<String>): HorizontalScrollView = tagStrip(activity, labels) { }

    fun typedTagStrip(activity: Activity, tags: List<ShiftInViewTag>): HorizontalScrollView {
        val scroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tags.distinctBy { "${it.type}:${it.label.lowercase()}" }.take(6).forEach { tag ->
            row.addView(tagChip(activity, tag.label) { ShiftInViewTags.open(activity, tag) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(activity, 6)
            })
        }
        scroll.addView(row)
        return scroll
    }

    fun metricCard(
        activity: Activity,
        title: String,
        value: String,
        detail: String = "",
        onClick: (() -> Unit)? = null
    ) = LinearLayout(activity).apply {
        val colors = palette(activity)
        orientation = LinearLayout.VERTICAL
        setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 14))
        background = roundedSurface(activity, colors)

        addView(TextView(activity).apply {
            text = ShiftInViewI18n.t(activity, title)
            textSize = 11.5f * ShiftInViewExperience.textScale(activity)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colors.muted)
            letterSpacing = .05f
        })
        addView(TextView(activity).apply {
            text = ShiftInViewI18n.t(activity, value)
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colors.text)
            setPadding(0, dp(activity, 5), 0, 0)
        })
        if (detail.isNotBlank()) {
            addView(TextView(activity).apply {
                text = ShiftInViewI18n.t(activity, detail)
                textSize = 13f * ShiftInViewExperience.textScale(activity)
                setTextColor(colors.muted)
                setPadding(0, dp(activity, 5), 0, 0)
                setLineSpacing(0f, 1.12f)
            })
        }

        onClick?.let { action ->
            isClickable = true
            isFocusable = true
            minimumHeight = dp(activity, MIN_TOUCH_TARGET_DP)
            setOnClickListener { action() }
        }
    }

    fun sectionCard(activity: Activity, title: String, subtitle: String = "") =
        LinearLayout(activity).apply {
            val colors = palette(activity)
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 16), dp(activity, 15), dp(activity, 16), dp(activity, 15))
            background = roundedSurface(activity, colors)

            addView(TextView(activity).apply {
                text = ShiftInViewI18n.t(activity, title)
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(colors.text)
            })
            if (subtitle.isNotBlank()) {
                addView(TextView(activity).apply {
                    text = ShiftInViewI18n.t(activity, subtitle)
                    textSize = 12.5f * ShiftInViewExperience.textScale(activity)
                    setTextColor(colors.muted)
                    setPadding(0, dp(activity, 4), 0, dp(activity, 8))
                    setLineSpacing(0f, 1.12f)
                })
            }
        }

    /** Social/discussion cards are visually distinct from neutral settings/content cards without becoming colorful tiles. */
    fun discussionCard(activity: Activity, title: String, subtitle: String = ""): LinearLayout =
        sectionCard(activity, title, subtitle).apply {
            val colors = palette(activity)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(activity, CARD_RADIUS_DP).toFloat()
                setColor(colors.surface)
                setStroke(dp(activity, 1), withAlpha(colors.teal, 105))
            }
        }

    /** Identity cards use a quieter soft surface to separate profile context from article/research content. */
    fun identityCard(activity: Activity, title: String, subtitle: String = ""): LinearLayout =
        sectionCard(activity, title, subtitle).apply {
            val colors = palette(activity)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(activity, CARD_RADIUS_DP).toFloat()
                setColor(colors.soft)
                setStroke(dp(activity, 1), withAlpha(colors.violet, if (isDark(activity)) 95 else 58))
            }
        }

    fun emptyState(
        activity: Activity,
        title: String,
        detail: String,
        action: String? = null,
        onAction: (() -> Unit)? = null
    ) = LinearLayout(activity).apply {
        val colors = palette(activity)
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(activity, 28), dp(activity, 46), dp(activity, 28), dp(activity, 46))

        addView(TextView(activity).apply {
            text = ShiftInViewI18n.t(activity, title)
            textSize = 18f * ShiftInViewExperience.textScale(activity)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(colors.text)
        })
        addView(TextView(activity).apply {
            text = ShiftInViewI18n.t(activity, detail)
            textSize = 14f * ShiftInViewExperience.textScale(activity)
            gravity = Gravity.CENTER
            setTextColor(colors.muted)
            setPadding(0, dp(activity, 8), 0, if (action != null) dp(activity, 16) else 0)
        })
        if (action != null && onAction != null) addView(quietButton(activity, action, onAction))
    }

    fun skeletonCard(activity: Activity) = MaterialCardView(activity).apply {
        val colors = palette(activity)
        radius = dp(activity, CARD_RADIUS_DP).toFloat()
        cardElevation = 0f
        strokeWidth = dp(activity, 1)
        strokeColor = colors.border
        setCardBackgroundColor(colors.surface)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO

        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 16), dp(activity, 16), dp(activity, 16), dp(activity, 16))
        }
        listOf(.30f, .88f, .72f, .56f).forEachIndexed { index, width ->
            box.addView(
                View(activity).apply {
                    background = GradientDrawable().apply {
                        setColor(colors.soft)
                        cornerRadius = dp(activity, 7).toFloat()
                    }
                },
                LinearLayout.LayoutParams(0, dp(activity, if (index == 1) 18 else 12), width).apply {
                    bottomMargin = dp(activity, 10)
                }
            )
        }
        addView(box)
    }

    fun signalBand(activity: Activity, score: Double) = ShiftInViewI18n.t(activity, signalBand(score))

    fun signalBand(score: Double) = when {
        score >= 75.0 -> "High signal"
        score >= 45.0 -> "Developing signal"
        else -> "Early signal"
    }

    fun signalTone(score: Double) = when {
        score >= 75.0 -> "accent"
        score >= 45.0 -> "positive"
        else -> "neutral"
    }

    fun confidenceBand(value: Double) = when {
        value >= .78 -> "Strong confidence"
        value >= .55 -> "Moderate confidence"
        else -> "Limited confidence"
    }

    fun clusterCard(
        activity: Activity,
        ranked: ShiftInViewRankedCluster,
        onRefresh: () -> Unit = {}
    ): LinearLayout {
        val cluster = ranked.cluster
        val card = sectionCard(
            activity,
            ShiftInViewDevelopmentPresentation.title(activity, cluster),
            "${ShiftInViewI18n.eventType(activity, cluster.eventType)} • ${signalBand(activity, cluster.signalScore)} • ${cluster.sourceCount} " +
                ShiftInViewI18n.t(activity, if (cluster.sourceCount == 1L) "source" else "sources")
        )
        card.addView(
            ShiftInViewArtworkView(activity).apply {
                bind(cluster.topics.firstOrNull() ?: cluster.entities.firstOrNull(), cluster.eventType, cluster.title)
                contentDescription = ShiftInViewI18n.t(activity, "Editorial visual for this development")
            },
            0,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 126)).apply { bottomMargin = dp(activity, 10) }
        )
        val labels = ShiftInViewLabels.forCluster(cluster).take(4)
        if (labels.isNotEmpty()) {
            val labelRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            labels.forEach { label -> labelRow.addView(pill(activity, label.text, label.tone)) }
            card.addView(HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(labelRow) })
        }
        val tags = ShiftInViewTags.typed(cluster.topics, cluster.entities, cluster.eventType)
        if (tags.isNotEmpty()) card.addView(typedTagStrip(activity, tags))
        card.setOnClickListener {
            activity.startActivity(android.content.Intent(activity, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", cluster.id))
        }
        return card
    }

    fun addCard(parent: LinearLayout, child: View, activity: Activity) {
        parent.addView(
            child,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(activity, 14) }
        )
    }

    fun fadeIn(view: View) {
        if (ShiftInViewExperience.reduceMotion(view.context)) {
            view.animate().cancel()
            view.alpha = 1f
            return
        }
        view.alpha = 0f
        view.animate().alpha(1f).setDuration(180).start()
    }

    fun dp(activity: Activity, value: Int) =
        (value * activity.resources.displayMetrics.density).toInt()

    fun relativeTime(activity: Activity, millis: Long?): String {
        if (millis == null) return ShiftInViewI18n.t(activity, "recent")
        val minutes = (System.currentTimeMillis() - millis).coerceAtLeast(0) / 60_000
        return if (ShiftInViewI18n.isTurkish(activity)) {
            when {
                minutes < 1 -> "şimdi"
                minutes < 60 -> "$minutes dk"
                minutes < 1_440 -> "${minutes / 60} sa"
                minutes < 10_080 -> "${minutes / 1_440} gün"
                else -> SimpleDateFormat("d MMM", Locale("tr", "TR")).format(Date(millis))
            }
        } else {
            when {
                minutes < 1 -> "now"
                minutes < 60 -> "${minutes}m"
                minutes < 1_440 -> "${minutes / 60}h"
                minutes < 10_080 -> "${minutes / 1_440}d"
                else -> SimpleDateFormat("MMM d", Locale.US).format(Date(millis))
            }
        }
    }

    fun relativeTime(millis: Long?): String {
        if (millis == null) return "recent"
        val minutes = (System.currentTimeMillis() - millis).coerceAtLeast(0) / 60_000
        return when {
            minutes < 1 -> "now"
            minutes < 60 -> "${minutes}m"
            minutes < 1_440 -> "${minutes / 60}h"
            minutes < 10_080 -> "${minutes / 1_440}d"
            else -> SimpleDateFormat("MMM d", Locale.US).format(Date(millis))
        }
    }

    private fun roundedSurface(activity: Activity, colors: Palette) = GradientDrawable().apply {
        setColor(colors.surface)
        cornerRadius = dp(activity, CARD_RADIUS_DP).toFloat()
        setStroke(dp(activity, 1), colors.border)
    }

    private fun withAlpha(color: Int, percent: Int): Int {
        val alpha = (255 * (percent.coerceIn(0, 100) / 100f)).toInt()
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }
}
