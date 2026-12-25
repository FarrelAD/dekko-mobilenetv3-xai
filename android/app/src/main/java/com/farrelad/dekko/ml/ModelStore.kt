package com.farrelad.dekko.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import android.content.Context
import android.net.Uri
import com.farrelad.dekko.telemetry.NoOpTelemetryTracker
import com.farrelad.dekko.telemetry.TelemetryTracker
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class ModelNotInstalledException(val model: DermaModel) : IllegalStateException("Model ${model.id} is not installed")

class ModelIntegrityException(message: String) : IOException(message)

class ModelValidationException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Manages ONNX models stored in app-private storage (`filesDir/models`) with
 * external `adb push` fallback (`getExternalFilesDir(null)/models`).
 * Models are not bundled in the APK; they are downloaded from the model release or imported by the user.
 */
class ModelStore(
    private val context: Context,
    private val telemetry: TelemetryTracker = NoOpTelemetryTracker,
) {
    private val internalDir: File get() = File(context.filesDir, MODELS_SUBDIR).also { it.mkdirs() }
    private val externalDir: File? get() = context.getExternalFilesDir(null)?.let { File(it, MODELS_SUBDIR) }

    fun fileFor(model: DermaModel): File = resolveModelFile(model) ?: File(internalDir, model.fileName)

    fun resolveModelFile(model: DermaModel): File? =
        listOfNotNull(internalDir, externalDir)
            .map { dir -> File(dir, model.fileName) }
            .firstOrNull { it.isFile && it.length() > 0L }

    fun isInstalled(model: DermaModel): Boolean = resolveModelFile(model) != null

    fun installedModels(): Set<DermaModel> = DermaModel.entries.filter(::isInstalled).toSet()

    fun remove(model: DermaModel): Boolean {
        var deleted = false
        for (dir in listOfNotNull(internalDir, externalDir)) {
            File(dir, model.fileName + PART_SUFFIX).delete()
            if (File(dir, model.fileName).delete()) deleted = true
        }
        return deleted
    }

    /** Blocking download. Call from an IO dispatcher. Verifies SHA-256 and installs atomically. */
    fun download(
        model: DermaModel,
        onProgress: (Float) -> Unit,
    ) {
        val url = requireNotNull(model.downloadUrl) { "${model.id} has no download URL" }
        val part = File(internalDir, model.fileName + PART_SUFFIX)
        part.delete()
        val connection = (URL(url).openConnection() as HttpURLConnection)
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.instanceFollowRedirects = true
            val digest = copyResponse(connection, part, (model.sizeMb * BYTES_PER_MB).toLong(), onProgress)
            if (digest != model.sha256) throw ModelIntegrityException("SHA-256 mismatch for ${model.fileName}")
            install(part, File(internalDir, model.fileName))
            telemetry.logModelDownload(context, model.id, success = true)
        } catch (e: IOException) {
            telemetry.recordNonFatal(context, "ModelDownload(${model.fileName})", e)
            telemetry.logModelDownload(context, model.id, success = false, error = e.message)
            throw e
        } finally {
            connection.disconnect()
            part.delete()
        }
    }

    /** Streams the HTTP body into [target] and returns its SHA-256 as hex. */
    private fun copyResponse(
        connection: HttpURLConnection,
        target: File,
        fallbackTotal: Long,
        onProgress: (Float) -> Unit,
    ): String {
        val code = connection.responseCode
        if (code != HttpURLConnection.HTTP_OK) {
            val message =
                when (code) {
                    HTTP_TOO_MANY_REQUESTS -> "Rate limit exceeded (HTTP 429)"
                    HttpURLConnection.HTTP_UNAUTHORIZED -> "Unauthorized (HTTP 401)"
                    HttpURLConnection.HTTP_FORBIDDEN -> "Forbidden (HTTP 403)"
                    else -> "HTTP $code"
                }
            throw IOException(message)
        }
        val total = connection.contentLengthLong.takeIf { it > 0 } ?: fallbackTotal
        val digest = MessageDigest.getInstance("SHA-256")
        connection.inputStream.use { input ->
            target.outputStream().use { output -> pump(input, output, digest, total, onProgress) }
        }
        return digest.digest().toHex()
    }

    private fun pump(
        input: java.io.InputStream,
        output: java.io.OutputStream,
        digest: MessageDigest,
        total: Long,
        onProgress: (Float) -> Unit,
    ) {
        val buffer = ByteArray(BUFFER_SIZE)
        var done = 0L
        var lastReported = -1f
        var read = input.read(buffer)
        while (read >= 0) {
            if (Thread.currentThread().isInterrupted) throw InterruptedException()
            output.write(buffer, 0, read)
            digest.update(buffer, 0, read)
            done += read
            if (total > 0L) {
                val progress = (done.toFloat() / total).coerceIn(0f, 1f)
                if (progress - lastReported >= PROGRESS_STEP) {
                    lastReported = progress
                    onProgress(progress)
                }
            }
            read = input.read(buffer)
        }
        onProgress(1f)
    }

    /** Blocking import of any user-provided .onnx. Validates the tensor contract before installing. */
    fun importFrom(uri: Uri) {
        val part = File(internalDir, DermaModel.CUSTOM.fileName + PART_SUFFIX)
        part.delete()
        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open file")
            input.use { src -> part.outputStream().use { dst -> src.copyTo(dst) } }
            validate(part)
            install(part, File(internalDir, DermaModel.CUSTOM.fileName))
        } finally {
            part.delete()
        }
    }

    private fun install(
        part: File,
        target: File,
    ) {
        if ((target.exists() && !target.delete()) || !part.renameTo(target)) {
            throw IOException("Could not install ${target.name}")
        }
    }

    private fun validate(file: File) {
        val env = OrtEnvironment.getEnvironment()
        val session =
            try {
                env.createSession(file.absolutePath)
            } catch (e: ai.onnxruntime.OrtException) {
                throw ModelValidationException("Not a valid ONNX model: ${e.message}", e)
            }
        session.use {
            checkContract(it)
            // Smoke test: one forward pass must succeed.
            val zeros = FloatArray(CamRenderer.CHANNELS * CamRenderer.INPUT_SIZE * CamRenderer.INPUT_SIZE)
            val tensorShape = longArrayOf(1, 3, CamRenderer.INPUT_SIZE.toLong(), CamRenderer.INPUT_SIZE.toLong())
            OnnxTensor.createTensor(env, java.nio.FloatBuffer.wrap(zeros), tensorShape).use { tensor ->
                it.run(mapOf("input" to tensor)).close()
            }
        }
    }

    private fun checkContract(session: ai.onnxruntime.OrtSession) {
        val shape = (session.inputInfo["input"]?.info as? ai.onnxruntime.TensorInfo)?.shape
        val sizeOk =
            shape != null && shape.size == INPUT_RANK &&
                shape[1] == CamRenderer.CHANNELS.toLong() &&
                shape[2] == CamRenderer.INPUT_SIZE.toLong() &&
                shape[3] == CamRenderer.INPUT_SIZE.toLong()
        val outputsOk = session.outputNames.size >= 2
        if (!sizeOk || !outputsOk) {
            throw ModelValidationException("Expected input 'input' [1,3,224,224] and outputs: logit + CAM map")
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private companion object {
        const val MODELS_SUBDIR = "models"
        const val PART_SUFFIX = ".part"
        const val TIMEOUT_MS = 20_000
        const val BUFFER_SIZE = 64 * 1024
        const val BYTES_PER_MB = 1024 * 1024
        const val INPUT_RANK = 4
        const val PROGRESS_STEP = 0.01f
        const val HTTP_TOO_MANY_REQUESTS = 429
    }
}
