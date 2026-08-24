package com.shiftinview.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import java.security.MessageDigest

object ShiftInViewDeviceRegistration {
    private const val NOTIFICATION_REQUEST_CODE = 6613

    fun ensureRegistered(context: Context? = null) {
        requestNotificationPermissionIfNeeded(context)
        val userId = ShiftInViewFirebase.auth.currentUser?.uid ?: return
        ShiftInViewFirebase.messaging.token.addOnSuccessListener { token ->
            save(userId, token)
        }
    }

    fun saveCurrentToken(token: String) {
        val userId = ShiftInViewFirebase.auth.currentUser?.uid ?: return
        save(userId, token)
    }

    private fun requestNotificationPermissionIfNeeded(context: Context?) {
        if (context !is Activity || Build.VERSION.SDK_INT < 33) return
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            return
        }
        context.requestPermissions(
            arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            NOTIFICATION_REQUEST_CODE
        )
    }

    private fun save(userId: String, token: String) {
        if (token.isBlank()) return
        ShiftInViewFirebase.db
            .collection("users/$userId/devices")
            .document(sha256(token))
            .set(
                mapOf(
                    "token" to token,
                    "platform" to "android",
                    "brand" to "ShiftInView",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
    }

    private fun sha256(value: String): String = MessageDigest
        .getInstance("SHA-256")
        .digest(value.toByteArray())
        .joinToString("") { byte -> "%02x".format(byte) }
}
