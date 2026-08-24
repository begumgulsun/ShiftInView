package com.shiftinview.app

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.min

/** Consumer-facing visual and interaction helpers that keep ShiftInView lively without turning it into a noisy social feed. */
object ShiftInViewLivingUi {
    private val quickEmoji = listOf("💡", "👀", "🔥", "🤖", "👍")

    fun profileHero(activity: Activity, profile: ShiftInViewPublicProfile): FrameLayout {
        val hero = FrameLayout(activity)
        val semantic = profile.coverTheme.ifBlank {
            profile.interests.firstOrNull().orEmpty().ifBlank { profile.expertiseAreas.firstOrNull().orEmpty() }.ifBlank { "technology" }
        }
        hero.addView(ShiftInViewArtworkView(activity).apply {
            bindProfile(semantic, profile.displayName)
            contentDescription = ShiftInViewProductCopy.text(activity, "Profile cover for ${profile.displayName}", "${profile.displayName} için profil kapak görseli")
        }, FrameLayout.LayoutParams(-1, ShiftInViewUi.dp(activity, 152)))
        if (profile.coverUrl.isNotBlank()) {
            val coverImage = android.widget.ImageView(activity).apply {
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                visibility = View.GONE
                contentDescription = ShiftInViewProductCopy.text(activity, "Profile cover for ${profile.displayName}", "${profile.displayName} için profil kapak görseli")
            }
            hero.addView(coverImage, FrameLayout.LayoutParams(-1, ShiftInViewUi.dp(activity, 152)))
            ShiftInViewImageLoader.load(coverImage, profile.coverUrl) { visible -> coverImage.visibility = if (visible) View.VISIBLE else View.GONE }
        }
        val copy = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ShiftInViewUi.dp(activity, 18), ShiftInViewUi.dp(activity, 16), ShiftInViewUi.dp(activity, 18), ShiftInViewUi.dp(activity, 14))
        }
        val label = profile.interests.take(3).joinToString("  •  ").ifBlank { profile.role }
        if (label.isNotBlank()) copy.addView(TextView(activity).apply {
            text = label
            textSize = 12f
            setTextColor(Color.WHITE)
            alpha = .88f
            setShadowLayer(8f, 0f, 2f, Color.argb(110, 0, 0, 0))
        })
        hero.addView(copy, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        hero.addView(
            ShiftInViewUi.readerAvatar(activity, profile.displayName, profile.avatarUrl, 92, profile.selectedFrameId, profile.dailyThought.isNotBlank()),
            FrameLayout.LayoutParams(ShiftInViewUi.dp(activity, 92), ShiftInViewUi.dp(activity, 92), Gravity.BOTTOM or Gravity.START).apply {
                marginStart = ShiftInViewUi.dp(activity, 18)
                bottomMargin = -ShiftInViewUi.dp(activity, 46)
            },
        )
        hero.setPadding(0, 0, 0, ShiftInViewUi.dp(activity, 48))
        return hero
    }

    fun topicHero(activity: Activity, label: String, type: String = "topic"): LinearLayout {
        val card = ShiftInViewUi.sectionCard(activity, label, topicDescription(activity, label, type))
        val artwork = ShiftInViewArtworkView(activity).apply {
            bind(label, if (type == "entity") "Company / entity" else "Technology topic", label)
            contentDescription = ShiftInViewProductCopy.text(activity, "Editorial visual for $label", "$label için editoryal görsel")
        }
        card.addView(artwork, 0, LinearLayout.LayoutParams(-1, ShiftInViewUi.dp(activity, 150)).apply {
            bottomMargin = ShiftInViewUi.dp(activity, 12)
        })
        return card
    }

    fun sourceMark(activity: Activity, sourceName: String): TextView {
        val initials = sourceName.split(Regex("\\s+")).filter(String::isNotBlank).take(2).joinToString("") { it.first().uppercase() }.take(2).ifBlank { "S" }
        return TextView(activity).apply {
            text = initials
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(ShiftInViewUi.textColor(activity))
            background = ShiftInViewUi.roundedBackground(activity, ShiftInViewUi.softSurfaceColor(activity), 10)
            contentDescription = ShiftInViewProductCopy.text(activity, "$sourceName source", "$sourceName kaynağı")
        }
    }

    fun addEmojiComposerRow(activity: Activity, input: EditText, host: LinearLayout) {
        val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.START }
        quickEmoji.forEach { emoji ->
            row.addView(TextView(activity).apply {
                text = emoji
                textSize = 20f
                gravity = Gravity.CENTER
                minWidth = ShiftInViewUi.dp(activity, 46)
                minHeight = ShiftInViewUi.dp(activity, 46)
                contentDescription = ShiftInViewProductCopy.text(activity, "Insert $emoji", "$emoji ekle")
                setOnClickListener {
                    val start = input.selectionStart.coerceAtLeast(0)
                    input.text.insert(start, emoji)
                    input.requestFocus()
                }
            })
        }
        host.addView(row)
    }

    fun addDiscoveryFallback(activity: Activity, host: LinearLayout, label: String, onExplore: () -> Unit, onFollow: (() -> Unit)? = null) {
        val card = ShiftInViewUi.sectionCard(
            activity,
            ShiftInViewProductCopy.text(activity, "Keep exploring", "Keşfetmeye devam et"),
            ShiftInViewProductCopy.text(
                activity,
                "There is not enough direct activity here yet. ShiftInView will still connect you to the closest developments, people and topics instead of leaving a dead end.",
                "Burada henüz yeterli doğrudan aktivite yok. ShiftInView seni boş bir sayfada bırakmak yerine en yakın gelişme, kişi ve konulara bağlar.",
            ),
        )
        card.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Search around ‘$label’", "‘$label’ çevresinde ara")) { onExplore() })
        if (onFollow != null) card.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Follow for new activity", "Yeni aktiviteler için takip et")) { onFollow() })
        ShiftInViewUi.addCard(host, card, activity)
    }

    fun topicDescription(activity: Activity, label: String, type: String): String {
        val key = label.lowercase()
        val en = when {
            "robot" in key -> "Robotics developments, companies, research and reader discussion — from autonomy and manipulation to real-world deployment."
            "security" in key || "passkey" in key || "cyber" in key -> "Security changes, authentication, incidents and the evidence that affects real-world risk."
            "quantum" in key -> "Quantum-computing research, hardware milestones and the evidence needed to separate progress from hype."
            "chip" in key || "semiconductor" in key || "accelerator" in key -> "Semiconductors, accelerators, efficiency and manufacturing changes that reshape the technology stack."
            "ai" in key || "model" in key || "agent" in key -> "AI models, products, agents and infrastructure — grouped around what materially changed and what to watch next."
            "cloud" in key -> "Cloud infrastructure, platforms, efficiency and operating-model changes across modern software systems."
            type == "entity" -> "A focused view of this company, lab or entity: developments, evidence, people discussing it and its trajectory over time."
            else -> "A focused technology view combining developments, evidence, discussion and related people without turning the page into a noisy feed."
        }
        val tr = when {
            "robot" in key -> "Otonomi ve manipülasyondan gerçek dünya kullanımına kadar robotik gelişmeleri, şirketler, araştırmalar ve kullanıcı tartışmaları."
            "security" in key || "passkey" in key || "cyber" in key -> "Güvenlik değişimleri, kimlik doğrulama, olaylar ve gerçek riski etkileyen kanıtlar."
            "quantum" in key -> "İlerlemeyi abartıdan ayırmak için kuantum araştırmaları, donanım kilometre taşları ve gerekli kanıtlar."
            "chip" in key || "semiconductor" in key || "accelerator" in key -> "Teknoloji yığınını değiştiren yarı iletken, hızlandırıcı, verimlilik ve üretim gelişmeleri."
            "ai" in key || "model" in key || "agent" in key -> "Yapay zekâ modelleri, ürünleri, ajanları ve altyapısı; gerçekten ne değiştiği ve sırada ne olduğu etrafında gruplanır."
            "cloud" in key -> "Modern yazılım sistemlerinde bulut altyapısı, platformlar, verimlilik ve işletim modeli değişimleri."
            type == "entity" -> "Bu şirket, laboratuvar veya varlık için gelişmeler, kanıtlar, konuşan kişiler ve zaman içindeki gidişatı bir araya getiren odaklı görünüm."
            else -> "Sayfayı gürültülü bir akışa çevirmeden gelişmeleri, kanıtları, tartışmaları ve ilgili kişileri bir araya getiren odaklı teknoloji görünümü."
        }
        return ShiftInViewProductCopy.text(activity, en, tr)
    }
}

