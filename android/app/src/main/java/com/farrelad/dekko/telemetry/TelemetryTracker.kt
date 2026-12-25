package com.farrelad.dekko.telemetry

import android.content.Context
import com.farrelad.dekko.ml.StageTracer

interface TelemetryTracker {
    fun init(context: Context)

    fun <T> trace(
        context: Context,
        stageName: String,
        operation: () -> T,
    ): T

    fun setExecutionContext(
        context: Context,
        modelId: String,
        stage: String,
    )

    fun recordNonFatal(
        context: Context,
        tag: String,
        throwable: Throwable,
    )

    fun logModelDownload(
        context: Context,
        modelId: String,
        success: Boolean,
        error: String? = null,
    )

    fun asStageTracer(context: Context): StageTracer =
        object : StageTracer {
            override fun <T> trace(
                stageName: String,
                operation: () -> T,
            ): T = this@TelemetryTracker.trace(context, stageName, operation)
        }
}

object NoOpTelemetryTracker : TelemetryTracker {
    override fun init(context: Context) = Unit

    override fun <T> trace(
        context: Context,
        stageName: String,
        operation: () -> T,
    ): T = operation()

    override fun setExecutionContext(
        context: Context,
        modelId: String,
        stage: String,
    ) = Unit

    override fun recordNonFatal(
        context: Context,
        tag: String,
        throwable: Throwable,
    ) = Unit

    override fun logModelDownload(
        context: Context,
        modelId: String,
        success: Boolean,
        error: String?,
    ) = Unit
}
