package com.farrelad.dekko.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.ceil

interface StageTracer {
    fun <T> trace(
        stageName: String,
        operation: () -> T,
    ): T

    companion object {
        val NOOP =
            object : StageTracer {
                override fun <T> trace(
                    stageName: String,
                    operation: () -> T,
                ): T = operation()
            }
    }
}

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
    val socModel: String = "unknown",
    val totalRamMb: Long = 0L,
    val isEmulator: Boolean = false,
) {
    fun toJson(): String {
        return JSONObject().apply {
            put("schema_version", 1)
            put("device", deviceName)
            put("android_version", androidVersion)
            put("abi", abi)
            put("cpu_cores", cpuCores)
            put("soc_model", socModel)
            put("total_ram_mb", totalRamMb)
            put("is_emulator", isEmulator)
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

class DermaScanEngine(
    private val context: Context,
    private val store: ModelStore = ModelStore(context),
    private val tracer: StageTracer = StageTracer.NOOP,
) : AutoCloseable {
    private val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }
    private var currentModel: DermaModel? = null
    private var session: OrtSession? = null
    private var inputName: String = DEFAULT_INPUT_NAME
    private var lastLoadMs: Double = 0.0

    private val pixelBuffer = IntArray(CamRenderer.INPUT_SIZE * CamRenderer.INPUT_SIZE)
    private var directFloatBuffer: FloatBuffer? = null
    private var reusableTensor: OnnxTensor? = null
    private var reusableInputs: Map<String, OnnxTensor>? = null

    /** Drops the loaded session when its model file is removed or replaced. */
    @Synchronized
    fun release(model: DermaModel) {
        if (currentModel == model) {
            closeSessionAndBuffers()
        }
    }

    @Synchronized
    fun ensureModelLoaded(model: DermaModel): Double {
        if (currentModel == model && session != null) {
            return 0.0
        }
        closeSessionAndBuffers()

        val t0 = System.nanoTime()
        val modelFile = store.fileFor(model)
        if (!modelFile.isFile) throw ModelNotInstalledException(model)
        val threads = minOf(DEFAULT_THREADS, Runtime.getRuntime().availableProcessors()).coerceAtLeast(1)
        val opts = buildSessionOptions(threads)
        val loadedSession =
            try {
                env.createSession(modelFile.absolutePath, opts)
            } finally {
                opts.close()
            }
        session = loadedSession
        inputName = loadedSession.inputNames.firstOrNull() ?: DEFAULT_INPUT_NAME
        currentModel = model
        lastLoadMs = (System.nanoTime() - t0) / NANOS_PER_MS
        return lastLoadMs
    }

    private fun buildSessionOptions(threads: Int): OrtSession.SessionOptions =
        OrtSession.SessionOptions().apply {
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            setIntraOpNumThreads(threads)
            setInterOpNumThreads(1)
            runCatching { addXnnpack(mapOf("intra_op_num_threads" to threads.toString())) }
        }

    private fun ensureReusableInputs(): Pair<FloatBuffer, Map<String, OnnxTensor>> {
        val existingBuf = directFloatBuffer
        val existingInputs = reusableInputs
        if (existingBuf != null && existingInputs != null) {
            return existingBuf to existingInputs
        }
        reusableTensor?.close()
        val floatBuf =
            ByteBuffer
                .allocateDirect(INPUT_ELEMENTS * FLOAT_BYTES)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
        val shape =
            longArrayOf(
                1L,
                CamRenderer.CHANNELS.toLong(),
                CamRenderer.INPUT_SIZE.toLong(),
                CamRenderer.INPUT_SIZE.toLong(),
            )
        val tensor = OnnxTensor.createTensor(env, floatBuf, shape)
        val inputs = mapOf(inputName to tensor)
        directFloatBuffer = floatBuf
        reusableTensor = tensor
        reusableInputs = inputs
        return floatBuf to inputs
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
                tracer.trace("model_load") { ensureModelLoaded(model) }
            }
        val activeSession = checkNotNull(session)

        val prepStart = System.nanoTime()
        val (roiBitmap, inputs) =
            tracer.trace("image_preprocessing") {
                val roi = CamRenderer.resizeTo224(sourceBitmap)
                roi.getPixels(
                    pixelBuffer,
                    0,
                    CamRenderer.INPUT_SIZE,
                    0,
                    0,
                    CamRenderer.INPUT_SIZE,
                    CamRenderer.INPUT_SIZE,
                )
                val (floatBuf, reusable) = ensureReusableInputs()
                CamRenderer.fillNchwBuffer(pixelBuffer, floatBuf)
                roi to reusable
            }
        val preprocessMs = (System.nanoTime() - prepStart) / NANOS_PER_MS

        val infStart = System.nanoTime()
        val (logit, cam7x7) = tracer.trace("onnx_inference") { runInferenceSession(activeSession, inputs) }
        val inferenceMs = (System.nanoTime() - infStart) / NANOS_PER_MS

        val camStart = System.nanoTime()
        val overlay = tracer.trace("gradcam_render") { CamRenderer.createOverlayBitmap(roiBitmap, cam7x7, overlayAlpha) }
        val camRenderMs = (System.nanoTime() - camStart) / NANOS_PER_MS

        val pMalignant = CamRenderer.sigmoid(logit)
        val label = if (pMalignant >= 0.5f) "Malignant" else "Benign"
        val totalMs = (System.nanoTime() - totalStart) / NANOS_PER_MS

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
        inputs: Map<String, OnnxTensor>,
    ): Pair<Float, FloatArray> {
        val cam7x7 = FloatArray(CamRenderer.CAM_SIZE * CamRenderer.CAM_SIZE)
        activeSession.run(inputs).use { outputs ->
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
        roiBitmap.getPixels(
            pixelBuffer,
            0,
            CamRenderer.INPUT_SIZE,
            0,
            0,
            CamRenderer.INPUT_SIZE,
            CamRenderer.INPUT_SIZE,
        )
        if (roiBitmap !== sourceBitmap) {
            roiBitmap.recycle()
        }
        val (floatBuf, inputs) = ensureReusableInputs()
        CamRenderer.fillNchwBuffer(pixelBuffer, floatBuf)

        repeat(warmupRuns) {
            activeSession.run(inputs).close()
        }
        val timings = DoubleArray(runs)
        for (i in 0 until runs) {
            val t0 = System.nanoTime()
            activeSession.run(inputs).close()
            timings[i] = (System.nanoTime() - t0) / NANOS_PER_MS
        }
        val mean = timings.average()
        val (median, p95) = benchmarkPercentiles(timings.toList())
        val min = timings.minOrNull()!!
        val envInfo = collectEnvironmentInfo()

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
            socModel = envInfo.socModel,
            totalRamMb = envInfo.totalRamMb,
            isEmulator = envInfo.isEmulator,
        )
    }

    private data class DeviceEnvInfo(
        val socModel: String,
        val totalRamMb: Long,
        val isEmulator: Boolean,
    )

    private fun collectEnvironmentInfo(): DeviceEnvInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else "unknown"
        val isEmulator =
            Build.FINGERPRINT.startsWith("generic") ||
                Build.FINGERPRINT.startsWith("unknown") ||
                Build.MODEL.contains("google_sdk") ||
                Build.MODEL.contains("Emulator") ||
                Build.MODEL.contains("Android SDK built for x86") ||
                Build.HARDWARE.contains("goldfish") ||
                Build.HARDWARE.contains("ranchu") ||
                Build.PRODUCT.contains("sdk")
        return DeviceEnvInfo(
            socModel = soc,
            totalRamMb = memInfo.totalMem / BYTES_PER_MB,
            isEmulator = isEmulator,
        )
    }

    private fun closeSessionAndBuffers() {
        reusableTensor?.close()
        reusableTensor = null
        reusableInputs = null
        directFloatBuffer = null
        session?.close()
        session = null
        currentModel = null
    }

    override fun close() {
        closeSessionAndBuffers()
        env.close()
    }

    private companion object {
        const val DEFAULT_INPUT_NAME = "input"
        const val DEFAULT_THREADS = 4
        const val FLOAT_BYTES = 4
        const val INPUT_ELEMENTS = CamRenderer.CHANNELS * CamRenderer.INPUT_SIZE * CamRenderer.INPUT_SIZE
        const val NANOS_PER_MS = 1_000_000.0
        const val BYTES_PER_MB = 1024L * 1024L
    }
}
