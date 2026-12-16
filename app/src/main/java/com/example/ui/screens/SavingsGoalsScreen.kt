package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.core.l10n.AppStrings
import com.example.core.utils.CurrencyFormatter
import com.example.core.utils.IstDateUtils
import com.example.core.utils.Validators
import com.example.data.model.SavingsGoal
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PaisaCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPaisaColors
import com.example.ui.theme.PaisaColors
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsGoalsScreen(
    goalsState: UiState<List<SavingsGoal>>,
    currencyCode: String,
    strings: AppStrings,
    isSaving: Boolean,
    onBack: () -> Unit,
    onSaveGoal: (
        existing: SavingsGoal?,
        title: String,
        targetAmount: Double,
        savedAmount: Double,
        targetDate: Date,
        onSuccess: () -> Unit
    ) -> Unit,
    onAddContribution: (goal: SavingsGoal, addedAmount: Double, onSuccess: () -> Unit) -> Unit,
    onDeleteGoal: (goalId: String) -> Unit
) {
    val extended = LocalPaisaColors.current
    val goals = (goalsState as? UiState.Success)?.data.orEmpty()

    var showCompleted by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var contributionGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    val displayed = remember(goals, showCompleted) {
        goals.filter { it.completed == showCompleted }
    }

    if (showCreateSheet || editingGoal != null) {
        CreateEditGoalSheet(
            existing = editingGoal,
            currencyCode = currencyCode,
            strings = strings,
            isSaving = isSaving,
            onDismiss = {
                showCreateSheet = false
                editingGoal = null
            },
            onSave = { title, target, saved, date ->
                onSaveGoal(editingGoal, title, target, saved, date) {
                    showCreateSheet = false
                    editingGoal = null
                }
            }
        )
    }

    if (contributionGoal != null) {
        AddContributionDialog(
            goal = contributionGoal!!,
            currencyCode = currencyCode,
            strings = strings,
            isSaving = isSaving,
            onDismiss = { contributionGoal = null },
            onConfirm = { amt ->
                val target = contributionGoal!!
                onAddContribution(target, amt) {
                    contributionGoal = null
                }
            }
        )
    }

    if (pendingDeleteId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Delete Savings Goal?") },
            text = { Text("This will remove the goal and its progress.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = pendingDeleteId!!
                        pendingDeleteId = null
                        onDeleteGoal(id)
                    }
                ) {
                    Text(strings.t("delete"), color = extended.expense)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text(strings.t("cancel"))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.t("savings_goals")) },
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
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingGoal = null
                    showCreateSheet = true
                },
                containerColor = PaisaColors.PrimaryPurple,
                contentColor = Color.White,
                modifier = Modifier.testTag("create_goal_fab")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = strings.t("create_goal")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                SegmentedButton(
                    selected = !showCompleted,
                    onClick = { showCompleted = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text(strings.t("active_goals"))
                }
                SegmentedButton(
                    selected = showCompleted,
                    onClick = { showCompleted = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text(strings.t("completed_goals"))
                }
            }

            if (displayed.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.Savings,
                    title = if (showCompleted) "No completed goals yet" else "No active savings goals",
                    subtitle = "Tap + to create a goal and track your progress."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayed, key = { it.id }) { goal ->
                        PaisaCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = goal.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${strings.t("target_date")}: ${IstDateUtils.formatDate(goal.targetDateValue)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extended.textSecondary
                                    )
                                }
                                Row {
                                    IconButton(onClick = { editingGoal = goal }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = strings.t("edit")
                                        )
                                    }
                                    IconButton(onClick = { pendingDeleteId = goal.id }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = strings.t("delete"),
                                            tint = extended.expense
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = CurrencyFormatter.format(goal.savedAmount, currencyCode),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = extended.income
                                )
                                Text(
                                    text = "${goal.progressPercent.toInt()}% of ${CurrencyFormatter.format(goal.targetAmount, currencyCode)}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = extended.textSecondary
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            LinearProgressIndicator(
                                progress = { goal.progressRatio },
                                color = extended.income,
                                trackColor = extended.cardBorder,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )

                            if (!goal.completed) {
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = { contributionGoal = goal },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.t("add_savings"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateEditGoalSheet(
    existing: SavingsGoal?,
    currencyCode: String,
    strings: AppStrings,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Double, Double, Date) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val symbol = CurrencyFormatter.optionForCode(currencyCode).symbol

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var targetText by remember(existing) {
        mutableStateOf(
            existing?.targetAmount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var savedText by remember(existing) {
        mutableStateOf(
            existing?.savedAmount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: "0"
        )
    }
    var targetDate by remember(existing) {
        mutableStateOf(
            existing?.targetDateValue ?: Date(System.currentTimeMillis() + 90L * 86_400_000L)
        )
    }

    var titleError by remember { mutableStateOf<String?>(null) }
    var targetError by remember { mutableStateOf<String?>(null) }
    var savedError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = targetDate.time)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { targetDate = Date(it) }
                        showDatePicker = false
                    }
                ) {
                    Text(strings.t("save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(strings.t("cancel"))
                }
            }
        ) {
            DatePicker(state = pickerState)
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) strings.t("create_goal") else "${strings.t("edit")} ${existing.title}",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    titleError = null
                },
                label = { Text("Goal Title") },
                isError = titleError != null,
                supportingText = titleError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_title_input")
            )

            OutlinedTextField(
                value = targetText,
                onValueChange = {
                    targetText = it
                    targetError = null
                },
                label = { Text("${strings.t("target_amount")} ($symbol)") },
                isError = targetError != null,
                supportingText = targetError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_target_input")
            )

            OutlinedTextField(
                value = savedText,
                onValueChange = {
                    savedText = it
                    savedError = null
                },
                label = { Text("${strings.t("saved_amount")} ($symbol)") },
                isError = savedError != null,
                supportingText = savedError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_saved_input")
            )

            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = strings.t("target_date"),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("${strings.t("target_date")}: ${IstDateUtils.formatDate(targetDate)}")
            }

            Button(
                onClick = {
                    val tErr = Validators.requiredTextError(title, "Title", maxLength = 80)
                    val targetErr = Validators.positiveAmountError(targetText)
                    val savedNorm = if (savedText.isBlank()) "0" else savedText
                    val sErr = Validators.nonNegativeAmountError(savedNorm)
                    titleError = tErr
                    targetError = targetErr
                    savedError = sErr
                    if (tErr == null && targetErr == null && sErr == null) {
                        onSave(
                            title.trim(),
                            targetText.trim().toDouble(),
                            savedNorm.trim().toDouble(),
                            targetDate
                        )
                    }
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
                    .testTag("goal_save_button")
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

@Composable
private fun AddContributionDialog(
    goal: SavingsGoal,
    currencyCode: String,
    strings: AppStrings,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val symbol = CurrencyFormatter.optionForCode(currencyCode).symbol

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.t("add_savings")} — ${goal.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${strings.t("remaining_budget")}: ${CurrencyFormatter.format(goal.remainingAmount, currencyCode)}",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorText = null
                    },
                    label = { Text("${strings.t("amount")} ($symbol)") },
                    isError = errorText != null,
                    supportingText = errorText?.let { err -> { Text(err) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    val err = Validators.positiveAmountError(amountText)
                    if (err != null) {
                        errorText = err
                    } else {
                        onConfirm(amountText.trim().toDouble())
                    }
                }
            ) {
                Text(strings.t("save"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.t("cancel"))
            }
        }
    )
}
