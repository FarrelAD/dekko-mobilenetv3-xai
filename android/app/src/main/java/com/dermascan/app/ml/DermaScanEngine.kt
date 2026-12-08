package com.dermascan.app.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import java.nio.FloatBuffer
import kotlin.math.roundToInt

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
) {
    fun toJson(): String {
        return """
            {
              "device": "$deviceName",
              "android_version": "$androidVersion",
              "abi": "$abi",
              "cpu_cores": $cpuCores,
              "model": "${model.id}",
              "onnx_size_mb": ${model.sizeMb},
              "runs": $runs,
              "mean_inference_ms": ${(meanMs * 100.0).roundToInt() / 100.0},
              "median_inference_ms": ${(medianMs * 100.0).roundToInt() / 100.0},
              "min_inference_ms": ${(minMs * 100.0).roundToInt() / 100.0},
              "p95_inference_ms": ${(p95Ms * 100.0).roundToInt() / 100.0},
              "fps": ${(fps * 10.0).roundToInt() / 10.0}
            }
            """.trimIndent()
    }
}

class DermaScanEngine(private val context: Context) : AutoCloseable {
    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()
    private var currentModel: DermaModel? = null
    private var session: OrtSession? = null
    private var lastLoadMs: Double = 0.0

    @Synchronized
    fun ensureModelLoaded(model: DermaModel): Double {
        if (currentModel == model && session != null) {
            return 0.0
        }
        session?.close()
        session = null

        val t0 = System.nanoTime()
        val modelBytes = context.assets.open(model.assetPath).use { it.readBytes() }
        val opts =
            OrtSession.SessionOptions().apply {
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                setIntraOpNumThreads(minOf(4, Runtime.getRuntime().availableProcessors()))
            }
        session = env.createSession(modelBytes, opts)
        currentModel = model
        lastLoadMs = (System.nanoTime() - t0) / 1_000_000.0
        return lastLoadMs
    }

    @Synchronized
    fun analyze(
        sourceBitmap: Bitmap,
        model: DermaModel,
        overlayAlpha: Float = 0.45f,
    ): InferenceResult {
        val totalStart = System.nanoTime()
        val loadMs = ensureModelLoaded(model)
        val activeSession = checkNotNull(session)

        val prepStart = System.nanoTime()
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
        val preprocessMs = (System.nanoTime() - prepStart) / 1_000_000.0

        val infStart = System.nanoTime()
        val (logit, cam7x7) = runInferenceSession(activeSession, inputTensor)
        val inferenceMs = (System.nanoTime() - infStart) / 1_000_000.0

        val camStart = System.nanoTime()
        val overlay = CamRenderer.createOverlayBitmap(roiBitmap, cam7x7, overlayAlpha)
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
            timings.sort()
            val mean = timings.average()
            val median = timings[runs / 2]
            val min = timings.first()
            val p95Idx = ((runs - 1) * 0.95).toInt().coerceIn(0, runs - 1)
            val p95 = timings[p95Idx]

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
            )
        }
    }

    override fun close() {
        session?.close()
        session = null
        env.close()
    }
}