class ProfileCoverView(activity: Activity) : View(activity) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var semantic: String = "technology"
    fun bind(value: String) { semantic = value.lowercase(); invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat(); if (w <= 0 || h <= 0) return
        val (a, b) = palette(semantic)
        paint.shader = LinearGradient(0f, 0f, w, h, a, b, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f, 0f, w, h), 32f, 32f, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = min(w, h) * .012f
        paint.color = Color.argb(52, 255, 255, 255)
        repeat(7) { i ->
            val x = w * (.08f + i * .14f)
            canvas.drawLine(x, 0f, x - w * .16f, h, paint)
        }
        paint.style = Paint.Style.FILL
        repeat(5) { i ->
            paint.color = Color.argb(28 + i * 7, 255, 255, 255)
            val r = min(w, h) * (.10f + i * .025f)
            canvas.drawCircle(w * (.72f + i * .04f), h * (.28f + i * .05f), r, paint)
        }
    }

    private fun palette(value: String): Pair<Int, Int> = when {
        "robot" in value -> Color.rgb(38, 54, 88) to Color.rgb(105, 65, 133)
        "security" in value || "cyber" in value -> Color.rgb(16, 69, 79) to Color.rgb(30, 106, 100)
        "quantum" in value -> Color.rgb(31, 42, 99) to Color.rgb(66, 92, 157)
        "chip" in value || "semiconductor" in value -> Color.rgb(71, 51, 28) to Color.rgb(139, 91, 35)
        "cloud" in value -> Color.rgb(35, 75, 113) to Color.rgb(60, 118, 156)
        "climate" in value || "sustain" in value -> Color.rgb(31, 88, 73) to Color.rgb(71, 128, 94)
        else -> Color.rgb(35, 48, 93) to Color.rgb(76, 70, 139)
    }
}
