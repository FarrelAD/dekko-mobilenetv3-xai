package com.farrelad.dekko.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import com.google.firebase.perf.FirebasePerformance
import org.json.JSONArray
import org.json.JSONObject
import java.nio.FloatBuffer
import kotlin.math.ceil

data class InferenceResult(
    val model: DermaModel,
    val logit: Float,
    val pMalignant: Float,
    val predictedLabel: String,
    val cam7x7: FloatArray,
    val roiBitmap: Bitmap,
    val camOverlayBitmap: Bitmap,
    val modelLoadMs: Double,
    val preprocessMs: Double,
    val inferenceMs: Double,
    val camRenderMs: Double,
    val totalMs: Double,
)

data class BenchmarkSummary(
    val model: DermaModel,
    val runs: Int,
    val meanMs: Double,
    val medianMs: Double,
    val minMs: Double,
    val p95Ms: Double,
    val fps: Double,
    val deviceName: String,
    val androidVersion: String,
    val abi: String,
    val cpuCores: Int,
    val samplesMs: List<Double> = emptyList(),
    val warmupRuns: Int = 3,
    val appVersion: String = "unknown",
    val timestampUtc: String = "unknown",
) {
    fun toJson(): String {
        return JSONObject().apply {
            put("schema_version", 1)
            put("device", deviceName)
            put("android_version", androidVersion)
            put("abi", abi)
            put("cpu_cores", cpuCores)
            put("model", model.id)
            put("onnx_size_mb", model.sizeMb)
            put("onnx_runtime_version", "1.20.0")
            put("app_version", appVersion)
            put("timestamp_utc", timestampUtc)
            put("benchmark_scope", "onnx_session_run")
            put("input", "bundled_sample_0")
            put("warmup_runs", warmupRuns)
            put("runs", runs)
            put("samples_ms", JSONArray(samplesMs))
            put("mean_inference_ms", meanMs)
            put("median_inference_ms", medianMs)
            put("min_inference_ms", minMs)
            put("p95_inference_ms", p95Ms)
            put("estimated_runs_per_second", fps)
            put("fps", fps)
        }.toString(2)
    }
}

internal fun benchmarkPercentiles(samples: List<Double>): Pair<Double, Double> {
    require(samples.isNotEmpty())
    val sorted = samples.sorted()
    val middle = sorted.size / 2
    val median = if (sorted.size % 2 == 0) (sorted[middle - 1] + sorted[middle]) / 2 else sorted[middle]
    val p95 = sorted[ceil(sorted.size * 0.95).toInt() - 1]
    return median to p95
}

class DermaScanEngine(private val context: Context) : AutoCloseable {
    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()
    private var currentModel: DermaModel? = null
    private var session: OrtSession? = null
    private var lastLoadMs: Double = 0.0
    private val store = ModelStore(context)

    /** Drops the loaded session when its model file is removed or replaced. */
    @Synchronized
    fun release(model: DermaModel) {
        if (currentModel == model) {
            session?.close()
            session = null
            currentModel = null
        }
    }

    @Synchronized
    fun ensureModelLoaded(model: DermaModel): Double {
        if (currentModel == model && session != null) {
            return 0.0
        }
        session?.close()
        session = null

        val t0 = System.nanoTime()
        val modelFile = store.fileFor(model)
        if (!modelFile.isFile) throw ModelNotInstalledException(model)
        val opts =
            OrtSession.SessionOptions().apply {
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                setIntraOpNumThreads(minOf(4, Runtime.getRuntime().availableProcessors()))
            }
        session = env.createSession(modelFile.absolutePath, opts)
        currentModel = model
        lastLoadMs = (System.nanoTime() - t0) / 1_000_000.0
        return lastLoadMs
    }

