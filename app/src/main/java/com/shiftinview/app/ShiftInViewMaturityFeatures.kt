package com.shiftinview.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import kotlin.math.ln

/** Modern Sign in with Google boundary. Requires the public OAuth Web client ID in resources. */
object ShiftInViewGoogleSignIn {
    fun configured(context: Context): Boolean = context.getString(R.string.shiftinview_google_web_client_id).trim().isNotBlank()

    fun start(activity: Activity, onStatus: (String) -> Unit, onDone: (Boolean) -> Unit) {
        val clientId = activity.getString(R.string.shiftinview_google_web_client_id).trim()
        if (clientId.isBlank()) {
            onStatus(ShiftInViewProductCopy.text(activity,
                "Google sign-in needs the production OAuth client ID before release.",
                "Google ile giriş için yayın öncesinde production OAuth istemci kimliği yapılandırılmalı."))
            return onDone(false)
        }
        val option = GetSignInWithGoogleOption.Builder(clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val manager = CredentialManager.create(activity)
        onStatus(ShiftInViewProductCopy.text(activity, "Opening Google sign-in…", "Google ile giriş açılıyor…"))
        manager.getCredentialAsync(
            activity,
            request,
            CancellationSignal(),
            ContextCompat.getMainExecutor(activity),
            object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
                override fun onResult(result: GetCredentialResponse) {
                    val credential = result.credential
                    if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        onStatus(ShiftInViewProductCopy.text(activity, "Google did not return a usable credential.", "Google kullanılabilir bir kimlik bilgisi döndürmedi."))
                        return onDone(false)
                    }
                    val token = runCatching { GoogleIdTokenCredential.createFrom(credential.data).idToken }.getOrNull()
                    if (token.isNullOrBlank()) {
                        onStatus(ShiftInViewProductCopy.text(activity, "Could not read the Google credential.", "Google kimlik bilgisi okunamadı."))
                        return onDone(false)
                    }
                    val firebaseCredential = GoogleAuthProvider.getCredential(token, null)
                    val current = ShiftInViewFirebase.auth.currentUser
                    val task = if (current?.isAnonymous == true) current.linkWithCredential(firebaseCredential)
                    else ShiftInViewFirebase.auth.signInWithCredential(firebaseCredential)
                    task.addOnCompleteListener { authTask ->
                        if (authTask.isSuccessful) {
                            onDone(true)
                        } else if (current?.isAnonymous == true && authTask.exception is FirebaseAuthUserCollisionException) {
                            AlertDialog.Builder(activity)
                                .setTitle(ShiftInViewProductCopy.text(activity, "This Google account already has ShiftInView data", "Bu Google hesabında zaten ShiftInView verileri var"))
                                .setMessage(ShiftInViewProductCopy.text(activity,
                                    "Your current guest session has private local/account data. To avoid silently losing or mixing it, ShiftInView will not merge the two accounts automatically. You can keep browsing as a guest, or sign in to the existing Google account without merging this guest session.",
                                    "Mevcut misafir oturumunda özel yerel/hesap verileri var. Bunları sessizce kaybetmemek veya yanlış birleştirmemek için ShiftInView iki hesabı otomatik birleştirmez. Misafir olarak devam edebilir veya bu misafir oturumunu birleştirmeden mevcut Google hesabına giriş yapabilirsin."))
                                .setNegativeButton(ShiftInViewProductCopy.text(activity, "Keep guest session", "Misafir oturumunu koru")) { _, _ -> onDone(false) }
                                .setPositiveButton(ShiftInViewProductCopy.text(activity, "Sign in without merging", "Birleştirmeden giriş yap")) { _, _ ->
                                    ShiftInViewFirebase.auth.signInWithCredential(firebaseCredential).addOnCompleteListener { existingTask ->
                                        if (existingTask.isSuccessful) onDone(true)
                                        else { onStatus(existingTask.exception?.localizedMessage ?: ShiftInViewProductCopy.text(activity, "Google sign-in could not be completed.", "Google ile giriş tamamlanamadı.")); onDone(false) }
                                    }
                                }.show()
                        } else {
                            onStatus(authTask.exception?.localizedMessage ?: ShiftInViewProductCopy.text(activity, "Google sign-in could not be completed.", "Google ile giriş tamamlanamadı."))
                            onDone(false)
                        }
                    }
                }

                override fun onError(e: GetCredentialException) {
                    onStatus(ShiftInViewProductCopy.text(activity, "Google sign-in was cancelled or unavailable.", "Google ile giriş iptal edildi veya kullanılamıyor."))
                    onDone(false)
                }
            },
        )
    }

    fun clearCredentialState(context: Context) {
        runCatching {
            CredentialManager.create(context).clearCredentialStateAsync(
                androidx.credentials.ClearCredentialStateRequest(),
                CancellationSignal(),
                ContextCompat.getMainExecutor(context),
                object : CredentialManagerCallback<Void?, androidx.credentials.exceptions.ClearCredentialException> {
                    override fun onResult(result: Void?) = Unit
                    override fun onError(e: androidx.credentials.exceptions.ClearCredentialException) = Unit
                },
            )
        }
    }
}

