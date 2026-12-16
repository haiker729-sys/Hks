package com.example.data.model

import androidx.annotation.Keep
import com.example.core.utils.IstDateUtils
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationSettings(
    val budgetAlerts: Boolean = true,
    val monthlySummary: Boolean = true,
    val savingsReminders: Boolean = true,
    val unusualSpending: Boolean = true,
    val dailyReminder: Boolean = true
) {
    fun toMap(): Map<String, Any> = mapOf(
        "budgetAlerts" to budgetAlerts,
        "monthlySummary" to monthlySummary,
        "savingsReminders" to savingsReminders,
        "unusualSpending" to unusualSpending,
        "dailyReminder" to dailyReminder
    )
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    val userId: String = "",
    val themeMode: String = "dark",
    val languageCode: String = "en",
    val currencyCode: String = "INR",
    val currencySymbol: String = "₹",
    val notifications: NotificationSettings = NotificationSettings(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isDark: Boolean get() = themeMode != "light"
}

enum class TransactionType(val wireValue: String) {
    INCOME("income"),
    EXPENSE("expense");

    companion object {
        fun fromWire(value: String?): TransactionType =
            entries.firstOrNull { it.wireValue == value } ?: EXPENSE
    }
}

@Keep
@IgnoreExtraProperties
data class FinanceTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.EXPENSE.wireValue,
    val category: String = "Other",
    val amount: Double = 0.0,
    val notes: String = "",
    val paymentMethod: String? = null,
    val timestamp: Timestamp? = null,
    val monthKey: String = "",
    val dayKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val transactionType: TransactionType get() = TransactionType.fromWire(type)
    val isIncome: Boolean get() = transactionType == TransactionType.INCOME
    val isExpense: Boolean get() = transactionType == TransactionType.EXPENSE
    val displayDate: Date get() = (timestamp ?: updatedAt ?: createdAt ?: Timestamp.now()).toDate()
}

enum class BudgetStatus { OK, WARNING_80, EXCEEDED }

data class BudgetEvaluation(
    val limit: Double,
    val spent: Double,
    val remaining: Double,
    val usedPercent: Double,
    val status: BudgetStatus
) {
    companion object {
        fun evaluate(limit: Double, spent: Double): BudgetEvaluation {
            if (limit <= 0.0) {
                return BudgetEvaluation(0.0, spent, 0.0, 0.0, BudgetStatus.OK)
            }
            val remaining = limit - spent
            val usedPercent = (spent / limit) * 100.0
            val status = when {
                spent > limit -> BudgetStatus.EXCEEDED
                usedPercent >= 80.0 -> BudgetStatus.WARNING_80
                else -> BudgetStatus.OK
            }
            return BudgetEvaluation(limit, spent, remaining, usedPercent, status)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class MonthlyBudget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = "",
    val monthlyLimit: Double = 0.0,
    val categoryLimits: Map<String, Double> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val targetAmount: Double = 0.0,
    val savedAmount: Double = 0.0,
    val targetDate: Timestamp? = null,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val progressRatio: Float
        get() = if (targetAmount <= 0.0) 0f else (savedAmount / targetAmount).toFloat().coerceIn(0f, 1f)

    val progressPercent: Double
        get() = progressRatio * 100.0

    val remainingAmount: Double
        get() = (targetAmount - savedAmount).coerceAtLeast(0.0)

    val targetDateValue: Date
        get() = (targetDate ?: Timestamp.now()).toDate()
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "general",
    val title: String = "",
    val body: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val createdDate: Date get() = (createdAt ?: updatedAt ?: Timestamp.now()).toDate()
}

enum class ReportPeriod { DAILY, WEEKLY, MONTHLY, YEARLY }

data class PeriodBucket(
    val label: String,
    val income: Double,
    val expense: Double
)

data class ReportSummary(
    val period: ReportPeriod,
    val totalIncome: Double,
    val totalExpense: Double,
    val netSavings: Double,
    val savingsRatePercent: Double,
    val expenseByCategory: Map<String, Double>,
    val incomeByCategory: Map<String, Double>,
    val comparisonSeries: List<PeriodBucket>,
    val filteredTransactions: List<FinanceTransaction>
)

object ReportCalculator {
    private val monthAbbr = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    fun calculate(
        allTransactions: List<FinanceTransaction>,
        period: ReportPeriod,
        anchorMillis: Long = System.currentTimeMillis()
    ): ReportSummary {
        val bounds = when (period) {
            ReportPeriod.DAILY -> IstDateUtils.istDayBounds(anchorMillis)
            ReportPeriod.WEEKLY -> IstDateUtils.istWeekBounds(anchorMillis)
            ReportPeriod.MONTHLY -> IstDateUtils.istMonthBounds(anchorMillis)
            ReportPeriod.YEARLY -> IstDateUtils.istYearBounds(anchorMillis)
        }

        val filtered = allTransactions.filter { tx ->
            val millis = tx.displayDate.time
            millis in bounds.startMillis..bounds.endMillis
        }

        var totalIncome = 0.0
        var totalExpense = 0.0
        val expenseByCat = linkedMapOf<String, Double>()
        val incomeByCat = linkedMapOf<String, Double>()
        val bucketMap = linkedMapOf<String, Pair<Double, Double>>()

        for (tx in filtered.sortedBy { it.displayDate.time }) {
            val d = tx.displayDate
            val bucketKey = when (period) {
                ReportPeriod.DAILY -> String.format("%02d:00", IstDateUtils.istHour(d))
                ReportPeriod.WEEKLY -> IstDateUtils.istDayMonthLabel(d)
                ReportPeriod.MONTHLY -> "W${((IstDateUtils.istDayOfMonth(d) - 1) / 7) + 1}"
                ReportPeriod.YEARLY -> monthAbbr[(IstDateUtils.istMonthOneBased(d) - 1).coerceIn(0, 11)]
            }

            val prev = bucketMap[bucketKey] ?: (0.0 to 0.0)
            if (tx.isIncome) {
                totalIncome += tx.amount
                incomeByCat[tx.category] = (incomeByCat[tx.category] ?: 0.0) + tx.amount
                bucketMap[bucketKey] = (prev.first + tx.amount) to prev.second
            } else {
                totalExpense += tx.amount
                expenseByCat[tx.category] = (expenseByCat[tx.category] ?: 0.0) + tx.amount
                bucketMap[bucketKey] = prev.first to (prev.second + tx.amount)
            }
        }

        val netSavings = totalIncome - totalExpense
        val savingsRate = if (totalIncome > 0.0) (netSavings / totalIncome) * 100.0 else 0.0

        val series = bucketMap.map { (label, pair) ->
            PeriodBucket(label = label, income = pair.first, expense = pair.second)
        }

        return ReportSummary(
            period = period,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netSavings = netSavings,
            savingsRatePercent = savingsRate,
            expenseByCategory = expenseByCat,
            incomeByCategory = incomeByCat,
            comparisonSeries = series,
            filteredTransactions = filtered
        )
    }
}
