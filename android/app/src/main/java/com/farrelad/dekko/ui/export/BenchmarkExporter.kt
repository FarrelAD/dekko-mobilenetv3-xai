package com.farrelad.dekko.ui.export

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.farrelad.dekko.ml.BenchmarkSummary
import java.io.IOException

/**
 * Writes structured JSON reports and rendered PNG summary cards to user-chosen SAF URIs.
 */
object BenchmarkExporter {
    fun defaultJsonFilename(summary: BenchmarkSummary): String = "dekko_benchmark_${summary.model.id}.json"

    fun defaultImageFilename(summary: BenchmarkSummary): String = "dekko_benchmark_${summary.model.id}.png"

    fun exportJson(
        context: Context,
        destinationUri: Uri,
        summary: BenchmarkSummary,
    ): Result<Unit> =
        runCatching {
            val stream =
                context.contentResolver.openOutputStream(destinationUri)
                    ?: throw IOException("Unable to open destination for JSON export")
            stream.use { out ->
                out.write(summary.toJson().toByteArray(Charsets.UTF_8))
            }
        }

    fun exportPng(
        context: Context,
        destinationUri: Uri,
        summary: BenchmarkSummary,
    ): Result<Unit> =
        runCatching {
            val bitmap = BenchmarkCardRenderer.render(summary)
            try {
                val stream =
                    context.contentResolver.openOutputStream(destinationUri)
                        ?: throw IOException("Unable to open destination for PNG export")
                stream.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw IOException("Failed to encode benchmark PNG image")
                    }
                }
            } finally {
                bitmap.recycle()
            }
        }
}
