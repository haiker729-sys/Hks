package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.l10n.AppStrings
import com.example.core.utils.ConnectivityObserver
import com.example.data.ai.AiMoneyAssistantRepository
import com.example.data.firebase.configureAppCheck
import com.example.data.model.FinanceTransaction
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.repository.AuthRepository
import com.example.data.repository.FinanceRepository
import com.example.data.repository.authStateFlow
import com.example.data.security.SecurityLockManager
import com.example.data.security.SecurityLockState
import com.example.ui.screens.AddEditTransactionSheet
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BudgetScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PinLockOverlay
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SavingsGoalsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionHistoryScreen
import com.example.ui.screens.signOutWithCleanup
import com.example.ui.theme.PaisaManagerTheme
import com.example.ui.viewmodel.PaisaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object RouteHome

@Serializable
data object RouteHistory

@Serializable
data object RouteBudget

@Serializable
data object RouteReports

@Serializable
data object RouteAi

@Serializable
data object RouteGoals

@Serializable
data object RouteNotifications

@Serializable
data object RouteSettings

@Serializable
data object RoutePrivacyPolicy

private data class TopTabDestination(
    val route: Any,
    val labelKey: String,
    val icon: ImageVector,
    val testTag: String
)

private val topTabs = listOf(
    TopTabDestination(RouteHome, "nav_home", Icons.Outlined.Home, "tab_home"),
    TopTabDestination(RouteHistory, "nav_history", Icons.AutoMirrored.Outlined.ReceiptLong, "tab_history"),
    TopTabDestination(RouteBudget, "nav_budget", Icons.Outlined.AccountBalanceWallet, "tab_budget"),
    TopTabDestination(RouteReports, "nav_reports", Icons.Outlined.BarChart, "tab_reports"),
    TopTabDestination(RouteAi, "nav_ai", Icons.Outlined.AutoAwesome, "tab_ai")
)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)

        setContent {
            val context = LocalContext.current
            val appContext = context.applicationContext
            val authRepository = remember { AuthRepository(appContext) }
            val financeRepository = remember { FinanceRepository(appContext) }
            val aiRepository = remember { AiMoneyAssistantRepository() }
            val securityLockManager = remember { SecurityLockManager(appContext) }

            val authUser by Firebase.auth.authStateFlow()
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

            val lockState by securityLockManager.lockState
                .collectAsStateWithLifecycle(initialValue = SecurityLockState())

            var pinUnlocked by remember { mutableStateOf(false) }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, lockState.pinEnabled) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP && lockState.pinEnabled) {
                        pinUnlocked = false
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val currentUser = authUser
            if (currentUser == null) {
                PaisaManagerTheme(darkTheme = true) {
                    AuthScreen(onAuthSuccess = {})
                }
            } else {
                key(currentUser.uid) {
                    LaunchedEffect(currentUser.uid) {
                        authRepository.ensureUserProfile(currentUser)
                    }

                    val viewModel: PaisaViewModel = viewModel(
                        key = currentUser.uid,
                        factory = viewModelFactory {
                            initializer {
                                PaisaViewModel(
                                    currentUserId = currentUser.uid,
                                    authRepository = authRepository,
                                    financeRepository = financeRepository,
                                    aiRepository = aiRepository
                                )
                            }
                        }
                    )

                    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

                    PaisaManagerTheme(darkTheme = prefs.isDark) {
                        if (lockState.pinEnabled && !pinUnlocked) {
                            val scope = rememberCoroutineScope()
                            val credentialManager = remember(context) { CredentialManager.create(context) }
                            PinLockOverlay(
                                securityLockManager = securityLockManager,
                                biometricEnabled = lockState.biometricEnabled,
                                onUnlocked = { pinUnlocked = true },
                                onSignOutRequested = {
                                    signOutWithCleanup(credentialManager, scope)
                                }
                            )
                        } else {
                            PaisaMainShell(
                                viewModel = viewModel,
                                lockState = lockState,
                                securityLockManager = securityLockManager
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaisaMainShell(
    viewModel: PaisaViewModel,
    lockState: SecurityLockState,
    securityLockManager: SecurityLockManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val strings = remember(prefs.languageCode) { AppStrings(prefs.languageCode) }

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val selectedBudgetMonth by viewModel.selectedBudgetMonth.collectAsStateWithLifecycle()
    val budgetState by viewModel.currentBudgetState.collectAsStateWithLifecycle()
    val goalsState by viewModel.savingsGoalsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiStreamingText by viewModel.aiStreamingText.collectAsStateWithLifecycle()
    val aiSending by viewModel.aiSending.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()

    val isOnline by ConnectivityObserver.observeIsOnline(context)
        .collectAsStateWithLifecycle(initialValue = true)

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var txSheetOpen by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<FinanceTransaction?>(null) }
    var sheetInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }

    if (txSheetOpen) {
        AddEditTransactionSheet(
            existing = editingTx,
            initialType = sheetInitialType,
            currencyCode = prefs.currencyCode,
            strings = strings,
            isSaving = isSaving,
            onDismiss = {
                txSheetOpen = false
                editingTx = null
            },
            onSave = { type, category, amount, notes, paymentMethod, occurredAt ->
                viewModel.saveTransaction(
                    existing = editingTx,
                    type = type,
                    category = category,
                    amount = amount,
                    notes = notes,
                    paymentMethod = paymentMethod,
                    occurredAt = occurredAt
                ) {
                    txSheetOpen = false
                    editingTx = null
                }
            },
            onDelete = { txId ->
                viewModel.deleteTransaction(txId) {
                    txSheetOpen = false
                    editingTx = null
                }
            }
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isTopTabRoute = currentDestination?.let { dest ->
        dest.hasRoute(RouteHome::class) ||
            dest.hasRoute(RouteHistory::class) ||
            dest.hasRoute(RouteBudget::class) ||
            dest.hasRoute(RouteReports::class) ||
            dest.hasRoute(RouteAi::class)
    } ?: true

    fun navigateTopTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp && isTopTabRoute

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = if (isTopTabRoute) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (isTopTabRoute && !useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        topTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = strings.t(tab.labelKey)
                                    )
                                },
                                label = { Text(strings.t(tab.labelKey), maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        topTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = strings.t(tab.labelKey)
                                    )
                                },
                                label = { Text(strings.t(tab.labelKey), maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = RouteHome
                    ) {
                        composable<RouteHome> {
                            DashboardScreen(
                                userProfileState = profileState,
                                transactionsState = transactionsState,
                                budgetState = budgetState,
                                goalsState = goalsState,
                                notificationsState = notificationsState,
                                currencyCode = prefs.currencyCode,
                                strings = strings,
                                isOnline = isOnline,
                                onQuickAdd = { type ->
                                    editingTx = null
                                    sheetInitialType = type
                                    txSheetOpen = true
                                },
                                onEditTransaction = { tx ->
                                    editingTx = tx
                                    sheetInitialType = tx.transactionType
                                    txSheetOpen = true
                                },
                                onNavigateGoals = { navController.navigate(RouteGoals) },
                                onNavigateNotifications = { navController.navigate(RouteNotifications) },
                                onNavigateSettings = { navController.navigate(RouteSettings) },
                                onNavigateHistory = { navigateTopTab(RouteHistory) },
                                onNavigateBudget = { navigateTopTab(RouteBudget) }
                            )
                        }

                        composable<RouteHistory> {
                            TransactionHistoryScreen(
                                transactionsState = transactionsState,
                                currencyCode = prefs.currencyCode,
                                strings = strings,
                                onAddClick = {
                                    editingTx = null
                                    sheetInitialType = TransactionType.EXPENSE
                                    txSheetOpen = true
                                },
                                onEditClick = { tx ->
                                    editingTx = tx
                                    sheetInitialType = tx.transactionType
                                    txSheetOpen = true
                                },
                                onDeleteClick = { txId ->
                                    viewModel.deleteTransaction(txId)
                                }
                            )
                        }

                        composable<RouteBudget> {
                            BudgetScreen(
                                selectedMonthKey = selectedBudgetMonth,
                                budgetState = budgetState,
                                transactionsState = transactionsState,
                                currencyCode = prefs.currencyCode,
                                strings = strings,
                                isSaving = isSaving,
                                onSelectMonth = viewModel::selectBudgetMonth,
                                onSaveBudget = viewModel::saveBudget
                            )
                        }

                        composable<RouteReports> {
                            ReportsScreen(
                                transactionsState = transactionsState,
                                currencyCode = prefs.currencyCode,
                                strings = strings,
                                onShowMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable<RouteAi> {
                            AiAssistantScreen(
                                messages = aiMessages,
                                streamingText = aiStreamingText,
                                isSending = aiSending,
                                errorText = aiError,
                                strings = strings,
                                onSendPrompt = viewModel::sendAiMessage,
                                onClearError = viewModel::clearAiError
                            )
                        }

                        composable<RouteGoals> {
                            SavingsGoalsScreen(
                                goalsState = goalsState,
                                currencyCode = prefs.currencyCode,
                                strings = strings,
                                isSaving = isSaving,
                                onBack = { navController.popBackStack() },
                                onSaveGoal = viewModel::saveSavingsGoal,
                                onAddContribution = viewModel::addGoalContribution,
                                onDeleteGoal = viewModel::deleteSavingsGoal
                            )
                        }

                        composable<RouteNotifications> {
                            NotificationsScreen(
                                notificationsState = notificationsState,
                                strings = strings,
                                onBack = { navController.popBackStack() },
                                onMarkRead = viewModel::markNotificationRead,
                                onDelete = viewModel::deleteNotification
                            )
                        }

                        composable<RouteSettings> {
                            SettingsScreen(
                                profile = (profileState as? UiState.Success)?.data,
                                preferences = prefs,
                                lockState = lockState,
                                securityLockManager = securityLockManager,
                                transactions = (transactionsState as? UiState.Success)?.data.orEmpty(),
                                currentBudget = (budgetState as? UiState.Success)?.data,
                                goals = (goalsState as? UiState.Success)?.data.orEmpty(),
                                strings = strings,
                                onBack = { navController.popBackStack() },
                                onUpdateDisplayName = viewModel::updateDisplayName,
                                onToggleTheme = viewModel::setThemeDark,
                                onSelectLanguage = viewModel::setLanguage,
                                onSelectCurrency = viewModel::setCurrency,
                                onUpdateNotificationSettings = viewModel::updateNotificationSettings,
                                onOpenPrivacyPolicy = { navController.navigate(RoutePrivacyPolicy) },
                                onShowMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onLogout = {
                                    com.example.ui.screens.signOutWithCleanup(credentialManager, scope)
                                },
                                onDeleteAccount = {
                                    viewModel.deleteAccountData {
                                        com.example.ui.screens.signOutWithCleanup(credentialManager, scope)
                                    }
                                }
                            )
                        }

                        composable<RoutePrivacyPolicy> {
                            PrivacyPolicyScreen(
                                strings = strings,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
