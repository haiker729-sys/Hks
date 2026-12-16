package com.example.data.ai

import android.util.Log
import com.example.core.utils.CurrencyFormatter
import com.example.core.utils.IstDateUtils
import com.example.data.model.FinanceTransaction
import com.example.data.model.MonthlyBudget
import com.example.data.model.SavingsGoal
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "AiMoneyAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiTurn(
    val isUser: Boolean,
    val text: String
)

class AiMoneyAssistantRepository {

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        systemContext: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemContext) }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamReply(
        userMessage: String,
        history: List<AiTurn>,
        languageCode: String,
        currencyCode: String,
        transactions: List<FinanceTransaction>,
        currentBudget: MonthlyBudget?,
        goals: List<SavingsGoal>,
        onPartialText: (String) -> Unit
    ): String {
        val systemContext = buildSystemPrompt(
            languageCode = languageCode,
            currencyCode = currencyCode,
            transactions = transactions,
            currentBudget = currentBudget,
            goals = goals
        )

        val primary by lazy {
            buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemContext)
        }
        val fallback by lazy {
            buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemContext)
        }

        val chatHistory: List<Content> = history.map { turn ->
            content(role = if (turn.isUser) "user" else "model") {
                text(turn.text)
            }
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    private fun buildSystemPrompt(
        languageCode: String,
        currencyCode: String,
        transactions: List<FinanceTransaction>,
        currentBudget: MonthlyBudget?,
        goals: List<SavingsGoal>
    ): String {
        val currentMonth = IstDateUtils.monthKey()
        var totalIncome = 0.0
        var totalExpense = 0.0
        var monthIncome = 0.0
        var monthExpense = 0.0
        val monthExpenseByCategory = linkedMapOf<String, Double>()

        for (tx in transactions) {
            if (tx.isIncome) {
                totalIncome += tx.amount
                if (tx.monthKey == currentMonth) monthIncome += tx.amount
            } else {
                totalExpense += tx.amount
                if (tx.monthKey == currentMonth) {
                    monthExpense += tx.amount
                    monthExpenseByCategory[tx.category] =
                        (monthExpenseByCategory[tx.category] ?: 0.0) + tx.amount
                }
            }
        }

        fun fmt(v: Double) = CurrencyFormatter.format(v, currencyCode = currencyCode)

        val topCats = monthExpenseByCategory.entries
            .sortedByDescending { it.value }
            .take(6)
            .joinToString(", ") { "${it.key}: ${fmt(it.value)}" }
            .ifEmpty { "None yet" }

        val goalsSummary = if (goals.isEmpty()) {
            "No savings goals set."
        } else {
            goals.take(5).joinToString("; ") { g ->
                "${g.title} (${fmt(g.savedAmount)} / ${fmt(g.targetAmount)})"
            }
        }

        val recentTx = transactions.take(10).joinToString("\n") { tx ->
            "- ${IstDateUtils.formatDate(tx.displayDate)} | ${tx.type} | ${tx.category} | ${fmt(tx.amount)} | ${tx.notes.ifBlank { "-" }}"
        }.ifEmpty { "No transactions recorded yet." }

        val langInstruction = if (languageCode == "hi") {
            "Respond in clear, natural Hindi (हिन्दी) using Devanagari script."
        } else {
            "Respond in clear, concise English."
        }

        return """
            You are the AI Money Assistant inside Paisa Manager, a personal finance app.
            $langInstruction
            Always ground your analysis strictly in the user's real financial snapshot below. Never invent transactions.
            Keep answers practical, structured with short bullet points, and actionable.
            Include a brief reminder when giving investment or major financial suggestions that this is educational insight only, not certified financial advice.

            USER FINANCIAL SNAPSHOT (IST Month: $currentMonth, Currency: $currencyCode):
            - All-time Income: ${fmt(totalIncome)}
            - All-time Expenses: ${fmt(totalExpense)}
            - Net Balance: ${fmt(totalIncome - totalExpense)}
            - This Month Income ($currentMonth): ${fmt(monthIncome)}
            - This Month Expenses ($currentMonth): ${fmt(monthExpense)}
            - Monthly Budget Limit: ${if (currentBudget != null) fmt(currentBudget.monthlyLimit) else "Not set"}
            - Top Spending Categories This Month: $topCats
            - Savings Goals: $goalsSummary
            - Recent Transactions:
            $recentTx
        """.trimIndent()
    }
}
