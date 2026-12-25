package com.farrelad.dekko.di

import android.content.Context
import com.farrelad.dekko.ml.DermaScanEngine
import com.farrelad.dekko.ml.ModelRepository
import com.farrelad.dekko.ml.ModelStore
import com.farrelad.dekko.telemetry.FirebaseTelemetry
import com.farrelad.dekko.telemetry.TelemetryTracker
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors

/**
 * Lightweight manual dependency container owned by [com.farrelad.dekko.DermaScanApplication].
 * Centralizes shared dispatchers, model storage, inference engine, and telemetry.
 */
class AppContainer(
    context: Context,
    val telemetry: TelemetryTracker = FirebaseTelemetry,
    val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    val appContext: Context = context.applicationContext

    val inferenceExecutor = Executors.newSingleThreadExecutor()
    val inferenceDispatcher: CoroutineDispatcher = inferenceExecutor.asCoroutineDispatcher()

    val modelStore: ModelStore by lazy {
        ModelStore(
            context = appContext,
            telemetry = telemetry,
        )
    }

    val modelRepository: ModelRepository by lazy {
        ModelRepository(
            store = modelStore,
            ioDispatcher = ioDispatcher,
        )
    }

    val engine: DermaScanEngine by lazy {
        DermaScanEngine(
            context = appContext,
            store = modelStore,
            tracer = telemetry.asStageTracer(appContext),
        )
    }
}
