package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.utils.CurrencyFormatter
import com.example.core.utils.IstDateUtils
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AppNotification
import com.example.data.model.BudgetEvaluation
import com.example.data.model.BudgetStatus
import com.example.data.model.FinanceTransaction
import com.example.data.model.MonthlyBudget
import com.example.data.model.NotificationSettings
import com.example.data.model.SavingsGoal
import com.example.data.model.TransactionType
import com.example.data.model.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.handleFirestoreStreamError(
        userId: String,
        operation: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
        throw error
    }

    // ---------------- Preferences ----------------

    fun observePreferences(userId: String): Flow<UserPreferences> = flow {
        if (userId.isBlank()) {
            emit(UserPreferences())
            return@flow
        }
        val path = "users/$userId/preferences/app"
        emitAll(
            db.collection("users").document(userId)
                .collection("preferences").document("app")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: UserPreferences(userId = userId)
                    } else {
                        UserPreferences(userId = userId)
                    }
                }
                .handleFirestoreStreamError(userId, OperationType.GET, path)
        )
    }

    suspend fun savePreferences(userId: String, prefs: UserPreferences): Result<Unit> {
        val docPath = "users/$userId/preferences/app"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(userId)
                .collection("preferences").document("app")
            val currencyOption = CurrencyFormatter.optionForCode(prefs.currencyCode)
            val theme = if (prefs.themeMode == "light") "light" else "dark"
            val lang = if (prefs.languageCode == "hi") "hi" else "en"

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "themeMode" to theme,
                        "languageCode" to lang,
                        "currencyCode" to currencyOption.code,
                        "currencySymbol" to currencyOption.symbol,
                        "notifications" to prefs.notifications.toMap(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "themeMode" to theme,
                        "languageCode" to lang,
                        "currencyCode" to currencyOption.code,
                        "currencySymbol" to currencyOption.symbol,
                        "notifications" to prefs.notifications.toMap(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // ---------------- Transactions ----------------

    fun observeTransactions(userId: String): Flow<List<FinanceTransaction>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/transactions"
        emitAll(
            db.collection("users").document(userId)
                .collection("transactions")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FinanceTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .handleFirestoreStreamError(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveTransaction(
        userId: String,
        existing: FinanceTransaction?,
        type: TransactionType,
        category: String,
        amount: Double,
        notes: String,
        paymentMethod: String?,
        occurredAt: Date,
        currentMonthExpenseTotal: Double = 0.0,
        currentMonthBudgetLimit: Double = 0.0,
        budgetAlertsEnabled: Boolean = true,
        currencyCode: String = "INR"
    ): Result<Unit> {
        val colRef = db.collection("users").document(userId).collection("transactions")
        val docRef = if (existing != null && existing.id.isNotBlank()) {
            colRef.document(existing.id)
        } else {
            colRef.document()
        }
        val docPath = docRef.path

        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val trimmedCat = category.trim().take(60)
            require(trimmedCat.isNotEmpty()) { "Category is required" }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "Amount out of bounds" }
            val safeNotes = notes.trim().take(300)
            val monthKey = IstDateUtils.monthKey(occurredAt)
            val dayKey = IstDateUtils.dayKey(occurredAt)
            val safeMethod = if (type == TransactionType.EXPENSE) {
                paymentMethod?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            } else {
                null
            }

            if (existing == null) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to userId,
                    "type" to type.wireValue,
                    "category" to trimmedCat,
                    "amount" to amount,
                    "notes" to safeNotes,
                    "timestamp" to Timestamp(occurredAt),
                    "monthKey" to monthKey,
                    "dayKey" to dayKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeMethod != null) {
                    payload["paymentMethod"] = safeMethod
                }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "type" to type.wireValue,
                    "category" to trimmedCat,
                    "amount" to amount,
                    "notes" to safeNotes,
                    "timestamp" to Timestamp(occurredAt),
                    "monthKey" to monthKey,
                    "dayKey" to dayKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeMethod != null) {
                    updates["paymentMethod"] = safeMethod
                } else {
                    updates["paymentMethod"] = FieldValue.delete()
                }
                docRef.update(updates).await()
            }

            // Trigger in-app budget threshold alert if applicable for current month expense
            if (budgetAlertsEnabled &&
                type == TransactionType.EXPENSE &&
                monthKey == IstDateUtils.monthKey() &&
                currentMonthBudgetLimit > 0.0
            ) {
                val previousSpent = if (existing != null && existing.isExpense && existing.monthKey == monthKey) {
                    (currentMonthExpenseTotal - existing.amount).coerceAtLeast(0.0)
                } else {
                    currentMonthExpenseTotal
                }
                val newSpent = previousSpent + amount
                val prevEval = BudgetEvaluation.evaluate(currentMonthBudgetLimit, previousSpent)
                val newEval = BudgetEvaluation.evaluate(currentMonthBudgetLimit, newSpent)
                if (newEval.status != BudgetStatus.OK && newEval.status != prevEval.status) {
                    val title = if (newEval.status == BudgetStatus.EXCEEDED) {
                        "Monthly Budget Exceeded"
                    } else {
                        "80% Monthly Budget Reached"
                    }
                    val spentStr = CurrencyFormatter.format(newSpent, currencyCode)
                    val limitStr = CurrencyFormatter.format(currentMonthBudgetLimit, currencyCode)
                    val body = "You have spent $spentStr of your $limitStr budget for $monthKey."
                    createNotification(
                        userId = userId,
                        category = "budget_alert",
                        title = title,
                        body = body
                    )
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existing == null) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, txId: String): Result<Unit> {
        val docPath = "users/$userId/transactions/$txId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(txId.isNotBlank()) { "Transaction ID must not be blank" }
            db.collection("users").document(userId)
                .collection("transactions").document(txId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---------------- Budgets ----------------

    fun observeBudget(userId: String, monthKey: String): Flow<MonthlyBudget?> = flow {
        if (userId.isBlank() || monthKey.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId/budgets/$monthKey"
        emitAll(
            db.collection("users").document(userId)
                .collection("budgets").document(monthKey)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            MonthlyBudget::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .handleFirestoreStreamError(userId, OperationType.GET, path)
        )
    }

    suspend fun saveBudget(
        userId: String,
        monthKey: String,
        monthlyLimit: Double,
        categoryLimits: Map<String, Double>
    ): Result<Unit> {
        val docPath = "users/$userId/budgets/$monthKey"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(monthKey.length == 7) { "Invalid monthKey" }
            require(monthlyLimit > 0.0 && monthlyLimit <= 1_000_000_000.0) { "Invalid monthly limit" }
            val safeCategoryLimits = categoryLimits
                .filterValues { it > 0.0 && it <= 1_000_000_000.0 }
                .entries
                .take(30)
                .associate { it.key.take(60) to it.value }

            val docRef = db.collection("users").document(userId)
                .collection("budgets").document(monthKey)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "monthKey" to monthKey,
                        "monthlyLimit" to monthlyLimit,
                        "categoryLimits" to safeCategoryLimits,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "monthKey" to monthKey,
                        "monthlyLimit" to monthlyLimit,
                        "categoryLimits" to safeCategoryLimits,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // ---------------- Savings Goals ----------------

    fun observeSavingsGoals(userId: String): Flow<List<SavingsGoal>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/savings_goals"
        emitAll(
            db.collection("users").document(userId)
                .collection("savings_goals")
                .orderBy("targetDate", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavingsGoal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .handleFirestoreStreamError(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveSavingsGoal(
        userId: String,
        existing: SavingsGoal?,
        title: String,
        targetAmount: Double,
        savedAmount: Double,
        targetDate: Date
    ): Result<Unit> {
        val colRef = db.collection("users").document(userId).collection("savings_goals")
        val docRef = if (existing != null && existing.id.isNotBlank()) {
            colRef.document(existing.id)
        } else {
            colRef.document()
        }
        val docPath = docRef.path

        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeTitle = title.trim().take(80)
            require(safeTitle.isNotEmpty()) { "Goal title is required" }
            require(targetAmount > 0.0 && targetAmount <= 1_000_000_000.0) { "Target amount invalid" }
            require(savedAmount >= 0.0 && savedAmount <= 1_000_000_000.0) { "Saved amount invalid" }
            val isCompleted = savedAmount >= targetAmount

            if (existing == null) {
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "title" to safeTitle,
                        "targetAmount" to targetAmount,
                        "savedAmount" to savedAmount,
                        "targetDate" to Timestamp(targetDate),
                        "completed" to isCompleted,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "targetAmount" to targetAmount,
                        "savedAmount" to savedAmount,
                        "targetDate" to Timestamp(targetDate),
                        "completed" to isCompleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existing == null) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addGoalContribution(userId: String, goal: SavingsGoal, addedAmount: Double): Result<Unit> {
        val docPath = "users/$userId/savings_goals/${goal.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(goal.id.isNotBlank()) { "Goal ID missing" }
            require(addedAmount > 0.0 && addedAmount <= 1_000_000_000.0) { "Invalid contribution" }
            val updatedSaved = (goal.savedAmount + addedAmount).coerceAtMost(1_000_000_000.0)
            val nowCompleted = updatedSaved >= goal.targetAmount

            db.collection("users").document(userId)
                .collection("savings_goals").document(goal.id)
                .update(
                    mapOf(
                        "savedAmount" to updatedSaved,
                        "completed" to nowCompleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            if (nowCompleted && !goal.completed) {
                createNotification(
                    userId = userId,
                    category = "savings_milestone",
                    title = "Savings Goal Completed!",
                    body = "Congratulations! You reached your target for '${goal.title}'."
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavingsGoal(userId: String, goalId: String): Result<Unit> {
        val docPath = "users/$userId/savings_goals/$goalId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(goalId.isNotBlank()) { "Goal ID missing" }
            db.collection("users").document(userId)
                .collection("savings_goals").document(goalId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---------------- Notifications ----------------

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId)
                .collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .handleFirestoreStreamError(userId, OperationType.LIST, path)
        )
    }

    suspend fun createNotification(
        userId: String,
        category: String,
        title: String,
        body: String
    ): Result<Unit> {
        val docRef = db.collection("users").document(userId).collection("notifications").document()
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            docRef.set(
                mapOf(
                    "userId" to userId,
                    "category" to category,
                    "title" to title.trim().take(120),
                    "body" to body.trim().take(500),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(userId: String, notifId: String): Result<Unit> {
        val docPath = "users/$userId/notifications/$notifId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(userId)
                .collection("notifications").document(notifId)
                .update(
                    mapOf(
                        "read" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(userId: String, notifId: String): Result<Unit> {
        val docPath = "users/$userId/notifications/$notifId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(userId)
                .collection("notifications").document(notifId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