    private inline fun <T> traceStage(
        name: String,
        operation: () -> T,
    ): T {
        val enabled =
            context.getSharedPreferences("telemetry", Context.MODE_PRIVATE)
                .getBoolean("health_enabled", false)
        val trace =
            if (enabled) {
                runCatching {
                    FirebasePerformance.getInstance().newTrace(name).apply { start() }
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

    @Synchronized
    fun analyze(
        sourceBitmap: Bitmap,
        model: DermaModel,
        overlayAlpha: Float = 0.45f,
    ): InferenceResult {
        val totalStart = System.nanoTime()
        val loadMs =
            if (currentModel == model && session != null) {
                0.0
            } else {
                traceStage("model_load") { ensureModelLoaded(model) }
            }
        val activeSession = checkNotNull(session)

        val prepStart = System.nanoTime()
        val prepTrace =
            traceStage("image_preprocessing") {
                val roiBitmap = CamRenderer.resizeTo224(sourceBitmap)
                val pixels = IntArray(CamRenderer.INPUT_SIZE * CamRenderer.INPUT_SIZE)
                roiBitmap.getPixels(
                    pixels,
                    0,
                    CamRenderer.INPUT_SIZE,
                    0,
                    0,
                    CamRenderer.INPUT_SIZE,
                    CamRenderer.INPUT_SIZE,
                )
                val nchw = CamRenderer.argbPixelsToNchw(pixels)
                val shape = longArrayOf(1, 3, CamRenderer.INPUT_SIZE.toLong(), CamRenderer.INPUT_SIZE.toLong())
                val inputTensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(nchw), shape)
                roiBitmap to inputTensor
            }
        val (roiBitmap, inputTensor) = prepTrace
        val preprocessMs = (System.nanoTime() - prepStart) / 1_000_000.0

        val infStart = System.nanoTime()
        val (logit, cam7x7) = traceStage("onnx_inference") { runInferenceSession(activeSession, inputTensor) }
        val inferenceMs = (System.nanoTime() - infStart) / 1_000_000.0

        val camStart = System.nanoTime()
        val overlay = traceStage("gradcam_render") { CamRenderer.createOverlayBitmap(roiBitmap, cam7x7, overlayAlpha) }
        val camRenderMs = (System.nanoTime() - camStart) / 1_000_000.0

        val pMalignant = CamRenderer.sigmoid(logit)
        val label = if (pMalignant >= 0.5f) "Malignant" else "Benign"
        val totalMs = (System.nanoTime() - totalStart) / 1_000_000.0

        return InferenceResult(
            model = model,
            logit = logit,
            pMalignant = pMalignant,
            predictedLabel = label,
            cam7x7 = cam7x7,
            roiBitmap = roiBitmap,
            camOverlayBitmap = overlay,
            modelLoadMs = loadMs,
            preprocessMs = preprocessMs,
            inferenceMs = inferenceMs,
            camRenderMs = camRenderMs,
            totalMs = totalMs,
        )
    }

    private fun runInferenceSession(
        activeSession: OrtSession,
        inputTensor: OnnxTensor,
    ): Pair<Float, FloatArray> {
        val cam7x7 = FloatArray(CamRenderer.CAM_SIZE * CamRenderer.CAM_SIZE)
        inputTensor.use { tensor ->
            activeSession.run(mapOf("input" to tensor)).use { outputs ->
                @Suppress("UNCHECKED_CAST")
                val logitArr = outputs[0].value as Array<FloatArray>
                val logit = logitArr[0][0]

                @Suppress("UNCHECKED_CAST")
                val camTensor = outputs[1].value as Array<Array<Array<FloatArray>>>
                val cam2d = camTensor[0][0]
                for (r in 0 until CamRenderer.CAM_SIZE) {
                    cam2d[r].copyInto(cam7x7, destinationOffset = r * CamRenderer.CAM_SIZE)
                }
                return logit to cam7x7
            }
        }
    }

    @Synchronized
    fun runBenchmark(
        sourceBitmap: Bitmap,
        model: DermaModel,
        runs: Int = 20,
        warmupRuns: Int = 3,
    ): BenchmarkSummary {
        require(runs > 0 && warmupRuns >= 0)
        ensureModelLoaded(model)
        val activeSession = checkNotNull(session)

        val roiBitmap = CamRenderer.resizeTo224(sourceBitmap)
        val pixels = IntArray(CamRenderer.INPUT_SIZE * CamRenderer.INPUT_SIZE)
        roiBitmap.getPixels(
            pixels,
            0,
            CamRenderer.INPUT_SIZE,
            0,
            0,
            CamRenderer.INPUT_SIZE,
            CamRenderer.INPUT_SIZE,
        )
        val nchw = CamRenderer.argbPixelsToNchw(pixels)
        val shape = longArrayOf(1, 3, CamRenderer.INPUT_SIZE.toLong(), CamRenderer.INPUT_SIZE.toLong())

        OnnxTensor.createTensor(env, FloatBuffer.wrap(nchw), shape).use { tensor ->
            repeat(warmupRuns) {
                activeSession.run(mapOf("input" to tensor)).close()
            }
            val timings = DoubleArray(runs)
            for (i in 0 until runs) {
                val t0 = System.nanoTime()
                activeSession.run(mapOf("input" to tensor)).close()
                timings[i] = (System.nanoTime() - t0) / 1_000_000.0
            }
            val mean = timings.average()
            val (median, p95) = benchmarkPercentiles(timings.toList())
            val min = timings.minOrNull()!!

            return BenchmarkSummary(
                model = model,
                runs = runs,
                meanMs = mean,
                medianMs = median,
                minMs = min,
                p95Ms = p95,
                fps = if (mean > 0.0) 1000.0 / mean else 0.0,
                deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
                cpuCores = Runtime.getRuntime().availableProcessors(),
                samplesMs = timings.toList(),
                warmupRuns = warmupRuns,
                appVersion = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown",
                timestampUtc = java.time.Instant.now().toString(),
            )
        }
    }

    override fun close() {
        session?.close()
        session = null
        env.close()
    }
}
