package com.example.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.model.EventLabel
import com.example.model.RideSummary
import com.example.model.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates an A4 satirical "Road Tax Reimbursement Claim" PDF invoice offline using Android PdfDocument.
 */
class InvoicePdfGenerator(
    private val context: Context,
) {
    suspend fun generateInvoice(summary: RideSummary): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val invoiceDir = File(context.cacheDir, "invoices").apply { mkdirs() }
            val safeName = summary.reportId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val outputFile = File(invoiceDir, "DearGormint_$safeName.pdf")

            val document = PdfDocument()
            try {
                drawDocument(document, summary)
                FileOutputStream(outputFile).use { fos ->
                    document.writeTo(fos)
                }
            } finally {
                document.close()
            }
            outputFile
        }
    }

    private fun drawDocument(document: PdfDocument, summary: RideSummary) {
        val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

        val indigo = Color.rgb(30, 58, 95)
        val amber = Color.rgb(217, 107, 0)
        val ink = Color.rgb(22, 24, 29)
        val muted = Color.rgb(88, 96, 110)
        val hairline = Color.rgb(213, 206, 190)
        val tint = Color.rgb(245, 242, 235)
        val crimson = Color.rgb(196, 30, 34)
        val green = Color.rgb(21, 128, 61)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 231, 245)
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = indigo
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            color = hairline
        }

        val pageWidth = 595
        val pageHeight = 842
        val margin = 38f
        val contentWidth = pageWidth - margin * 2

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas

        // Header Banner
        fillPaint.color = indigo
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 102f, fillPaint)
        fillPaint.color = amber
        canvas.drawRect(0f, 102f, pageWidth.toFloat(), 108f, fillPaint)

        canvas.drawText("ROAD TAX REIMBURSEMENT CLAIM", margin, 48f, titlePaint)
        canvas.drawText(
            "Dear Gormint • Citizen-Filed Pothole Audit & Suspension Depreciation Statement",
            margin,
            68f,
            subtitlePaint,
        )
        canvas.drawText("LOCAL OFFLINE TELEMETRY REPORT • ZERO SERVER STORAGE", margin, 85f, subtitlePaint)

        // Satirical Stamp Pill (top right)
        fillPaint.color = Color.rgb(196, 30, 34)
        canvas.save()
        canvas.rotate(-6f, pageWidth - 108f, 52f)
        val stampRect = RectF(pageWidth - 165f, 32f, pageWidth - 42f, 66f)
        val stampBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            color = Color.rgb(255, 210, 170)
        }
        canvas.drawRoundRect(stampRect, 4f, 4f, stampBorder)
        val stampText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 232, 205)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("SATIRICAL CLAIM", stampRect.centerX(), stampRect.centerY() - 2f, stampText)
        canvas.drawText("NOT LEGAL NOTICE", stampRect.centerX(), stampRect.centerY() + 10f, stampText)
        canvas.restore()

        var y = 132f

        // Metadata Box
        fillPaint.color = tint
        val metaRect = RectF(margin, y, margin + contentWidth, y + 66f)
        canvas.drawRoundRect(metaRect, 6f, 6f, fillPaint)
        canvas.drawRoundRect(metaRect, 6f, 6f, strokePaint)

        canvas.drawText("CLAIM ID", margin + 12f, y + 20f, mutedPaint)
        canvas.drawText(summary.reportId, margin + 12f, y + 34f, bodyBoldPaint)
        canvas.drawText("RIDE DATE & TIME", margin + 12f, y + 50f, mutedPaint)
        canvas.drawText(dateFormat.format(Date(summary.startedAtMs)), margin + 104f, y + 50f, bodyPaint)

        val col2 = margin + contentWidth * 0.56f
        canvas.drawText("DISTANCE", col2, y + 20f, mutedPaint)
        canvas.drawText(String.format(Locale.US, "%.2f km", summary.distanceKm), col2, y + 34f, bodyBoldPaint)
        canvas.drawText("DURATION", col2 + 100f, y + 20f, mutedPaint)
        canvas.drawText(formatDuration(summary.durationMs), col2 + 100f, y + 34f, bodyBoldPaint)
        canvas.drawText("PEAK ACCEL", col2, y + 50f, mutedPaint)
        canvas.drawText(String.format(Locale.US, "%.2f m/s²", summary.peakMagnitude), col2 + 64f, y + 50f, bodyPaint)

        y += 88f

        // Itemized Breakdown
        canvas.drawText("ITEMIZED REIMBURSEMENT SCHEDULE", margin, y, sectionPaint)
        y += 10f

        // Table Header
        fillPaint.color = indigo
        canvas.drawRect(margin, y, margin + contentWidth, y + 24f, fillPaint)
        val thPaint = Paint(bodyBoldPaint).apply { color = Color.WHITE; textSize = 9.5f }
        canvas.drawText("HAZARD CATEGORY", margin + 10f, y + 15f, thPaint)
        canvas.drawText("COUNT", margin + 250f, y + 15f, thPaint)
        canvas.drawText("UNIT RATE (INR)", margin + 320f, y + 15f, thPaint)
        canvas.drawText("SUBTOTAL (INR)", margin + 432f, y + 15f, thPaint)
        y += 24f

        data class BillRow(val name: String, val count: Int, val rate: String, val subtotal: String, val color: Int)
        val rows = listOf(
            BillRow("Minor Pothole / Rough Patch", summary.minorCount, "Rs. ${EventLabel.MINOR.rateInr}", "Rs. ${summary.minorSubtotalInr}", Color.rgb(181, 124, 0)),
            BillRow("Major Crater / Sharp Jolt", summary.majorCount, "Rs. ${EventLabel.MAJOR.rateInr}", "Rs. ${summary.majorSubtotalInr}", Color.rgb(209, 73, 0)),
            BillRow("Severe Spine-Breaker Pothole", summary.severeCount, "Rs. ${EventLabel.SEVERE.rateInr}", "Rs. ${summary.severeSubtotalInr}", crimson),
            BillRow("Speed Breakers (Filtered by Braking)", summary.speedBreakerCount, "Rs. 0", "Rs. 0", green),
        )

        rows.forEachIndexed { idx, row ->
            fillPaint.color = if (idx % 2 == 0) Color.WHITE else tint
            canvas.drawRect(margin, y, margin + contentWidth, y + 24f, fillPaint)
            canvas.drawLine(margin, y + 24f, margin + contentWidth, y + 24f, strokePaint)

            fillPaint.color = row.color
            canvas.drawCircle(margin + 13f, y + 12f, 3.2f, fillPaint)
            canvas.drawText(row.name, margin + 23f, y + 15f, bodyPaint)
            canvas.drawText(row.count.toString(), margin + 260f, y + 15f, monoPaint)
            canvas.drawText(row.rate, margin + 334f, y + 15f, monoPaint)
            canvas.drawText(row.subtotal, margin + 440f, y + 15f, bodyBoldPaint)
            y += 24f
        }

        // Grand Total Band
        y += 8f
        fillPaint.color = Color.rgb(255, 233, 207)
        val totalRect = RectF(margin, y, margin + contentWidth, y + 38f)
        canvas.drawRoundRect(totalRect, 6f, 6f, fillPaint)
        strokePaint.color = amber
        canvas.drawRoundRect(totalRect, 6f, 6f, strokePaint)
        strokePaint.color = hairline

        val grandLabel = Paint(sectionPaint).apply { color = Color.rgb(74, 34, 0); textSize = 11.5f }
        val grandValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(74, 34, 0)
            textSize = 17f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("GRAND TOTAL CLAIMABLE", margin + 14f, y + 23f, grandLabel)
        canvas.drawText(
            String.format(Locale.US, "Rs. %,d", summary.totalBillInr),
            margin + contentWidth - 14f,
            y + 25f,
            grandValue,
        )

        y += 58f

        // Recorded Pothole Coordinates Table
        val billableEvents = summary.events.filter { it.label.isBillable }
        canvas.drawText("RECORDED POTHOLE COORDINATES (${billableEvents.size} BILLABLE)", margin, y, sectionPaint)
        y += 10f

        fun drawCoordsHeader(atY: Float): Float {
            fillPaint.color = Color.rgb(44, 52, 66)
            canvas.drawRect(margin, atY, margin + contentWidth, atY + 20f, fillPaint)
            val ch = Paint(bodyBoldPaint).apply { color = Color.WHITE; textSize = 8f }
            canvas.drawText("#", margin + 6f, atY + 13f, ch)
            canvas.drawText("TIME", margin + 28f, atY + 13f, ch)
            canvas.drawText("SEVERITY", margin + 84f, atY + 13f, ch)
            canvas.drawText("LATITUDE", margin + 150f, atY + 13f, ch)
            canvas.drawText("LONGITUDE", margin + 240f, atY + 13f, ch)
            canvas.drawText("SPEED", margin + 335f, atY + 13f, ch)
            canvas.drawText("ACCEL (m/s²)", margin + 402f, atY + 13f, ch)
            canvas.drawText("RATE", margin + 476f, atY + 13f, ch)
            return atY + 20f
        }

        if (billableEvents.isEmpty()) {
            fillPaint.color = tint
            canvas.drawRect(margin, y, margin + contentWidth, y + 28f, fillPaint)
            canvas.drawText(
                "Zero billable potholes recorded on this ride. Enjoy the rare smooth asphalt!",
                margin + 12f,
                y + 18f,
                bodyPaint,
            )
            y += 40f
        } else {
            y = drawCoordsHeader(y)
            billableEvents.forEachIndexed { index, ev ->
                if (y > pageHeight - 62f) {
                    drawFooter(canvas, pageWidth, pageHeight, margin, pageNumber, summary.reportId, mutedPaint)
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = 44f
                    canvas.drawText("RECORDED POTHOLE COORDINATES (CONTINUED)", margin, y, sectionPaint)
                    y += 10f
                    y = drawCoordsHeader(y)
                }

                fillPaint.color = if (index % 2 == 0) Color.WHITE else tint
                canvas.drawRect(margin, y, margin + contentWidth, y + 18f, fillPaint)
                canvas.drawLine(margin, y + 18f, margin + contentWidth, y + 18f, strokePaint)

                canvas.drawText((index + 1).toString(), margin + 6f, y + 12f, monoPaint)
                canvas.drawText(timeFormat.format(Date(ev.timestampMs)), margin + 28f, y + 12f, monoPaint)
                canvas.drawText(ev.label.displayName.uppercase(Locale.US), margin + 84f, y + 12f, monoPaint)
                canvas.drawText(String.format(Locale.US, "%.6f", ev.lat), margin + 150f, y + 12f, monoPaint)
                canvas.drawText(String.format(Locale.US, "%.6f", ev.lng), margin + 240f, y + 12f, monoPaint)
                canvas.drawText(String.format(Locale.US, "%.1f km/h", ev.speedMps * 3.6f), margin + 335f, y + 12f, monoPaint)
                canvas.drawText(String.format(Locale.US, "%.2f", ev.magnitude), margin + 408f, y + 12f, monoPaint)
                canvas.drawText("Rs. ${ev.billInr}", margin + 476f, y + 12f, monoPaint)
                y += 18f
            }
        }

        // Bottom note
        if (y < pageHeight - 92f) {
            y += 18f
            canvas.drawText(
                "Note: This invoice is generated locally by Dear Gormint as civic satire and ride-quality awareness telemetry.",
                margin,
                y,
                mutedPaint,
            )
            y += 12f
            canvas.drawText(
                "Sensor samples logged: ${summary.sampleCount} | Speed breakers excluded via braking heuristic: ${summary.speedBreakerCount}",
                margin,
                y,
                mutedPaint,
            )
        }

        drawFooter(canvas, pageWidth, pageHeight, margin, pageNumber, summary.reportId, mutedPaint)
        document.finishPage(page)
    }

    private fun drawFooter(
        canvas: android.graphics.Canvas,
        pageWidth: Int,
        pageHeight: Int,
        margin: Float,
        pageNumber: Int,
        reportId: String,
        mutedPaint: Paint,
    ) {
        val linePaint = Paint().apply {
            color = Color.rgb(213, 206, 190)
            strokeWidth = 0.7f
        }
        canvas.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, linePaint)
        canvas.drawText("Dear Gormint • Claim $reportId", margin, pageHeight - 22f, mutedPaint)
        val rightPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Page $pageNumber", pageWidth - margin, pageHeight - 22f, rightPaint)
    }
}
