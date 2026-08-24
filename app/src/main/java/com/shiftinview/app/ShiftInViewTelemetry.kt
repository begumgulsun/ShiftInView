package com.shiftinview.app

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.os.Trace

/**
 * Privacy-conscious observability boundary.
 *
 * Analytics and Crashlytics remain optional dependencies so older host-project variants can
 * use observability without forcing optional analytics SDKs into every host build. Reflection is intentionally scoped
 * to those two optional SDK entry points. Never attach article bodies, free-form search text,
 * private reading history or other user-generated content to telemetry events.
 */
object ShiftInViewTelemetry {
    fun screen(context: Context, name: String) {
        event(context, "screen_view", mapOf("screen_name" to name.take(80)))
    }

    fun event(
        context: Context,
        name: String,
        params: Map<String, String> = emptyMap()
    ) {
        try {
            val analyticsClass = Class.forName("com.google.firebase.analytics.FirebaseAnalytics")
            val analytics = analyticsClass
                .getMethod("getInstance", Context::class.java)
                .invoke(null, context.applicationContext)
            val bundle = Bundle().apply {
                params.entries.take(12).forEach { (key, value) ->
                    putString(key.take(40), value.take(100))
                }
            }
            analyticsClass
                .getMethod("logEvent", String::class.java, Bundle::class.java)
                .invoke(analytics, name.take(40), bundle)
        } catch (_: ReflectiveOperationException) {
            // Optional analytics SDK is unavailable or incompatible; product behavior continues.
        } catch (_: LinkageError) {
            // Optional SDK linkage must never break the product loop.
        } catch (_: SecurityException) {
            // Reflection may be restricted in some host configurations.
        }
    }

    fun nonFatal(error: Throwable, area: String) {
        try {
            val crashlyticsClass = Class.forName("com.google.firebase.crashlytics.FirebaseCrashlytics")
            val crashlytics = crashlyticsClass.getMethod("getInstance").invoke(null)
            crashlyticsClass
                .getMethod("setCustomKey", String::class.java, String::class.java)
                .invoke(crashlytics, "shiftinview_area", area.take(80))
            crashlyticsClass
                .getMethod("recordException", Throwable::class.java)
                .invoke(crashlytics, error)
        } catch (_: ReflectiveOperationException) {
            // Crash reporting is optional.
        } catch (_: LinkageError) {
            // Optional SDK linkage must never break the product loop.
        } catch (_: SecurityException) {
            // Reflection may be restricted in some host configurations.
        }
    }

    inline fun <T> trace(context: Context, name: String, block: () -> T): T {
        val safeName = name.take(100)
        val startedAt = SystemClock.elapsedRealtime()
        Trace.beginSection(safeName)
        return try {
            block()
        } finally {
            Trace.endSection()
            event(
                context,
                "performance_trace",
                mapOf(
                    "trace_name" to safeName,
                    "duration_ms" to (SystemClock.elapsedRealtime() - startedAt).toString()
                )
            )
        }
    }
}
