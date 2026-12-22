package com.farrelad.dekko.telemetry

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.farrelad.dekko.ml.BenchmarkSummary
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

object BenchmarkUpload {
    private const val PREFS = "telemetry"
    private const val CONSENT = "benchmark_upload_enabled"
    private const val TAG = "benchmark_upload"
    private const val MAX_RECORDS = 100

    fun enabled(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(CONSENT, false)

    @Synchronized
    fun setEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(CONSENT, enabled).commit()
        val manager = WorkManager.getInstance(context)
        if (!enabled) {
            manager.cancelAllWorkByTag(TAG)
            runCatching { database.disableNetwork() }
        } else {
            schedulePending(context)
        }
    }

    fun schedulePending(context: Context) {
        if (enabled(context)) {
            queueDir(context).listFiles { file -> file.extension == "json" }
                ?.forEach { schedule(context, it.nameWithoutExtension) }
        }
    }

    @Synchronized
    @Suppress("ReturnCount") // Guard clauses keep consent and capacity checks explicit.
    fun enqueue(
        context: Context,
        summary: BenchmarkSummary,
    ): Boolean {
        if (!enabled(context)) return false
        val directory = queueDir(context)
        if ((directory.listFiles()?.size ?: 0) >= MAX_RECORDS) return false
        val id = UUID.randomUUID().toString()
        val temp = File(directory, "$id.tmp")
        val target = File(directory, "$id.json")
        temp.writeText(summary.toJson(), Charsets.UTF_8)
        check(temp.renameTo(target))
        schedule(context, id)
        return true
    }

    internal val database: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance("research").apply {
            firestoreSettings =
                FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                    .build()
        }
    }

    fun pendingCount(context: Context): Int = queueDir(context).listFiles { file -> file.extension == "json" }?.size ?: 0

    fun queueDir(context: Context): File = File(context.noBackupFilesDir, "benchmark_queue").apply { mkdirs() }

    private fun schedule(
        context: Context,
        id: String,
    ) {
        val request =
            OneTimeWorkRequestBuilder<BenchmarkUploadWorker>()
                .setInputData(workDataOf("record_id" to id))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .addTag(TAG).build()
        WorkManager.getInstance(context).enqueueUniqueWork("benchmark_$id", ExistingWorkPolicy.KEEP, request)
    }
}

class BenchmarkUploadWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    @Suppress("ReturnCount") // Each early exit prevents a disallowed or unnecessary upload.
    override fun doWork(): Result {
        val id = inputData.getString("record_id") ?: return Result.failure()
        if (!id.matches(Regex("[0-9a-f-]{36}"))) return Result.failure()
        if (!BenchmarkUpload.enabled(applicationContext)) return Result.success()
        val file = File(BenchmarkUpload.queueDir(applicationContext), "$id.json")
        if (!file.exists()) return Result.success()
        return try {
            val json = JSONObject(file.readText(Charsets.UTF_8))
            val auth = FirebaseAuth.getInstance()
            val user =
                auth.currentUser ?: Tasks.await(auth.signInAnonymously(), 30, TimeUnit.SECONDS).user
                    ?: return Result.retry()
            if (isStopped || !BenchmarkUpload.enabled(applicationContext)) return Result.success()
            val data = mutableMapOf<String, Any>()
            for (key in json.keys()) {
                val value = json.get(key)
                data[key] =
                    if (key == "samples_ms") {
                        val array = json.getJSONArray(key)
                        (0 until array.length()).map { array.getDouble(it) }
                    } else {
                        value
                    }
            }
            data["owner_uid"] = user.uid
            val database = BenchmarkUpload.database
            Tasks.await(database.enableNetwork(), 30, TimeUnit.SECONDS)
            if (isStopped || !BenchmarkUpload.enabled(applicationContext)) {
                database.disableNetwork()
                return Result.success()
            }
            val ref = database.collection("benchmarks").document(id)
            Tasks.await(ref.set(data), 30, TimeUnit.SECONDS)
            file.delete()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
