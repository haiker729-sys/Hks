package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.l10n.AppStrings
import com.example.core.utils.CurrencyFormatter
import com.example.core.utils.IstDateUtils
import com.example.data.model.AppNotification
import com.example.data.model.BudgetEvaluation
import com.example.data.model.BudgetStatus
import com.example.data.model.FinanceTransaction
import com.example.data.model.MonthlyBudget
import com.example.data.model.PeriodBucket
import com.example.data.model.SavingsGoal
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ExpenseDonutChart
import com.example.ui.components.IncomeExpenseBarChart
import com.example.ui.components.OfflineBanner
import com.example.ui.components.PaisaCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPaisaColors
import com.example.ui.theme.PaisaColors

@Composable
fun DashboardScreen(
    userProfileState: UiState<UserProfile?>,
    transactionsState: UiState<List<FinanceTransaction>>,
    budgetState: UiState<MonthlyBudget?>,
    goalsState: UiState<List<SavingsGoal>>,
    notificationsState: UiState<List<AppNotification>>,
    currencyCode: String,
    strings: AppStrings,
    isOnline: Boolean,
    onQuickAdd: (TransactionType) -> Unit,
    onEditTransaction: (FinanceTransaction) -> Unit,
    onNavigateGoals: () -> Unit,
    onNavigateNotifications: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateBudget: () -> Unit
) {
    val extended = LocalPaisaColors.current
    val profile = (userProfileState as? UiState.Success)?.data
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val budget = (budgetState as? UiState.Success)?.data
    val goals = (goalsState as? UiState.Success)?.data.orEmpty()
    val unreadCount = ((notificationsState as? UiState.Success)?.data.orEmpty()).count { !it.read }

    val currentMonthKey = remember { IstDateUtils.monthKey() }

    val summary = remember(transactions, budget, goals, currentMonthKey) {
        val totalIncome = transactions.filter { it.isIncome }.sumOf { it.amount }
        val totalExpenses = transactions.filter { it.isExpense }.sumOf { it.amount }
        val totalBalance = totalIncome - totalExpenses
        val totalSavedInGoals = goals.sumOf { it.savedAmount }
        val availableSavings = (totalBalance - totalSavedInGoals).coerceAtLeast(0.0)

        val currentMonthExpenses = transactions.filter { it.isExpense && it.monthKey == currentMonthKey }
        val monthSpent = currentMonthExpenses.sumOf { it.amount }
        val budgetEval = BudgetEvaluation.evaluate(budget?.monthlyLimit ?: 0.0, monthSpent)

        val expenseSlices = currentMonthExpenses
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        val last4Months = IstDateUtils.lastNIstMonthKeys(4)
        val monthLabels = listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        val barSeries = last4Months.map { key ->
            val inc = transactions.filter { it.isIncome && it.monthKey == key }.sumOf { it.amount }
            val exp = transactions.filter { it.isExpense && it.monthKey == key }.sumOf { it.amount }
            val monthIndex = (key.substringAfter("-").toIntOrNull() ?: 1) - 1
            PeriodBucket(
                label = monthLabels.getOrElse(monthIndex) { key },
                income = inc,
                expense = exp
            )
        }

        DashboardComputed(
            totalBalance = totalBalance,
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            availableSavings = availableSavings,
            monthSpent = monthSpent,
            budgetEval = budgetEval,
            expenseSlices = expenseSlices,
            barSeries = barSeries
        )
    }

    val greetingName = profile?.displayName?.trim()?.takeIf { it.isNotEmpty() } ?: "User"
    val recentTxs = transactions.take(5)
    val activeGoals = goals.filter { !it.completed }.take(3)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.t("namaste")}, $greetingName",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = IstDateUtils.formatDate(java.util.Date()),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onNavigateGoals,
                        modifier = Modifier.testTag("dashboard_goals_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Savings,
                            contentDescription = strings.t("savings_goals")
                        )
                    }
                    IconButton(
                        onClick = onNavigateNotifications,
                        modifier = Modifier.testTag("dashboard_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge { Text(unreadCount.coerceAtMost(99).toString()) }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = strings.t("notifications")
                            )
                        }
                    }
                    IconButton(
                        onClick = onNavigateSettings,
                        modifier = Modifier.testTag("dashboard_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = strings.t("settings")
                        )
                    }
                }
            }
        }

        item {
            OfflineBanner(
                visible = !isOnline,
                message = strings.t("offline_banner")
            )
        }

        // Hero Balance Card
        item {
            PaisaCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                gradient = Brush.linearGradient(
                    colors = listOf(
                        PaisaColors.PrimaryPurple,
                        PaisaColors.PrimaryBlue
                    )
                )
            ) {
                Text(
                    text = strings.t("total_balance"),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = CurrencyFormatter.format(summary.totalBalance, currencyCode),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    modifier = Modifier.testTag("total_balance_value")
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HeroMetricPill(
                        label = strings.t("total_income"),
                        value = CurrencyFormatter.formatCompact(summary.totalIncome, currencyCode),
                        icon = Icons.Outlined.ArrowDownward,
                        tint = Color(0xFF6EE7B7),
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricPill(
                        label = strings.t("total_expenses"),
                        value = CurrencyFormatter.formatCompact(summary.totalExpenses, currencyCode),
                        icon = Icons.Outlined.ArrowUpward,
                        tint = Color(0xFFFCA5A5),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Add Buttons
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { onQuickAdd(TransactionType.INCOME) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.income,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_add_income_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.t("quick_add_income"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Button(
                    onClick = { onQuickAdd(TransactionType.EXPENSE) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.expense,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_add_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.t("quick_add_expense"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Available Savings & Monthly Budget Cards
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PaisaCard(
                    onClick = onNavigateGoals,
                    modifier = Modifier.weight(1f),
                    padding = 14.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = null,
                            tint = extended.income,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.t("available_savings"),
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = CurrencyFormatter.formatCompact(summary.availableSavings, currencyCode),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                val budgetColor = when (summary.budgetEval.status) {
                    BudgetStatus.EXCEEDED -> extended.expense
                    BudgetStatus.WARNING_80 -> extended.warning
                    BudgetStatus.OK -> PaisaColors.PrimaryPurple
                }
                PaisaCard(
                    onClick = onNavigateBudget,
                    modifier = Modifier.weight(1f),
                    padding = 14.dp
                ) {
                    Text(
                        text = strings.t("monthly_budget"),
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (summary.budgetEval.limit > 0.0) {
                            "${summary.budgetEval.usedPercent.toInt()}% ${strings.t("budget_used")}"
                        } else {
                            strings.t("set_monthly_limit")
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = budgetColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (summary.budgetEval.limit > 0.0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (summary.budgetEval.usedPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                            color = budgetColor,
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

        // Loading indicator when transactions still fetching initially
        if (transactionsState is UiState.Loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        // Monthly Expense Donut Chart
        item {
            PaisaCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = strings.t("monthly_expense_chart"),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (summary.expenseSlices.isEmpty()) {
                    Text(
                        text = strings.t("no_transactions"),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textSecondary
                    )
                } else {
                    ExpenseDonutChart(
                        slices = summary.expenseSlices,
                        totalExpense = summary.monthSpent,
                        currencyCode = currencyCode,
                        strings = strings
                    )
                }
            }
        }

        // 4-month Income vs Expense Bar Chart
        item {
            PaisaCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.t("income_vs_expense"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LegendDot(label = strings.t("income"), color = extended.income)
                        LegendDot(label = strings.t("expense"), color = extended.expense)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                IncomeExpenseBarChart(
                    buckets = summary.barSeries,
                    incomeColor = extended.income,
                    expenseColor = extended.expense
                )
            }
        }

        // Savings Goals Preview
        if (activeGoals.isNotEmpty()) {
            item {
                PaisaCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.t("savings_goals_progress"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(onClick = onNavigateGoals) {
                            Text(strings.t("all"))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        activeGoals.forEach { goal ->
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = goal.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${CurrencyFormatter.formatCompact(goal.savedAmount, currencyCode)} / ${CurrencyFormatter.formatCompact(goal.targetAmount, currencyCode)}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = extended.textSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { goal.progressRatio },
                                    color = extended.income,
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
        }

        // Recent Transactions Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.t("recent_transactions"),
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(
                    onClick = onNavigateHistory,
                    modifier = Modifier.testTag("view_all_transactions_button")
                ) {
                    Text(strings.t("all"))
                }
            }
        }

        if (recentTxs.isEmpty() && transactionsState !is UiState.Loading) {
            item {
                EmptyStateView(
                    icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    title = strings.t("no_transactions"),
                    subtitle = strings.t("add_first_tx"),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            items(recentTxs, key = { it.id }) { tx ->
                TransactionItemCard(
                    tx = tx,
                    currencyCode = currencyCode,
                    strings = strings,
                    onClick = { onEditTransaction(tx) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

private data class DashboardComputed(
    val totalBalance: Double,
    val totalIncome: Double,
    val totalExpenses: Double,
    val availableSavings: Double,
    val monthSpent: Double,
    val budgetEval: BudgetEvaluation,
    val expenseSlices: List<Pair<String, Double>>,
    val barSeries: List<PeriodBucket>
)

@Composable
private fun HeroMetricPill(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(Color.White.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    val extended = LocalPaisaColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = extended.textSecondary
        )
    }
}
