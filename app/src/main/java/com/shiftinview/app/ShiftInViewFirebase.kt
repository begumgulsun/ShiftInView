package com.shiftinview.app

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage

/** Injectable Firebase boundary used by Android data sources. */
interface ShiftInViewFirebaseAccess {
    val auth: FirebaseAuth
    val db: FirebaseFirestore
    val functions: FirebaseFunctions
    val messaging: FirebaseMessaging
    val storage: FirebaseStorage
}

/**
 * Single production Firebase construction boundary for the Android client.
 *
 * Repositories/data sources accept [ShiftInViewFirebaseAccess] instead of
 * constructing SDK singletons independently. Emulator/test wiring and future
 * dependency replacement therefore live in one place.
 */
object ShiftInViewFirebase : ShiftInViewFirebaseAccess {
    override val auth: FirebaseAuth by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { FirebaseAuth.getInstance() }
    override val db: FirebaseFirestore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { FirebaseFirestore.getInstance() }
    override val functions: FirebaseFunctions by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { FirebaseFunctions.getInstance() }
    override val messaging: FirebaseMessaging by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { FirebaseMessaging.getInstance() }
    override val storage: FirebaseStorage by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { FirebaseStorage.getInstance() }
}
