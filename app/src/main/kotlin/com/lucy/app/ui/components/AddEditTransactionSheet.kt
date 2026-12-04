package com.lucy.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.tabular
import kotlinx.coroutines.launch
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.TransactionKind
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditTransactionSheet(
    existing: TransactionEntity?,
    defaultCurrency: String,
    todayIsoDate: String,
    currencies: List<CurrencyInfo>,
    categories: List<CategoryEntity>,
    onSave: suspend (
        id: String,
        kind: TransactionKind,
        amountInput: String,
        currency: String,
        categoryId: String?,
        description: String,
        notes: String?,
        localDate: String,
    ) -> AppResult<TransactionEntity>,
    onDelete: (suspend (id: String) -> AppResult<Unit>)?,
    onOpenCategoryManager: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val effectiveCurrency = existing?.currency ?: defaultCurrency
    val currencyInfo = currencies.firstOrNull { it.code.equals(effectiveCurrency, ignoreCase = true) }
    val exponent = currencyInfo?.exponent?.toInt()
        ?: CurrencyFormatter.exponentFor(effectiveCurrency, currencies)
    val displaySymbol = currencyInfo?.displaySymbol ?: effectiveCurrency

    val submissionId = rememberSaveable(existing?.id) {
        existing?.id ?: UUID.randomUUID().toString()
    }

    var isIncome by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.kind == "income")
    }
    var amountInput by rememberSaveable(existing?.id) {
        mutableStateOf(
            if (existing != null) {
                CurrencyFormatter.minorToPlainInput(existing.amountMinor, exponent)
            } else {
                ""
            },
        )
    }
    var description by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.description ?: "")
    }
    var notes by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.notes ?: "")
    }
    var selectedCategoryId by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.categoryId)
    }
    var selectedDate by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.localDate ?: todayIsoDate)
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val tonal = LocalLucyTonalColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = tonal.cardElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LucyDimens.ScreenHorizontal)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (existing == null) "Add Transaction" else "Edit Transaction",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                LucyStatusTag(
                    text = "$effectiveCurrency ($displaySymbol)",
                    containerColor = tonal.containerLow,
                    contentColor = MaterialTheme.colorScheme.primary,
                )
            }

            LucySegmentedSwitch(
                options = listOf(false to "Expense", true to "Income"),
                selected = isIncome,
                onSelect = { isIncome = it },
            )

            OutlinedTextField(
                value = amountInput,
                onValueChange = {
                    amountInput = it
                    errorMessage = null
                },
                label = { Text("Amount ($displaySymbol · $effectiveCurrency)") },
                supportingText = {
                    Text(
                        if (exponent == 0) {
                            "$effectiveCurrency uses whole numbers only (no decimals)."
                        } else {
                            "Enter exact amount with up to $exponent decimal places."
                        },
                    )
                },
                textStyle = MaterialTheme.typography.headlineSmall.tabular(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (exponent == 0) KeyboardType.Number else KeyboardType.Decimal,
                ),
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                colors = lucyTonalFieldColors(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = description,
                onValueChange = {
                    description = it
                    errorMessage = null
                },
                label = { Text("Description (optional)") },
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                colors = lucyTonalFieldColors(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(
                        onClick = onOpenCategoryManager,
                        modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(text = "Manage", modifier = Modifier.padding(start = 4.dp))
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { category ->
                        val selected = selectedCategoryId == category.id
                        val accent = GoalStyleCatalog.parseHexColor(category.color)
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .clip(CircleShape)
                                .background(
                                    if (selected) accent.copy(alpha = 0.20f)
                                    else tonal.containerLow,
                                )
                                .then(
                                    if (selected) {
                                        Modifier.border(
                                            width = 1.5.dp,
                                            color = accent,
                                            shape = CircleShape,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable {
                                    selectedCategoryId = if (selected) null else category.id
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(text = category.icon)
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Date",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                val yesterdayIso = IsoDateValidator.shiftIsoDate(todayIsoDate, -1)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedDate == todayIsoDate,
                        onClick = { selectedDate = todayIsoDate },
                        shape = CircleShape,
                        colors = lucyPillChipColors(),
                        border = null,
                        label = { Text("Today") },
                        modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    )
                    if (yesterdayIso != null) {
                        FilterChip(
                            selected = selectedDate == yesterdayIso,
                            onClick = { selectedDate = yesterdayIso },
                            shape = CircleShape,
                            colors = lucyPillChipColors(),
                            border = null,
                            label = { Text("Yesterday") },
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        )
                    }
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = DateLabelFormatter.formatReadableDate(selectedDate),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                colors = lucyTonalFieldColors(),
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            if (errorMessage != null) {
                LucyFeedbackBanner(
                    message = errorMessage!!,
                    isError = true,
                )
            }

            Button(
                onClick = {
                    if (isSubmitting) return@Button
                    isSubmitting = true
                    errorMessage = null
                    scope.launch {
                        val res = onSave(
                            submissionId,
                            if (isIncome) TransactionKind.INCOME else TransactionKind.EXPENSE,
                            amountInput,
                            effectiveCurrency,
                            selectedCategoryId,
                            description,
                            notes.takeIf { it.isNotBlank() },
                            selectedDate,
                        )
                        isSubmitting = false
                        when (res) {
                            is AppResult.Success -> onDismiss()
                            is AppResult.Failure -> errorMessage = res.error.userMessage
                        }
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text(if (existing == null) "Save Transaction" else "Save Changes")
            }

            if (existing != null && onDelete != null) {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Delete Transaction")
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = IsoDateValidator.isoDateToUtcMidnightMs(selectedDate)
            ?: IsoDateValidator.isoDateToUtcMidnightMs(todayIsoDate)
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDate = IsoDateValidator.epochMsToIsoDate(millis, "UTC")
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Cancel")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeleteConfirm && existing != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = tonal.cardElevated,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete transaction?") },
            text = {
                Text("This will permanently remove this transaction and update your balances.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isSubmitting) return@Button
                        isSubmitting = true
                        scope.launch {
                            val res = onDelete(existing.id)
                            isSubmitting = false
                            showDeleteConfirm = false
                            when (res) {
                                is AppResult.Success -> onDismiss()
                                is AppResult.Failure -> errorMessage = res.error.userMessage
                            }
                        }
                    },
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}
