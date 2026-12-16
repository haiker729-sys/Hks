package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.constants.DefaultCategories
import com.example.core.l10n.AppStrings
import com.example.core.utils.CurrencyFormatter
import com.example.core.utils.IstDateUtils
import com.example.core.utils.Validators
import com.example.data.model.FinanceTransaction
import com.example.data.model.TransactionType
import com.example.ui.theme.LocalPaisaColors
import com.example.ui.theme.PaisaColors
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditTransactionSheet(
    existing: FinanceTransaction?,
    initialType: TransactionType,
    currencyCode: String,
    strings: AppStrings,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        type: TransactionType,
        category: String,
        amount: Double,
        notes: String,
        paymentMethod: String?,
        occurredAt: Date
    ) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val extended = LocalPaisaColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var type by remember(existing, initialType) {
        mutableStateOf(existing?.transactionType ?: initialType)
    }
    val categoryList = if (type == TransactionType.INCOME) {
        DefaultCategories.incomeCategories
    } else {
        DefaultCategories.expenseCategories
    }

    var selectedCategory by remember(existing, type) {
        val current = existing?.category
        mutableStateOf(
            if (current != null && categoryList.contains(current)) current else categoryList.first()
        )
    }
    var amountText by remember(existing) {
        mutableStateOf(
            existing?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var paymentMethod by remember(existing, type) {
        mutableStateOf(
            if (type == TransactionType.EXPENSE) {
                existing?.paymentMethod ?: DefaultCategories.paymentMethods.first()
            } else {
                null
            }
        )
    }
    var selectedDate by remember(existing) { mutableStateOf(existing?.displayDate ?: Date()) }

    var amountError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val currencySymbol = CurrencyFormatter.optionForCode(currencyCode).symbol

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDate.time)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            selectedDate = Date(millis)
                        }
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

    if (confirmDelete && existing != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete Transaction?") },
            text = { Text("This will permanently remove this transaction from your ledger.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(existing.id)
                    }
                ) {
                    Text(strings.t("delete"), color = extended.expense)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(strings.t("cancel"))
                }
            }
        )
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) {
                        if (type == TransactionType.INCOME) strings.t("quick_add_income") else strings.t("quick_add_expense")
                    } else {
                        "${strings.t("edit")} ${if (type == TransactionType.INCOME) strings.t("income") else strings.t("expense")}"
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                if (existing != null && onDelete != null) {
                    IconButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.testTag("delete_transaction_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = strings.t("delete"),
                            tint = extended.expense
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = type == TransactionType.EXPENSE,
                    onClick = {
                        type = TransactionType.EXPENSE
                        selectedCategory = DefaultCategories.expenseCategories.first()
                        if (paymentMethod == null) {
                            paymentMethod = DefaultCategories.paymentMethods.first()
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("tx_type_expense")
                ) {
                    Text(strings.t("expense"))
                }
                SegmentedButton(
                    selected = type == TransactionType.INCOME,
                    onClick = {
                        type = TransactionType.INCOME
                        selectedCategory = DefaultCategories.incomeCategories.first()
                        paymentMethod = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("tx_type_income")
                ) {
                    Text(strings.t("income"))
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    amountError = null
                },
                label = { Text("${strings.t("amount")} ($currencySymbol)") },
                placeholder = { Text("0.00") },
                isError = amountError != null,
                supportingText = amountError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input"),
                shape = RoundedCornerShape(14.dp)
            )

            Text(
                text = strings.t("category"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categoryList.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        leadingIcon = {
                            Icon(
                                imageVector = DefaultCategories.iconForCategory(cat),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(strings.categoryLabel(cat)) }
                    )
                }
            }

            if (type == TransactionType.EXPENSE) {
                Text(
                    text = strings.t("payment_method"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DefaultCategories.paymentMethods.forEach { method ->
                        FilterChip(
                            selected = paymentMethod == method,
                            onClick = { paymentMethod = method },
                            label = { Text(method) }
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("tx_date_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = strings.t("date"),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("${strings.t("date")}: ${IstDateUtils.formatDate(selectedDate)}")
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 250) notes = it },
                label = { Text(strings.t("notes")) },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_notes_input"),
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val err = Validators.positiveAmountError(amountText)
                    if (err != null) {
                        amountError = err
                        return@Button
                    }
                    val parsedAmount = amountText.trim().toDouble()
                    onSave(
                        type,
                        selectedCategory,
                        parsedAmount,
                        notes.trim(),
                        if (type == TransactionType.EXPENSE) paymentMethod else null,
                        selectedDate
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (type == TransactionType.INCOME) extended.income else PaisaColors.PrimaryPurple,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("tx_save_button")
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
