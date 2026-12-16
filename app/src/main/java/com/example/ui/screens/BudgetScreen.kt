package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.constants.DefaultCategories
import com.example.core.l10n.AppStrings
import com.example.core.utils.CurrencyFormatter
import com.example.core.utils.IstDateUtils
import com.example.core.utils.Validators
import com.example.data.model.BudgetEvaluation
import com.example.data.model.BudgetStatus
import com.example.data.model.FinanceTransaction
import com.example.data.model.MonthlyBudget
import com.example.data.model.UiState
import com.example.ui.components.PaisaCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPaisaColors
import com.example.ui.theme.PaisaColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun BudgetScreen(
    selectedMonthKey: String,
    budgetState: UiState<MonthlyBudget?>,
    transactionsState: UiState<List<FinanceTransaction>>,
    currencyCode: String,
    strings: AppStrings,
    isSaving: Boolean,
    onSelectMonth: (String) -> Unit,
    onSaveBudget: (monthKey: String, monthlyLimit: Double, categoryLimits: Map<String, Double>, onSuccess: () -> Unit) -> Unit
) {
    val extended = LocalPaisaColors.current
    val budget = (budgetState as? UiState.Success)?.data
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()

    var showEditSheet by remember { mutableStateOf(false) }

    val monthExpenses = remember(transactions, selectedMonthKey) {
        transactions.filter { it.isExpense && it.monthKey == selectedMonthKey }
    }
    val totalSpent = remember(monthExpenses) { monthExpenses.sumOf { it.amount } }
    val spentByCategory = remember(monthExpenses) {
        monthExpenses.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amount } }
    }

    val overallEval = remember(budget, totalSpent) {
        BudgetEvaluation.evaluate(budget?.monthlyLimit ?: 0.0, totalSpent)
    }

    val monthLabel = remember(selectedMonthKey) {
        val parts = selectedMonthKey.split("-")
        val yr = parts.getOrNull(0)?.toIntOrNull() ?: 2025
        val mo = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val cal = Calendar.getInstance(IstDateUtils.istTimeZone).apply {
            set(Calendar.YEAR, yr)
            set(Calendar.MONTH, mo)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", Locale.US).apply {
            timeZone = IstDateUtils.istTimeZone
        }.format(cal.time)
    }

    fun shiftMonth(delta: Int) {
        val parts = selectedMonthKey.split("-")
        val yr = parts.getOrNull(0)?.toIntOrNull() ?: 2025
        val mo = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val cal = Calendar.getInstance(IstDateUtils.istTimeZone).apply {
            set(Calendar.YEAR, yr)
            set(Calendar.MONTH, mo)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        onSelectMonth(IstDateUtils.monthKey(cal.time))
    }

    if (showEditSheet) {
        EditBudgetBottomSheet(
            monthLabel = monthLabel,
            initialMonthlyLimit = budget?.monthlyLimit ?: 0.0,
            initialCategoryLimits = budget?.categoryLimits.orEmpty(),
            currencyCode = currencyCode,
            strings = strings,
            isSaving = isSaving,
            onDismiss = { showEditSheet = false },
            onSave = { monthlyLimit, catLimits ->
                onSaveBudget(selectedMonthKey, monthlyLimit, catLimits) {
                    showEditSheet = false
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("budget_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.t("budget_management"),
                    style = MaterialTheme.typography.headlineMedium
                )
                Button(
                    onClick = { showEditSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("edit_budget_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.t("edit"))
                }
            }
        }

        // Month selector
        item {
            PaisaCard(padding = 10.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { shiftMonth(-1) }) {
                        Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous Month")
                    }
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = { shiftMonth(1) }) {
                        Icon(Icons.Outlined.ChevronRight, contentDescription = "Next Month")
                    }
                }
            }
        }

        // Alert Banner when 80% reached or exceeded
        if (overallEval.status != BudgetStatus.OK && overallEval.limit > 0.0) {
            item {
                val isExceeded = overallEval.status == BudgetStatus.EXCEEDED
                val alertColor = if (isExceeded) extended.expense else extended.warning
                val alertSoft = if (isExceeded) extended.expenseSoft else extended.warningSoft
                Surface(
                    color = alertSoft,
                    border = BorderStroke(1.dp, alertColor.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = alertColor
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isExceeded) strings.t("budget_exceeded") else strings.t("budget_warning_80"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = alertColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Overall Budget Card
        item {
            val statusColor = when (overallEval.status) {
                BudgetStatus.EXCEEDED -> extended.expense
                BudgetStatus.WARNING_80 -> extended.warning
                BudgetStatus.OK -> extended.income
            }
            PaisaCard {
                Text(
                    text = strings.t("monthly_budget"),
                    style = MaterialTheme.typography.labelLarge,
                    color = extended.textSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (overallEval.limit > 0.0) {
                        "${CurrencyFormatter.format(totalSpent, currencyCode)} / ${CurrencyFormatter.format(overallEval.limit, currencyCode)}"
                    } else {
                        strings.t("set_monthly_limit")
                    },
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                )
                if (overallEval.limit > 0.0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { (overallEval.usedPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        color = statusColor,
                        trackColor = extended.cardBorder,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${overallEval.usedPercent.toInt()}% ${strings.t("budget_used")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${strings.t("remaining_budget")}: ${CurrencyFormatter.format(overallEval.remaining, currencyCode)}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = extended.textSecondary
                        )
                    }
                }
            }
        }

        // Per-Category Breakdown
        item {
            Text(
                text = strings.t("category"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(DefaultCategories.expenseCategories) { category ->
            val catLimit = budget?.categoryLimits?.get(category) ?: 0.0
            val catSpent = spentByCategory[category] ?: 0.0
            val eval = BudgetEvaluation.evaluate(catLimit, catSpent)
            val catColor = when (eval.status) {
                BudgetStatus.EXCEEDED -> extended.expense
                BudgetStatus.WARNING_80 -> extended.warning
                BudgetStatus.OK -> PaisaColors.PrimaryPurple
            }

            PaisaCard(padding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = DefaultCategories.iconForCategory(category),
                            contentDescription = null,
                            tint = catColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.categoryLabel(category),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = if (catLimit > 0.0) {
                            "${CurrencyFormatter.format(catSpent, currencyCode)} / ${CurrencyFormatter.format(catLimit, currencyCode)}"
                        } else {
                            CurrencyFormatter.format(catSpent, currencyCode)
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = if (catLimit > 0.0) catColor else extended.textSecondary
                    )
                }
                if (catLimit > 0.0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (eval.usedPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        color = catColor,
                        trackColor = extended.cardBorder,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditBudgetBottomSheet(
    monthLabel: String,
    initialMonthlyLimit: Double,
    initialCategoryLimits: Map<String, Double>,
    currencyCode: String,
    strings: AppStrings,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double, Map<String, Double>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val symbol = CurrencyFormatter.optionForCode(currencyCode).symbol

    var monthlyText by remember {
        mutableStateOf(
            if (initialMonthlyLimit > 0.0) {
                if (initialMonthlyLimit % 1.0 == 0.0) initialMonthlyLimit.toLong().toString()
                else initialMonthlyLimit.toString()
            } else ""
        )
    }
    var monthlyError by remember { mutableStateOf<String?>(null) }

    val categoryInputs = remember {
        mutableStateMapOf<String, String>().apply {
            DefaultCategories.expenseCategories.forEach { cat ->
                val v = initialCategoryLimits[cat] ?: 0.0
                this[cat] = if (v > 0.0) {
                    if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
                } else ""
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${strings.t("set_monthly_limit")} — $monthLabel",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = monthlyText,
                onValueChange = {
                    monthlyText = it
                    monthlyError = null
                },
                label = { Text("${strings.t("monthly_budget")} ($symbol)") },
                isError = monthlyError != null,
                supportingText = monthlyError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_monthly_limit_input")
            )

            Text(
                text = "${strings.t("category")} (Optional)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            DefaultCategories.expenseCategories.forEach { cat ->
                OutlinedTextField(
                    value = categoryInputs[cat] ?: "",
                    onValueChange = { categoryInputs[cat] = it },
                    label = { Text("${strings.categoryLabel(cat)} ($symbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    val err = Validators.positiveAmountError(monthlyText)
                    if (err != null) {
                        monthlyError = err
                        return@Button
                    }
                    val monthlyVal = monthlyText.trim().toDouble()
                    val parsedCats = linkedMapOf<String, Double>()
                    for ((cat, raw) in categoryInputs) {
                        val v = raw.trim().toDoubleOrNull()
                        if (v != null && v > 0.0 && v <= 1_000_000_000.0) {
                            parsedCats[cat] = v
                        }
                    }
                    onSave(monthlyVal, parsedCats)
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PaisaColors.PrimaryPurple,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("budget_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(strings.t("save"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
