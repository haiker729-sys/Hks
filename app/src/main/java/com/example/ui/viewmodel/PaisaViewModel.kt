package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.utils.IstDateUtils
import com.example.data.ai.AiMoneyAssistantRepository
import com.example.data.ai.AiTurn
import com.example.data.model.AppNotification
import com.example.data.model.FinanceTransaction
import com.example.data.model.MonthlyBudget
import com.example.data.model.NotificationSettings
import com.example.data.model.SavingsGoal
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserPreferences
import com.example.data.model.UserProfile
import com.example.data.repository.AuthRepository
import com.example.data.repository.FinanceRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Date

private const val TAG = "PaisaViewModel"
private const val STOP_TIMEOUT_MS = 5000L

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@OptIn(ExperimentalCoroutinesApi::class)
class PaisaViewModel(
    private val currentUserId: String,
    private val authRepository: AuthRepository,
    private val financeRepository: FinanceRepository,
    private val aiRepository: AiMoneyAssistantRepository
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(fallbackMessage: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackMessage, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val userProfile: StateFlow<UiState<UserProfile?>> =
        authRepository.observeUserProfile(currentUserId)
            .toUiState("Failed to load user profile")

    val preferences: StateFlow<UserPreferences> =
        financeRepository.observePreferences(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Failed to observe preferences", firestoreError ?: error)
                emit(UserPreferences(userId = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UserPreferences(userId = currentUserId)
            )

    val transactionsState: StateFlow<UiState<List<FinanceTransaction>>> =
        financeRepository.observeTransactions(currentUserId)
            .toUiState("Failed to load transactions")

    private val _selectedBudgetMonth = MutableStateFlow(IstDateUtils.monthKey())
    val selectedBudgetMonth: StateFlow<String> = _selectedBudgetMonth.asStateFlow()

    val currentBudgetState: StateFlow<UiState<MonthlyBudget?>> =
        _selectedBudgetMonth.flatMapLatest { monthKey ->
            financeRepository.observeBudget(currentUserId, monthKey)
        }.toUiState("Failed to load monthly budget")

    val savingsGoalsState: StateFlow<UiState<List<SavingsGoal>>> =
        financeRepository.observeSavingsGoals(currentUserId)
            .toUiState("Failed to load savings goals")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        financeRepository.observeNotifications(currentUserId)
            .toUiState("Failed to load notifications")

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiStreamingText = MutableStateFlow<String?>(null)
    val aiStreamingText: StateFlow<String?> = _aiStreamingText.asStateFlow()

    private val _aiSending = MutableStateFlow(false)
    val aiSending: StateFlow<Boolean> = _aiSending.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    fun selectBudgetMonth(monthKey: String) {
        _selectedBudgetMonth.value = monthKey
    }

    fun saveTransaction(
        existing: FinanceTransaction?,
        type: TransactionType,
        category: String,
        amount: Double,
        notes: String,
        paymentMethod: String?,
        occurredAt: Date,
        onSuccess: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val txList = (transactionsState.value as? UiState.Success)?.data.orEmpty()
                val currentMonth = IstDateUtils.monthKey()
                val monthSpent = txList
                    .filter { it.isExpense && it.monthKey == currentMonth }
                    .sumOf { it.amount }
                val budgetLimit = (currentBudgetState.value as? UiState.Success)?.data?.monthlyLimit ?: 0.0
                val prefs = preferences.value

                val result = financeRepository.saveTransaction(
                    userId = currentUserId,
                    existing = existing,
                    type = type,
                    category = category,
                    amount = amount,
                    notes = notes,
                    paymentMethod = paymentMethod,
                    occurredAt = occurredAt,
                    currentMonthExpenseTotal = monthSpent,
                    currentMonthBudgetLimit = budgetLimit,
                    budgetAlertsEnabled = prefs.notifications.budgetAlerts,
                    currencyCode = prefs.currencyCode
                )
                result.onSuccess {
                    onSuccess()
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to save transaction")
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteTransaction(txId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val result = financeRepository.deleteTransaction(currentUserId, txId)
                result.onSuccess {
                    onSuccess()
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to delete transaction")
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun saveBudget(
        monthKey: String,
        monthlyLimit: Double,
        categoryLimits: Map<String, Double>,
        onSuccess: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val result = financeRepository.saveBudget(
                    userId = currentUserId,
                    monthKey = monthKey,
                    monthlyLimit = monthlyLimit,
                    categoryLimits = categoryLimits
                )
                result.onSuccess {
                    onSuccess()
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to save budget")
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun saveSavingsGoal(
        existing: SavingsGoal?,
        title: String,
        targetAmount: Double,
        savedAmount: Double,
        targetDate: Date,
        onSuccess: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val result = financeRepository.saveSavingsGoal(
                    userId = currentUserId,
                    existing = existing,
                    title = title,
                    targetAmount = targetAmount,
                    savedAmount = savedAmount,
                    targetDate = targetDate
                )
                result.onSuccess {
                    onSuccess()
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to save goal")
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun addGoalContribution(goal: SavingsGoal, addedAmount: Double, onSuccess: () -> Unit) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val result = financeRepository.addGoalContribution(currentUserId, goal, addedAmount)
                result.onSuccess {
                    onSuccess()
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to update goal")
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteSavingsGoal(goalId: String) {
        viewModelScope.launch {
            financeRepository.deleteSavingsGoal(currentUserId, goalId)
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to delete goal")
                }
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            financeRepository.markNotificationRead(currentUserId, notifId)
        }
    }

    fun deleteNotification(notifId: String) {
        viewModelScope.launch {
            financeRepository.deleteNotification(currentUserId, notifId)
        }
    }

    fun updateDisplayName(newName: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                authRepository.updateDisplayName(currentUserId, newName)
                    .onSuccess { onSuccess() }
                    .onFailure { err ->
                        _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to update name")
                    }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun setThemeDark(isDark: Boolean) {
        val current = preferences.value
        val updated = current.copy(themeMode = if (isDark) "dark" else "light")
        viewModelScope.launch {
            financeRepository.savePreferences(currentUserId, updated)
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to update theme") }
        }
    }

    fun setLanguage(languageCode: String) {
        val current = preferences.value
        val updated = current.copy(languageCode = if (languageCode == "hi") "hi" else "en")
        viewModelScope.launch {
            financeRepository.savePreferences(currentUserId, updated)
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to update language") }
        }
    }

    fun setCurrency(currencyCode: String) {
        val current = preferences.value
        val updated = current.copy(currencyCode = currencyCode)
        viewModelScope.launch {
            financeRepository.savePreferences(currentUserId, updated)
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to update currency") }
        }
    }

    fun updateNotificationSettings(settings: NotificationSettings) {
        val current = preferences.value
        val updated = current.copy(notifications = settings)
        viewModelScope.launch {
            financeRepository.savePreferences(currentUserId, updated)
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to update settings") }
        }
    }

    fun deleteAccountData(onComplete: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                authRepository.deleteAccountData(currentUserId)
                    .onSuccess { onComplete() }
                    .onFailure { err ->
                        _snackbarEvents.tryEmit(err.localizedMessage ?: "Account deletion failed")
                    }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun clearAiError() {
        _aiError.value = null
    }

    fun sendAiMessage(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || _aiSending.value) return

        val historySnapshot = _aiMessages.value.map { AiTurn(isUser = it.isUser, text = it.text) }
        val userMsg = AiChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = trimmed
        )
        _aiMessages.value = _aiMessages.value + userMsg
        _aiSending.value = true
        _aiStreamingText.value = ""
        _aiError.value = null

        viewModelScope.launch {
            try {
                val txList = (transactionsState.value as? UiState.Success)?.data.orEmpty()
                val budget = (currentBudgetState.value as? UiState.Success)?.data
                val goals = (savingsGoalsState.value as? UiState.Success)?.data.orEmpty()
                val prefs = preferences.value

                val reply = aiRepository.streamReply(
                    userMessage = trimmed,
                    history = historySnapshot,
                    languageCode = prefs.languageCode,
                    currencyCode = prefs.currencyCode,
                    transactions = txList,
                    currentBudget = budget,
                    goals = goals,
                    onPartialText = { partial ->
                        _aiStreamingText.value = partial
                    }
                )

                if (reply.isNotBlank()) {
                    _aiMessages.value = _aiMessages.value + AiChatMessage(
                        id = "a_${System.currentTimeMillis()}",
                        isUser = false,
                        text = reply
                    )
                } else {
                    _aiError.value = "AI assistant returned an empty response. Please try again."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                _aiError.value = "Request timed out. Please check your connection and try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                _aiError.value = e.localizedMessage ?: "Unable to reach AI Money Assistant right now."
            } finally {
                _aiSending.value = false
                _aiStreamingText.value = null
            }
        }
    }
}