/** One-shot voice input. It is deliberately not a continuous listening service. */
class ShiftInViewVoiceInput(
    private val activity: Activity,
    private val onText: (String) -> Unit,
    private val onStatus: (String) -> Unit,
) : RecognitionListener {
    private var recognizer: SpeechRecognizer? = null

    fun canStart(): Boolean = ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun start() {
        if (!SpeechRecognizer.isRecognitionAvailable(activity)) {
            onStatus(ShiftInViewProductCopy.text(activity, "Voice search is not available on this device.", "Bu cihazda sesli arama kullanılamıyor."))
            return
        }
        stop()
        recognizer = if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(activity)) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(activity)
        } else SpeechRecognizer.createSpeechRecognizer(activity)
        recognizer?.setRecognitionListener(this)
        val locale = if (ShiftInViewI18n.isTurkish(activity)) "tr-TR" else "en-US"
        recognizer?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        })
        onStatus(ShiftInViewProductCopy.text(activity, "Listening…", "Dinliyorum…"))
    }

    fun stop() { recognizer?.stopListening(); recognizer?.destroy(); recognizer = null }
    override fun onReadyForSpeech(params: Bundle?) = Unit
    override fun onBeginningOfSpeech() = Unit
    override fun onRmsChanged(rmsdB: Float) = Unit
    override fun onBufferReceived(buffer: ByteArray?) = Unit
    override fun onEndOfSpeech() = Unit
    override fun onError(error: Int) { onStatus(ShiftInViewProductCopy.text(activity, "I couldn't catch that. Try again.", "Bunu anlayamadım. Tekrar deneyebilirsin.")); stop() }
    override fun onResults(results: Bundle?) {
        val value = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
        if (value.isNotBlank()) onText(value) else onStatus(ShiftInViewProductCopy.text(activity, "No speech was detected.", "Ses algılanamadı."))
        stop()
    }
    override fun onPartialResults(partialResults: Bundle?) = Unit
    override fun onEvent(eventType: Int, params: Bundle?) = Unit
}

/** Session-only privacy switch. Closing the app naturally resets it. */
object ShiftInViewPrivateReadingSession {
    @Volatile private var paused = false
    fun isPaused(): Boolean = paused
    fun setPaused(value: Boolean) { paused = value }
}

object ShiftInViewCommentSortPolicy {
    enum class Mode { BEST, NEWEST }
    fun bestScore(reactions: Map<String, Long>, replyCount: Long, createdAtSeconds: Long): Double {
        val helpful = (reactions["useful"] ?: 0L).coerceAtLeast(0L)
        val notHelpful = (reactions["not_useful"] ?: 0L).coerceAtLeast(0L)
        val percent = ShiftInViewCommentEvaluationPolicy.helpfulPercent(helpful, notHelpful).toDouble()
        val evidencePenalty = (reactions["needs_evidence"] ?: 0L).coerceAtLeast(0L).coerceAtMost(8L) * 0.8
        val confidence = ln(1.0 + helpful + notHelpful) * 4.0
        val discussion = ln(1.0 + replyCount.coerceAtLeast(0L)) * 2.0
        return percent + confidence + discussion - evidencePenalty + createdAtSeconds / 1.0e12
    }
}

class ShiftInViewCommunityStandardsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            ShiftInViewProductCopy.text(this, "Community standards & terms", "Topluluk ilkeleri ve kullanım koşulları"),
            ShiftInViewProductCopy.text(this,
                "Clear rules for useful, evidence-aware discussion. These principles apply to posts, comments, profiles and collaborative research.",
                "Yararlı ve kanıta duyarlı tartışma için açık kurallar. Bu ilkeler postlar, yorumlar, profiller ve ortak araştırmalar için geçerlidir."),
        )
        finishShiftScreen(root)
        val sections = listOf(
            ShiftInViewProductCopy.text(this, "Be useful, not loud", "Sesini değil katkını büyüt") to ShiftInViewProductCopy.text(this,
                "Disagreement is welcome. Harassment, repeated disruption, impersonation and coordinated brigading are not.",
                "Fikir ayrılığı doğaldır. Taciz, sürekli sabote etme, kimliğe bürünme ve koordineli oy/manipülasyon kabul edilmez."),
            ShiftInViewProductCopy.text(this, "Claims should be checkable", "İddialar kontrol edilebilir olmalı") to ShiftInViewProductCopy.text(this,
                "When a factual claim matters, add a source or be open to a Needs evidence response. Community reactions never become ShiftInView evidence.",
                "Önemli bir olgusal iddiada kaynak ekle veya Kanıt gerekli geri bildirimine açık ol. Topluluk tepkileri hiçbir zaman ShiftInView kanıtına dönüşmez."),
            ShiftInViewProductCopy.text(this, "No manipulation", "Manipülasyon yok") to ShiftInViewProductCopy.text(this,
                "Spam, fake engagement, coordinated voting, misleading identity signals and artificial amplification can be limited or removed.",
                "Spam, sahte etkileşim, koordineli oylama, yanıltıcı kimlik sinyalleri ve yapay büyütme sınırlandırılabilir veya kaldırılabilir."),
            ShiftInViewProductCopy.text(this, "AI-assisted content must be transparent", "Yapay zekâ destekli içerik şeffaf olmalı") to ShiftInViewProductCopy.text(this,
                "AI assistance is allowed when disclosed. Do not present generated or altered material as a verified primary source.",
                "Yapay zekâ desteği açıkça belirtildiğinde kullanılabilir. Üretilmiş veya değiştirilmiş içeriği doğrulanmış birincil kaynak gibi sunma."),
            ShiftInViewProductCopy.text(this, "Privacy and safety", "Gizlilik ve güvenlik") to ShiftInViewProductCopy.text(this,
                "Do not publish private personal information, threats or instructions intended to cause harm. Use Report for content that needs moderation.",
                "Özel kişisel bilgileri, tehditleri veya zarar vermeyi amaçlayan talimatları yayımlama. Moderasyon gereken içerikte Bildir seçeneğini kullan."),
            ShiftInViewProductCopy.text(this, "Account and content responsibility", "Hesap ve içerik sorumluluğu") to ShiftInViewProductCopy.text(this,
                "You are responsible for what you publish. ShiftInView may remove content or restrict accounts when safety, authenticity or platform integrity requires it.",
                "Yayımladığın içerikten sen sorumlusun. Güvenlik, özgünlük veya platform bütünlüğü gerektiğinde ShiftInView içerik kaldırabilir veya hesapları sınırlandırabilir."),
        )
        sections.forEach { (title, text) -> ShiftInViewUi.addCard(body, ShiftInViewUi.sectionCard(this, title, text), this) }
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "For release, the final legal Terms of Service and Privacy Policy should be published at the official ShiftInView domain and linked here.",
            "Yayın aşamasında nihai Kullanım Koşulları ve Gizlilik Politikası resmi ShiftInView alan adında yayımlanıp buraya bağlanmalıdır."), true))
    }
}

class ShiftInViewContributionImpactActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            ShiftInViewProductCopy.text(this, "Contribution impact", "Katkı etkisi"),
            ShiftInViewProductCopy.text(this,
                "A private quality-oriented view of how people responded to your contributions — not reach, impressions or a popularity score.",
                "Katkılarına insanların nasıl karşılık verdiğini gösteren özel ve kalite odaklı görünüm — erişim, gösterim veya popülerlik puanı değildir."),
        )
        finishShiftScreen(root)
        val uid = ShiftInViewSession.readableUid().orEmpty()
        if (uid.isBlank()) { body.addView(ShiftInViewUi.emptyState(this, "Sign in first", "Contribution impact belongs to your account.")); return }
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; body.addView(host)
        ShiftInViewSocialRepository.loadSharesForProfile(uid) { shares ->
            ShiftInViewReaderSignalRepository.loadByOwner(uid) { signals ->
                host.removeAllViews()
                val replies = shares.sumOf { it.postCommentCount } + signals.sumOf { it.commentCount }
                val useful = shares.sumOf { (it.postReactionCounts["useful"] ?: 0L) + (it.postReactionCounts["insightful"] ?: 0L) } + signals.sumOf { it.reactionCount }
                val revised = shares.count { it.editCount > 0L }
                val collaborative = shares.count { it.coAuthorUids.isNotEmpty() }
                val rated = shares.sumOf { it.postRatingCount } + signals.sumOf { it.assessmentCount }
                val metrics = listOf(
                    ShiftInViewProductCopy.text(this, "Public contributions", "Herkese açık katkılar") to (shares.size + signals.size).toLong(),
                    ShiftInViewProductCopy.text(this, "Meaningful replies received", "Alınan anlamlı yanıtlar") to replies,
                    ShiftInViewProductCopy.text(this, "Useful / insightful responses", "Yararlı / ufuk açıcı tepkiler") to useful,
                    ShiftInViewProductCopy.text(this, "Updated after publishing", "Yayımdan sonra güncellenen") to revised.toLong(),
                    ShiftInViewProductCopy.text(this, "Collaborative contributions", "Ortak katkılar") to collaborative.toLong(),
                    ShiftInViewProductCopy.text(this, "Community assessments", "Topluluk değerlendirmeleri") to rated,
                )
                metrics.forEach { (label, value) -> host.addView(ShiftInViewUi.metricCard(this, label, value.toString(), ShiftInViewProductCopy.text(this, "Private to you · never affects Signal Score", "Yalnız sana özel · Signal Score'u etkilemez"))) }
                host.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
                    "ShiftInView intentionally does not show impressions, viral reach or a creator rank here. The goal is to understand whether a contribution created useful follow-up.",
                    "ShiftInView burada özellikle gösterim, viral erişim veya üretici sıralaması göstermez. Amaç katkının yararlı bir devam etkisi oluşturup oluşturmadığını anlamaktır."), true))
            }
        }
    }
}

object ShiftInViewLargeScreen {
    fun isWide(context: Context): Boolean = context.resources.configuration.screenWidthDp >= 840
}
