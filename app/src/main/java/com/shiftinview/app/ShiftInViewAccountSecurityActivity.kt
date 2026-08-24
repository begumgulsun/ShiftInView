package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import com.google.firebase.auth.EmailAuthProvider

/** Standard Firebase-auth account controls kept separate from privacy/data deletion. */
class ShiftInViewAccountSecurityActivity : Activity() {
    private lateinit var body: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, content) = ShiftInViewUi.detailScreen(
            this,
            "Account security",
            "Email verification and password controls for your signed-in account."
        )
        body = content
        finishShiftScreen(root)
        render()
    }

    private fun render() {
        body.removeAllViews()
        val user = ShiftInViewFirebase.auth.currentUser
        if (user == null) {
            body.addView(ShiftInViewUi.emptyState(this, "Sign in required", "Connect a real Firebase account to manage email and password."))
            return
        }

        body.addView(ShiftInViewUi.section(this, "Email"))
        val email = user.email.orEmpty()
        body.addView(
            ShiftInViewUi.sectionCard(
                this,
                email.ifBlank { ShiftInViewI18n.t(this, "No email address") },
                ShiftInViewI18n.t(this, if (user.isEmailVerified) "Verified" else "Not verified")
            )
        )
        if (!user.isEmailVerified && email.isNotBlank()) {
            body.addView(ShiftInViewUi.button(this, "Send verification email") {
                user.sendEmailVerification()
                    .addOnSuccessListener { shiftToast(ShiftInViewI18n.t(this, "Verification email sent")) }
                    .addOnFailureListener { shiftToast(it.message ?: ShiftInViewI18n.t(this, "Could not send verification email")) }
            })
        }
        body.addView(ShiftInViewUi.quietButton(this, "Change email") { changeEmail() })

        body.addView(ShiftInViewUi.section(this, "Password"))
        body.addView(ShiftInViewUi.bodyText(this, "Sensitive changes require your current password to re-authenticate the session.", true))
        body.addView(ShiftInViewUi.quietButton(this, "Change password") { changePassword() })
    }

    private fun changeEmail() {
        val user = ShiftInViewFirebase.auth.currentUser ?: return
        val input = EditText(this).apply {
            hint = ShiftInViewI18n.t(this@ShiftInViewAccountSecurityActivity, "New email")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            minHeight = ShiftInViewUi.dp(this@ShiftInViewAccountSecurityActivity, 48)
        }
        AlertDialog.Builder(this)
            .setTitle(ShiftInViewI18n.t(this, "Change email"))
            .setView(input)
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(this, "Send verification link")) { _, _ ->
                val email = input.text.toString().trim()
                if (email.isBlank()) return@setPositiveButton
                user.verifyBeforeUpdateEmail(email)
                    .addOnSuccessListener { shiftToast(ShiftInViewI18n.t(this, "Verification link sent to the new email")) }
                    .addOnFailureListener { shiftToast(it.message ?: ShiftInViewI18n.t(this, "Could not start email change")) }
            }
            .show()
    }

    private fun changePassword() {
        val user = ShiftInViewFirebase.auth.currentUser ?: return
        val email = user.email.orEmpty()
        if (email.isBlank() || user.providerData.none { it.providerId == EmailAuthProvider.PROVIDER_ID }) {
            shiftToast(ShiftInViewI18n.t(this, "Password change is available for email/password accounts."))
            return
        }
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ShiftInViewUi.dp(this@ShiftInViewAccountSecurityActivity, 24), 0, ShiftInViewUi.dp(this@ShiftInViewAccountSecurityActivity, 24), 0)
        }
        val current = EditText(this).apply {
            hint = ShiftInViewI18n.t(this@ShiftInViewAccountSecurityActivity, "Current password")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val next = EditText(this).apply {
            hint = ShiftInViewI18n.t(this@ShiftInViewAccountSecurityActivity, "New password")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        wrap.addView(current); wrap.addView(next)
        AlertDialog.Builder(this)
            .setTitle(ShiftInViewI18n.t(this, "Change password"))
            .setView(wrap)
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(this, "Change password")) { _, _ ->
                val currentPassword = current.text.toString()
                val newPassword = next.text.toString()
                if (currentPassword.isBlank() || newPassword.length < 8) {
                    shiftToast(ShiftInViewI18n.t(this, "Use your current password and a new password of at least 8 characters."))
                    return@setPositiveButton
                }
                user.reauthenticate(EmailAuthProvider.getCredential(email, currentPassword))
                    .continueWithTask { task ->
                        if (!task.isSuccessful) throw task.exception ?: IllegalStateException("Re-authentication failed")
                        user.updatePassword(newPassword)
                    }
                    .addOnSuccessListener { shiftToast(ShiftInViewI18n.t(this, "Password updated")) }
                    .addOnFailureListener { shiftToast(it.message ?: ShiftInViewI18n.t(this, "Could not update password")) }
            }
            .show()
    }
}
