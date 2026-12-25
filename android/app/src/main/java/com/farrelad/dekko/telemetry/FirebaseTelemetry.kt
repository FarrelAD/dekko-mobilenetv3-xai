package com.farrelad.dekko.telemetry

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.perf.FirebasePerformance

/**
 * Safe wrapper around Firebase Performance and Crashlytics.
 * Gracefully no-ops when Firebase is not initialized (e.g. unit tests)
 * or when the user has not opted into health telemetry (`health_enabled`).
 */
object FirebaseTelemetry : TelemetryTracker {
    private const val TELEMETRY_PREFS = "telemetry"
    private const val KEY_HEALTH_ENABLED = "health_enabled"

    private fun isInitialized(context: Context): Boolean =
        runCatching {
            FirebaseApp.getApps(context.applicationContext).isNotEmpty()
        }.getOrDefault(false)

    private fun isOptedIn(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(TELEMETRY_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_HEALTH_ENABLED, false)

    override fun init(context: Context) {
        if (!isInitialized(context) || !isOptedIn(context)) return
        runCatching {
            FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(true)
        }
    }

    override fun <T> trace(
        context: Context,
        stageName: String,
        operation: () -> T,
    ): T {
        val trace =
            if (isInitialized(context) && isOptedIn(context)) {
                runCatching {
                    FirebasePerformance.getInstance().newTrace(stageName).apply { start() }
                }.getOrNull()
            } else {
                null
            }
        return try {
            operation()
        } finally {
            runCatching { trace?.stop() }
        }
    }

    override fun setExecutionContext(
        context: Context,
        modelId: String,
        stage: String,
    ) {
        if (!isInitialized(context) || !isOptedIn(context)) return
        runCatching {
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.setCustomKey("active_model", modelId)
            crashlytics.setCustomKey("active_stage", stage)
            crashlytics.log("Inference[$stage]: $modelId")
        }
    }

    override fun recordNonFatal(
        context: Context,
        tag: String,
        throwable: Throwable,
    ) {
        if (!isInitialized(context) || !isOptedIn(context)) return
        runCatching {
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.log("$tag: ${throwable.message ?: throwable.javaClass.simpleName}")
            crashlytics.recordException(throwable)
        }
    }

    override fun logModelDownload(
        context: Context,
        modelId: String,
        success: Boolean,
        error: String?,
    ) {
        if (!isInitialized(context) || !isOptedIn(context)) return
        runCatching {
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.log("ModelDownload[$modelId]: success=$success error=${error.orEmpty()}")
        }
    }
}
