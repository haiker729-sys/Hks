package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.core.utils.CurrencyFormatter
import com.example.core.utils.IstDateUtils
import com.example.data.model.FinanceTransaction
import com.example.data.model.MonthlyBudget
import com.example.data.model.ReportSummary
import com.example.data.model.SavingsGoal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Date

object ReportExportService {
    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    suspend fun exportReportCsv(
        context: Context,
        summary: ReportSummary,
        currencyCode: String
    ): File = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        sb.appendLine("ID,Type,Category,Amount ($currencyCode),Payment Method,IST Date,Notes")
        for (tx in summary.filteredTransactions) {
            val typeStr = if (tx.isIncome) "Income" else "Expense"
            val method = tx.paymentMethod ?: "-"
            val dateStr = IstDateUtils.formatDateTime(tx.displayDate)
            sb.appendLine(
                listOf(
                    csvEscape(tx.id),
                    csvEscape(typeStr),
                    csvEscape(tx.category),
                    String.format("%.2f", tx.amount),
                    csvEscape(method),
                    csvEscape(dateStr),
                    csvEscape(tx.notes)
                ).joinToString(",")
            )
        }
        val file = File(
            exportDir(context),
            "paisa_manager_${summary.period.name.lowercase()}_report_${System.currentTimeMillis()}.csv"
        )
        file.writeText(sb.toString(), Charsets.UTF_8)
        withContext(Dispatchers.Main) {
            shareFile(context, file, "text/csv", "Paisa Manager CSV Report")
        }
        file
    }

    suspend fun exportReportPdf(
        context: Context,
        summary: ReportSummary,
        currencyCode: String
    ): File = withContext(Dispatchers.IO) {
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = 48f

        val titlePaint = Paint().apply {
            color = Color.parseColor("#111827")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#5B21B6")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1F2937")
            textSize = 10.5f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#6B7280")
            textSize = 9.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E5E7EB")
            strokeWidth = 1f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 40f) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 44f
            }
        }

        canvas.drawText(
            "Paisa Manager - ${summary.period.name} REPORT",
            40f,
            y,
            titlePaint
        )
        canvas.drawText(IstDateUtils.formatDate(Date()), 460f, y, mutedPaint)
        y += 14f
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 24f

        fun fmt(v: Double) = CurrencyFormatter.format(v, currencyCode = currencyCode)

        canvas.drawText("Summary", 40f, y, headingPaint)
        y += 18f
        canvas.drawText("Total Income: ${fmt(summary.totalIncome)}", 40f, y, bodyPaint)
        canvas.drawText("Total Expense: ${fmt(summary.totalExpense)}", 300f, y, bodyPaint)
        y += 16f
        canvas.drawText("Net Savings: ${fmt(summary.netSavings)}", 40f, y, bodyPaint)
        canvas.drawText(
            "Savings Rate: ${String.format("%.1f%%", summary.savingsRatePercent)}",
            300f,
            y,
            bodyPaint
        )
        y += 24f
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 22f

        canvas.drawText("Category-wise Expenses", 40f, y, headingPaint)
        y += 18f
        if (summary.expenseByCategory.isEmpty()) {
            canvas.drawText("No expenses recorded in this period.", 40f, y, mutedPaint)
            y += 18f
        } else {
            for ((cat, amt) in summary.expenseByCategory.entries.sortedByDescending { it.value }) {
                ensureSpace(18f)
                canvas.drawText(cat, 48f, y, bodyPaint)
                canvas.drawText(fmt(amt), 420f, y, bodyPaint)
                y += 16f
            }
        }

        y += 14f
        ensureSpace(36f)
        canvas.drawText(
            "Transactions (${summary.filteredTransactions.size})",
            40f,
            y,
            headingPaint
        )
        y += 18f

        for (tx in summary.filteredTransactions.take(100)) {
            ensureSpace(20f)
            val sign = if (tx.isIncome) "+" else "-"
            val line = "${IstDateUtils.formatDate(tx.displayDate)}  |  ${tx.category}  |  $sign${fmt(tx.amount)}"
            canvas.drawText(line, 40f, y, bodyPaint)
            if (tx.notes.isNotBlank()) {
                y += 13f
                ensureSpace(15f)
                canvas.drawText("   ${tx.notes.take(75)}", 40f, y, mutedPaint)
            }
            y += 16f
        }

        document.finishPage(page)

        val file = File(
            exportDir(context),
            "paisa_manager_${summary.period.name.lowercase()}_report_${System.currentTimeMillis()}.pdf"
        )
        FileOutputStream(file).use { out -> document.writeTo(out) }
        document.close()

        withContext(Dispatchers.Main) {
            shareFile(context, file, "application/pdf", "Paisa Manager PDF Report")
        }
        file
    }

    suspend fun exportAllData(
        context: Context,
        format: String,
        transactions: List<FinanceTransaction>,
        budget: MonthlyBudget?,
        goals: List<SavingsGoal>
    ): File = withContext(Dispatchers.IO) {
        val ext = if (format == "csv") "csv" else "json"
        val file = File(
            exportDir(context),
            "paisa_manager_backup_${System.currentTimeMillis()}.$ext"
        )
        if (ext == "csv") {
            val sb = StringBuilder()
            sb.appendLine("Section,ID,Title/Category,Type/Status,Amount,Target,Date,Notes")
            for (tx in transactions) {
                sb.appendLine(
                    listOf(
                        "Transaction",
                        csvEscape(tx.id),
                        csvEscape(tx.category),
                        csvEscape(tx.type),
                        String.format("%.2f", tx.amount),
                        "",
                        csvEscape(IstDateUtils.formatDateTime(tx.displayDate)),
                        csvEscape(tx.notes)
                    ).joinToString(",")
                )
            }
            for (g in goals) {
                sb.appendLine(
                    listOf(
                        "SavingsGoal",
                        csvEscape(g.id),
                        csvEscape(g.title),
                        if (g.completed) "Completed" else "Active",
                        String.format("%.2f", g.savedAmount),
                        String.format("%.2f", g.targetAmount),
                        csvEscape(IstDateUtils.formatDate(g.targetDateValue)),
                        ""
                    ).joinToString(",")
                )
            }
            file.writeText(sb.toString(), Charsets.UTF_8)
            withContext(Dispatchers.Main) {
                shareFile(context, file, "text/csv", "Paisa Manager Data Backup (CSV)")
            }
        } else {
            val root = JSONObject().apply {
                put("exportedAtIst", IstDateUtils.formatDateTime(Date()))
                put("transactions", JSONArray().apply {
                    for (tx in transactions) {
                        put(JSONObject().apply {
                            put("id", tx.id)
                            put("type", tx.type)
                            put("category", tx.category)
                            put("amount", tx.amount)
                            put("notes", tx.notes)
                            put("paymentMethod", tx.paymentMethod)
                            put("monthKey", tx.monthKey)
                            put("dayKey", tx.dayKey)
                        })
                    }
                })
                if (budget != null) {
                    put("currentBudget", JSONObject().apply {
                        put("monthKey", budget.monthKey)
                        put("monthlyLimit", budget.monthlyLimit)
                        put("categoryLimits", JSONObject(budget.categoryLimits))
                    })
                }
                put("savingsGoals", JSONArray().apply {
                    for (g in goals) {
                        put(JSONObject().apply {
                            put("id", g.id)
                            put("title", g.title)
                            put("targetAmount", g.targetAmount)
                            put("savedAmount", g.savedAmount)
                            put("completed", g.completed)
                        })
                    }
                })
            }
            file.writeText(root.toString(2), Charsets.UTF_8)
            withContext(Dispatchers.Main) {
                shareFile(context, file, "application/json", "Paisa Manager Data Backup (JSON)")
            }
        }
        file
    }

    private fun csvEscape(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
