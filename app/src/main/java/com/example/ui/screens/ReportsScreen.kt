package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.l10n.AppStrings
import com.example.core.utils.CurrencyFormatter
import com.example.data.export.ReportExportService
import com.example.data.model.FinanceTransaction
import com.example.data.model.ReportCalculator
import com.example.data.model.ReportPeriod
import com.example.data.model.UiState
import com.example.ui.components.ExpenseDonutChart
import com.example.ui.components.IncomeExpenseBarChart
import com.example.ui.components.PaisaCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPaisaColors
import com.example.ui.theme.PaisaColors
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun ReportsScreen(
    transactionsState: UiState<List<FinanceTransaction>>,
    currencyCode: String,
    strings: AppStrings,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extended = LocalPaisaColors.current
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()

    var selectedPeriod by remember { mutableStateOf(ReportPeriod.MONTHLY) }
    var exporting by remember { mutableStateOf(false) }

    val summary = remember(transactions, selectedPeriod) {
        ReportCalculator.calculate(transactions, selectedPeriod)
    }
    val expenseSlices = remember(summary) {
        summary.expenseByCategory.entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reports_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.t("reports_analytics"),
                style = MaterialTheme.typography.headlineMedium
            )
        }

        item {
            val periods = listOf(
                ReportPeriod.DAILY to strings.t("daily"),
                ReportPeriod.WEEKLY to strings.t("weekly"),
                ReportPeriod.MONTHLY to strings.t("monthly"),
                ReportPeriod.YEARLY to strings.t("yearly")
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                periods.forEachIndexed { idx, (period, label) ->
                    SegmentedButton(
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = periods.size),
                        modifier = Modifier.testTag("report_period_${period.name.lowercase()}")
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        // Export Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    enabled = !exporting,
                    onClick = {
                        exporting = true
                        scope.launch {
                            try {
                                ReportExportService.exportReportPdf(context, summary, currencyCode)
                            } catch (e: Exception) {
                                onShowMessage(e.localizedMessage ?: "PDF export failed")
                            } finally {
                                exporting = false
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PaisaColors.PrimaryPurple,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.t("export_pdf"))
                }

                OutlinedButton(
                    enabled = !exporting,
                    onClick = {
                        exporting = true
                        scope.launch {
                            try {
                                ReportExportService.exportReportCsv(context, summary, currencyCode)
                            } catch (e: Exception) {
                                onShowMessage(e.localizedMessage ?: "CSV export failed")
                            } finally {
                                exporting = false
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_csv_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.t("export_csv"))
                }
            }
        }

        // Net Savings & Rate Summary Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ReportStatCard(
                    title = strings.t("total_income"),
                    value = CurrencyFormatter.formatCompact(summary.totalIncome, currencyCode),
                    valueColor = extended.income,
                    modifier = Modifier.weight(1f)
                )
                ReportStatCard(
                    title = strings.t("total_expenses"),
                    value = CurrencyFormatter.formatCompact(summary.totalExpense, currencyCode),
                    valueColor = extended.expense,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ReportStatCard(
                    title = "Net Savings",
                    value = CurrencyFormatter.formatCompact(summary.netSavings, currencyCode),
                    valueColor = if (summary.netSavings >= 0.0) extended.income else extended.expense,
                    modifier = Modifier.weight(1f)
                )
                ReportStatCard(
                    title = "Savings Rate",
                    value = String.format(Locale.US, "%.1f%%", summary.savingsRatePercent),
                    valueColor = PaisaColors.PrimaryPurple,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Bar Comparison
        item {
            PaisaCard {
                Text(
                    text = strings.t("income_vs_expense"),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (summary.comparisonSeries.isEmpty()) {
                    Text(
                        text = strings.t("no_transactions"),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textSecondary
                    )
                } else {
                    IncomeExpenseBarChart(
                        buckets = summary.comparisonSeries,
                        incomeColor = extended.income,
                        expenseColor = extended.expense
                    )
                }
            }
        }

        // Expense Donut
        item {
            PaisaCard {
                Text(
                    text = strings.t("monthly_expense_chart"),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (expenseSlices.isEmpty()) {
                    Text(
                        text = strings.t("no_transactions"),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textSecondary
                    )
                } else {
                    ExpenseDonutChart(
                        slices = expenseSlices,
                        totalExpense = summary.totalExpense,
                        currencyCode = currencyCode,
                        strings = strings
                    )
                }
            }
        }

        if (expenseSlices.isNotEmpty()) {
            item {
                Text(
                    text = strings.t("category"),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(expenseSlices) { (cat, amt) ->
                val pct = if (summary.totalExpense > 0.0) (amt / summary.totalExpense) * 100.0 else 0.0
                PaisaCard(padding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.categoryLabel(cat),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${CurrencyFormatter.format(amt, currencyCode)} (${String.format(Locale.US, "%.1f%%", pct)})",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = extended.expense
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportStatCard(
    title: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val extended = LocalPaisaColors.current
    PaisaCard(modifier = modifier, padding = 14.dp) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = extended.textSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor
        )
    }
}
