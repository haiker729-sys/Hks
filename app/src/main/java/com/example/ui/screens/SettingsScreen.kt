package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.l10n.AppStrings
import com.example.core.utils.CurrencyFormatter
import com.example.core.utils.Validators
import com.example.data.export.ReportExportService
import com.example.data.model.FinanceTransaction
import com.example.data.model.MonthlyBudget
import com.example.data.model.NotificationSettings
import com.example.data.model.SavingsGoal
import com.example.data.model.UserPreferences
import com.example.data.model.UserProfile
import com.example.data.security.SecurityLockManager
import com.example.data.security.SecurityLockState
import com.example.ui.components.PaisaCard
import com.example.ui.theme.LocalPaisaColors
import com.example.ui.theme.PaisaColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    profile: UserProfile?,
    preferences: UserPreferences,
    lockState: SecurityLockState,
    securityLockManager: SecurityLockManager,
    transactions: List<FinanceTransaction>,
    currentBudget: MonthlyBudget?,
    goals: List<SavingsGoal>,
    strings: AppStrings,
    onBack: () -> Unit,
    onUpdateDisplayName: (String, () -> Unit) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectCurrency: (String) -> Unit,
    onUpdateNotificationSettings: (NotificationSettings) -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onShowMessage: (String) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extended = LocalPaisaColors.current

    var showEditNameDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showLanguageMenu by remember { mutableStateOf(false) }
    var showCurrencyMenu by remember { mutableStateOf(false) }
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }

    if (showEditNameDialog) {
        var nameInput by remember(profile) { mutableStateOf(profile?.displayName ?: "") }
        var nameError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Edit Display Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        nameError = null
                    },
                    label = { Text("Display Name") },
                    isError = nameError != null,
                    supportingText = nameError?.let { err -> { Text(err) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val err = Validators.requiredTextError(nameInput, "Display Name", maxLength = 100)
                        if (err != null) {
                            nameError = err
                        } else {
                            onUpdateDisplayName(nameInput.trim()) {
                                showEditNameDialog = false
                                onShowMessage("Profile updated")
                            }
                        }
                    }
                ) {
                    Text(strings.t("save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text(strings.t("cancel"))
                }
            }
        )
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        var confirmInput by remember { mutableStateOf("") }
        var pinErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (lockState.pinEnabled) "Change 4-Digit PIN" else "Set 4-Digit PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4) { pinInput = it; pinErr = null } },
                        label = { Text("New 4-Digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = { if (it.length <= 4) { confirmInput = it; pinErr = null } },
                        label = { Text("Confirm PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = pinErr != null,
                        supportingText = pinErr?.let { err -> { Text(err) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val err = Validators.pinError(pinInput)
                        if (err != null) {
                            pinErr = err
                        } else if (pinInput != confirmInput) {
                            pinErr = "PINs do not match"
                        } else {
                            scope.launch {
                                securityLockManager.setPin(pinInput)
                                showPinDialog = false
                                onShowMessage("Security PIN saved")
                            }
                        }
                    }
                ) {
                    Text(strings.t("save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text(strings.t("cancel"))
                }
            }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(strings.t("data_export")) },
            text = { Text("Choose backup format to export your transactions, budget, and savings goals.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExportDialog = false
                        scope.launch {
                            try {
                                ReportExportService.exportAllData(
                                    context = context,
                                    format = "json",
                                    transactions = transactions,
                                    budget = currentBudget,
                                    goals = goals
                                )
                            } catch (e: Exception) {
                                onShowMessage(e.localizedMessage ?: "Export failed")
                            }
                        }
                    }
                ) {
                    Text("JSON Backup")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showExportDialog = false
                        scope.launch {
                            try {
                                ReportExportService.exportAllData(
                                    context = context,
                                    format = "csv",
                                    transactions = transactions,
                                    budget = currentBudget,
                                    goals = goals
                                )
                            } catch (e: Exception) {
                                onShowMessage(e.localizedMessage ?: "Export failed")
                            }
                        }
                    }
                ) {
                    Text("CSV Backup")
                }
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text(strings.t("logout")) },
            text = { Text("Are you sure you want to sign out of Paisa Manager?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    }
                ) {
                    Text(strings.t("logout"), color = extended.expense)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text(strings.t("cancel"))
                }
            }
        )
    }

    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountConfirm = false },
            title = { Text("Delete Account Permanently?") },
            text = {
                Text("All transactions, monthly budgets, savings goals, notifications, and profile settings will be permanently erased.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAccountConfirm = false
                        onDeleteAccount()
                    }
                ) {
                    Text(strings.t("delete_account"), color = extended.expense)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountConfirm = false }) {
                    Text(strings.t("cancel"))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.t("settings")) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Profile Card
            item {
                PaisaCard(onClick = { showEditNameDialog = true }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = PaisaColors.PrimaryPurple,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.displayName?.ifBlank { "Paisa User" } ?: "Paisa User",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = profile?.email ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.textSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Edit Profile"
                        )
                    }
                }
            }

            // Appearance & Locale
            item {
                PaisaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.DarkMode, contentDescription = null)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (preferences.isDark) strings.t("dark_mode") else strings.t("light_mode"),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        Switch(
                            checked = preferences.isDark,
                            onCheckedChange = onToggleTheme,
                            modifier = Modifier.testTag("theme_switch")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = extended.cardBorder)

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Language, contentDescription = null)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(strings.t("language"), style = MaterialTheme.typography.bodyLarge)
                            }
                            TextButton(onClick = { showLanguageMenu = true }) {
                                Text(if (preferences.languageCode == "hi") "हिन्दी (HI)" else "English (EN)")
                            }
                        }
                        DropdownMenu(
                            expanded = showLanguageMenu,
                            onDismissRequest = { showLanguageMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("English (EN)") },
                                onClick = {
                                    onSelectLanguage("en")
                                    showLanguageMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("हिन्दी (HI)") },
                                onClick = {
                                    onSelectLanguage("hi")
                                    showLanguageMenu = false
                                }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = extended.cardBorder)

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Paid, contentDescription = null)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(strings.t("currency"), style = MaterialTheme.typography.bodyLarge)
                            }
                            TextButton(onClick = { showCurrencyMenu = true }) {
                                Text(CurrencyFormatter.optionForCode(preferences.currencyCode).label)
                            }
                        }
                        DropdownMenu(
                            expanded = showCurrencyMenu,
                            onDismissRequest = { showCurrencyMenu = false }
                        ) {
                            CurrencyFormatter.supportedCurrencies.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        onSelectCurrency(option.code)
                                        showCurrencyMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Security Lock
            item {
                PaisaCard {
                    Text(
                        text = strings.t("security_lock"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Lock, contentDescription = null)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("4-Digit PIN Lock")
                        }
                        Switch(
                            checked = lockState.pinEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    showPinDialog = true
                                } else {
                                    scope.launch {
                                        securityLockManager.disablePin()
                                        onShowMessage("PIN lock disabled")
                                    }
                                }
                            }
                        )
                    }
                    if (lockState.pinEnabled) {
                        TextButton(onClick = { showPinDialog = true }) {
                            Text("Change PIN")
                        }
                        if (securityLockManager.canUseBiometrics()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Fingerprint, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Biometric Unlock")
                                }
                                Switch(
                                    checked = lockState.biometricEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            securityLockManager.setBiometricEnabled(enabled)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Notification Preferences
            item {
                val notif = preferences.notifications
                PaisaCard {
                    Text(
                        text = strings.t("notifications"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    NotificationToggleRow("Budget Threshold Alerts", notif.budgetAlerts) {
                        onUpdateNotificationSettings(notif.copy(budgetAlerts = it))
                    }
                    NotificationToggleRow("Monthly Summary", notif.monthlySummary) {
                        onUpdateNotificationSettings(notif.copy(monthlySummary = it))
                    }
                    NotificationToggleRow("Savings Goal Reminders", notif.savingsReminders) {
                        onUpdateNotificationSettings(notif.copy(savingsReminders = it))
                    }
                    NotificationToggleRow("Unusual Spending Alerts", notif.unusualSpending) {
                        onUpdateNotificationSettings(notif.copy(unusualSpending = it))
                    }
                    NotificationToggleRow("Daily Expense Reminder", notif.dailyReminder) {
                        onUpdateNotificationSettings(notif.copy(dailyReminder = it))
                    }
                }
            }

            // Backup & Privacy
            item {
                PaisaCard {
                    OutlinedButton(
                        onClick = { showExportDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.t("data_export"))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenPrivacyPolicy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.t("privacy_policy"))
                    }
                }
            }

            // Logout & Delete Account
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { showLogoutConfirm = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PaisaColors.PrimaryPurple,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.t("logout"), fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { showDeleteAccountConfirm = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = extended.expense
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("delete_account_button")
                    ) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.t("delete_account"), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(
    strings: AppStrings,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.t("privacy_policy")) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PaisaCard {
                Text(
                    text = "Data Storage & Isolation",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Your transactions, monthly budgets, savings goals, notifications, and preferences are stored privately under your authenticated Google account in Cloud Firestore. Zero-trust security rules ensure no other user can read or modify your records.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            PaisaCard {
                Text(
                    text = "Security PIN & Biometrics",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Your optional 4-digit PIN is hashed locally using a cryptographic random salt and SHA-256 and never leaves your device. Biometric authentication delegates directly to the Android BiometricPrompt hardware keystore.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            PaisaCard {
                Text(
                    text = "AI Money Assistant",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "When you send a prompt in the AI Money Assistant tab, a summarized snapshot of your monthly totals, category spending, budget status, and savings goals is sent securely over Firebase AI Logic to generate educational insights.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            PaisaCard {
                Text(
                    text = "Data Export & Permanent Deletion",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "You may export all records anytime in JSON, CSV, or PDF format, or permanently delete your account and all cloud records from Settings.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
