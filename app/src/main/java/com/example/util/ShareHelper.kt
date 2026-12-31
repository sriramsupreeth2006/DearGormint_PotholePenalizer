package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.R
import com.example.model.RideSummary
import com.example.model.formatDuration
import com.example.model.formatInr
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ShareHelper {
    private fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun sharePdf(context: Context, pdfFile: File, summary: RideSummary) {
        val uri = uriForFile(context, pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Road Tax Reimbursement Claim — ${summary.reportId}")
            putExtra(Intent.EXTRA_TEXT, buildSummaryText(summary))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.summary_share_sheet_title)),
        )
    }

    fun shareCsv(context: Context, csvFile: File, summary: RideSummary) {
        val uri = uriForFile(context, csvFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Dear Gormint Telemetry CSV — ${summary.reportId}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Export Ride Telemetry CSV"),
        )
    }

    /**
     * Opens a user-reviewed email draft with the PDF invoice attached.
     * Never sends anything automatically.
     */
    fun draftEmailWithPdf(
        context: Context,
        pdfFile: File,
        summary: RideSummary,
        recipientEmail: String,
        ccEmailsRaw: String,
    ): Boolean {
        val uri = uriForFile(context, pdfFile)
        val ccList = ccEmailsRaw
            .split(",", ";", " ")
            .map { it.trim() }
            .filter { it.contains("@") }
            .toTypedArray()

        val emailSelector = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            selector = emailSelector
            if (recipientEmail.isNotBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail.trim()))
            }
            if (ccList.isNotEmpty()) {
                putExtra(Intent.EXTRA_CC, ccList)
            }
            putExtra(Intent.EXTRA_SUBJECT, "Road Tax Reimbursement Claim — ${summary.reportId}")
            putExtra(Intent.EXTRA_TEXT, buildSummaryText(summary))
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        return runCatching {
            context.startActivity(Intent.createChooser(sendIntent, context.getString(R.string.summary_draft_email)))
            true
        }.getOrElse {
            false
        }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun buildSummaryText(summary: RideSummary): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(summary.startedAtMs))
        return buildString {
            appendLine("Dear Gormint,")
            appendLine()
            appendLine("Please find attached my self-assessed Road Tax Reimbursement Claim (satirical civic telemetry report).")
            appendLine()
            appendLine("Claim ID: ${summary.reportId}")
            appendLine("Date: $dateStr")
            appendLine("Distance: ${String.format(Locale.US, "%.2f km", summary.distanceKm)}")
            appendLine("Duration: ${formatDuration(summary.durationMs)}")
            appendLine("Potholes: ${summary.minorCount} Minor, ${summary.majorCount} Major, ${summary.severeCount} Severe")
            appendLine("Speed Breakers Filtered: ${summary.speedBreakerCount} (₹0)")
            appendLine("Total Claim: ${formatInr(summary.totalBillInr)}")
            appendLine()
            appendLine("Generated offline by Dear Gormint.")
        }
    }
}
