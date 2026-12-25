package com.farrelad.dekko.ui.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.farrelad.dekko.ml.BenchmarkSummary
import java.util.Locale

/**
 * Renders a shareable summary card PNG for a [BenchmarkSummary].
 */
object BenchmarkCardRenderer {
    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 760
    private const val PADDING = 48f
    private const val CORNER_RADIUS = 32f

    fun render(summary: BenchmarkSummary): Bitmap {
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackgroundCard(canvas)

        val x = PADDING + 48f
        var y = drawHeader(canvas, summary, x, PADDING + 72f)
        drawStatRow(
            canvas = canvas,
            startX = x,
            topY = y,
            leftLabel = "Mean Latency",
            leftValue = String.format(Locale.US, "%.2f ms", summary.meanMs),
            rightLabel = "Est. Throughput",
            rightValue = String.format(Locale.US, "%.1f runs/s", summary.fps),
        )
        y += 156f
        drawStatRow(
            canvas = canvas,
            startX = x,
            topY = y,
            leftLabel = "P95 Latency",
            leftValue = String.format(Locale.US, "%.2f ms", summary.p95Ms),
            rightLabel = "Median / Min",
            rightValue = String.format(Locale.US, "%.2f / %.2f ms", summary.medianMs, summary.minMs),
        )
        y += 168f

        val footerPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6B7280")
                textSize = 22f
            }
        canvas.drawText(
            "Runs: ${summary.runs} (warmup ${summary.warmupRuns}) · App v${summary.appVersion} · ${summary.timestampUtc}",
            x,
            y,
            footerPaint,
        )

        return bitmap
    }

    private fun drawBackgroundCard(canvas: Canvas) {
        canvas.drawColor(Color.parseColor("#F4F7FB"))
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val cardRect = RectF(PADDING, PADDING, CARD_WIDTH - PADDING, CARD_HEIGHT - PADDING)
        canvas.drawRoundRect(cardRect, CORNER_RADIUS, CORNER_RADIUS, cardPaint)

        val borderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DCE6F2")
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
        canvas.drawRoundRect(cardRect, CORNER_RADIUS, CORNER_RADIUS, borderPaint)
    }

    private fun drawHeader(
        canvas: Canvas,
        summary: BenchmarkSummary,
        x: Float,
        startY: Float,
    ): Float {
        val titlePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 42f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        val subtitlePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4B5563")
                textSize = 26f
            }
        val accentPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2563EB")
                textSize = 28f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

        var y = startY
        canvas.drawText("Dekko On-Device Benchmark", x, y, titlePaint)
        y += 42f
        canvas.drawText("${summary.model.displayName} (${summary.model.fileName})", x, y, accentPaint)
        y += 38f
        canvas.drawText(
            "${summary.deviceName} · ${summary.androidVersion} · ${summary.abi} (${summary.cpuCores} cores)",
            x,
            y,
            subtitlePaint,
        )
        return y + 48f
    }

    private fun drawStatRow(
        canvas: Canvas,
        startX: Float,
        topY: Float,
        leftLabel: String,
        leftValue: String,
        rightLabel: String,
        rightValue: String,
    ) {
        val tileWidth = (CARD_WIDTH - (PADDING + 48f) * 2 - 24f) / 2f
        val tileHeight = 132f
        drawStatTile(canvas, startX, topY, tileWidth, tileHeight, leftLabel, leftValue)
        drawStatTile(canvas, startX + tileWidth + 24f, topY, tileWidth, tileHeight, rightLabel, rightValue)
    }

    private fun drawStatTile(
        canvas: Canvas,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        label: String,
        value: String,
    ) {
        val tilePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#EFF6FF")
            }
        canvas.drawRoundRect(RectF(x, y, x + width, y + height), 22f, 22f, tilePaint)

        val labelPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4B5563")
                textSize = 24f
            }
        val valuePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E3A8A")
                textSize = 38f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        canvas.drawText(label, x + 28f, y + 46f, labelPaint)
        canvas.drawText(value, x + 28f, y + 100f, valuePaint)
    }
}
