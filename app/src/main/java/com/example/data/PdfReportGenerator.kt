package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.ClubMeeting
import com.example.data.model.ClubMember
import com.example.data.model.FinancialTransaction
import com.example.data.model.MemberStatus
import com.example.data.model.TransactionType
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ReportType(val title: String, val subtitle: String) {
    MEMBERSHIP("Membership Directory Report", "Complete list of registered KRRS members"),
    ACTIVE_INACTIVE("Active & Inactive Members Report", "Membership status breakdown"),
    FINANCIAL_SUMMARY("Financial Ledger Report", "Income, expenses, membership fees & balance"),
    INCOME_EXPENSE("Income & Expense Analysis", "Categorized cash flow breakdown"),
    MEETINGS("Meeting Schedule & Minutes Report", "Meetings, venues, and recorded statuses"),
    ATTENDANCE("Meeting Attendance Report", "Turnout counts and attendance percentages")
}

object PdfReportGenerator {

    fun generateReportPdf(
        context: Context,
        reportType: ReportType,
        members: List<ClubMember>,
        transactions: List<FinancialTransaction>,
        meetings: List<ClubMeeting>,
        attendance: List<AttendanceRecord>,
        periodFilter: String = "All Time"
    ): Result<File> = runCatching {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(reportsDir, "KRRS_${reportType.name.lowercase()}_$stamp.pdf")

        val pdf = PdfDocument()
        val pageWidth = 595 // A4 at 72 dpi
        val pageHeight = 842
        val margin = 40f
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 0f

        val headerBgPaint = Paint().apply { color = Color.parseColor("#0B2857") }
        val accentPaint = Paint().apply { color = Color.parseColor("#20C5C0") }
        val headerTitlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headerSubPaint = Paint().apply {
            color = Color.parseColor("#D5E3F8")
            textSize = 10.5f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0B2857")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#172B4D")
            textSize = 10.5f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#5E6C84")
            textSize = 9.5f
            isAntiAlias = true
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#E4E7EC")
            strokeWidth = 1f
        }

        fun drawHeader() {
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 86f, headerBgPaint)
            canvas.drawRect(0f, 82f, pageWidth.toFloat(), 86f, accentPaint)
            canvas.drawText("KELAB RONDA RODA SELANGOR (KRRS)", margin, 34f, headerTitlePaint)
            canvas.drawText("${reportType.title}  •  Period: $periodFilter", margin, 54f, headerSubPaint)
            val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
            canvas.drawText("Generated: $generatedAt  •  Page $pageNum", margin, 70f, headerSubPaint)
            y = 112f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 40f) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                drawHeader()
            }
        }

        fun drawLineItem(primary: String, secondary: String? = null) {
            ensureSpace(if (secondary != null) 34f else 20f)
            canvas.drawText(primary.take(86), margin, y, bodyPaint)
            y += 14f
            if (!secondary.isNullOrBlank()) {
                canvas.drawText(secondary.take(94), margin + 10f, y, mutedPaint)
                y += 14f
            }
            canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
            y += 10f
        }

        drawHeader()

        when (reportType) {
            ReportType.MEMBERSHIP, ReportType.ACTIVE_INACTIVE -> {
                val activeCount = members.count { it.memberStatus == MemberStatus.ACTIVE }
                val inactiveCount = members.size - activeCount
                canvas.drawText(
                    "Summary: Total ${members.size}  |  Active: $activeCount  |  Inactive: $inactiveCount",
                    margin, y, sectionPaint
                )
                y += 24f
                val ordered = if (reportType == ReportType.ACTIVE_INACTIVE) {
                    members.sortedBy { it.status }
                } else members
                ordered.forEachIndexed { idx, m ->
                    drawLineItem(
                        "${idx + 1}. ${m.membershipNumber} — ${m.fullName} [${m.memberStatus.label}]",
                        "Position: ${m.position}  •  Phone: ${m.phoneNumber}  •  Joined: ${m.membershipDate}"
                    )
                }
            }

            ReportType.FINANCIAL_SUMMARY, ReportType.INCOME_EXPENSE -> {
                val income = transactions
                    .filter { it.typeEnum == TransactionType.INCOME || it.typeEnum == TransactionType.MEMBERSHIP_FEE }
                    .sumOf { it.amount }
                val fees = transactions
                    .filter { it.typeEnum == TransactionType.MEMBERSHIP_FEE }
                    .sumOf { it.amount }
                val expense = transactions
                    .filter { it.typeEnum == TransactionType.EXPENSE }
                    .sumOf { it.amount }
                val balance = income - expense

                canvas.drawText(
                    "Total Inflow: RM ${"%.2f".format(income)} (Fees: RM ${"%.2f".format(fees)})",
                    margin, y, sectionPaint
                )
                y += 18f
                canvas.drawText(
                    "Total Expenses: RM ${"%.2f".format(expense)}   |   Net Balance: RM ${"%.2f".format(balance)}",
                    margin, y, sectionPaint
                )
                y += 26f
                transactions.forEachIndexed { idx, t ->
                    val sign = if (t.typeEnum == TransactionType.EXPENSE) "-" else "+"
                    drawLineItem(
                        "${idx + 1}. [${t.transactionDate}] ${t.transactionCode} • ${t.typeEnum.label}: ${sign}RM ${"%.2f".format(t.amount)}",
                        "${t.description}  •  ${t.paymentEnum.label}  •  By: ${t.recordedByName}"
                    )
                }
            }

            ReportType.MEETINGS -> {
                canvas.drawText("Total Meetings Recorded: ${meetings.size}", margin, y, sectionPaint)
                y += 24f
                meetings.forEachIndexed { idx, m ->
                    drawLineItem(
                        "${idx + 1}. ${m.meetingCode} — ${m.title} [${m.statusEnum.label}]",
                        "Date: ${m.meetingDate} ${m.meetingTime}  •  Venue: ${m.venue}"
                    )
                }
            }

            ReportType.ATTENDANCE -> {
                val total = attendance.size
                val present = attendance.count { it.statusEnum == AttendanceStatus.PRESENT }
                val pct = if (total > 0) (present * 100.0 / total) else 0.0
                canvas.drawText(
                    "Attendance Records: $total  |  Present: $present (${"%.1f".format(pct)}%)",
                    margin, y, sectionPaint
                )
                y += 24f
                attendance.forEachIndexed { idx, a ->
                    drawLineItem(
                        "${idx + 1}. ${a.meetingDate} • ${a.meetingTitle}",
                        "${a.membershipNumber} ${a.memberName} — Status: ${a.statusEnum.label} (Marked by ${a.markedByName})"
                    )
                }
            }
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()
        file
    }

    fun sharePdfFile(context: Context, file: File, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "KRRS Report - $title")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share KRRS PDF Report"))
    }
}
