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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.ui.theme.LucyMono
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Lucy2IconButton(
                    icon = Icons.Filled.Close,
                    contentDescription = "Close",
                    onClick = onDismiss,
                )
                Text(
                    text = if (existing == null) "Add Transaction" else "Edit Transaction",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                Surface(shape = CircleShape, color = tonal.containerLow) {
                    Text(
                        text = "$effectiveCurrency ($displaySymbol)",
                        style = LucyMono.Small,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Lucy2Segmented(
                options = listOf("Expense", "Income"),
                selectedIndex = if (isIncome) 1 else 0,
                onSelect = { isIncome = it == 1 },
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Lucy2.RadiusCard),
                color = tonal.containerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Amount",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = displaySymbol,
                            style = LucyMono.Large,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        BasicTextField(
                            value = amountInput,
                            onValueChange = {
                                amountInput = it
                                errorMessage = null
                            },
                            textStyle = LucyMono.Large.copy(
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (exponent == 0) KeyboardType.Number else KeyboardType.Decimal,
                            ),
                            singleLine = true,
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .width(180.dp)
                                .testTag("txn_amount_input"),
                        )
                    }
                    Text(
                        text = "Recorded in your primary ledger · ${
                            if (exponent == 0) "whole numbers only" else "up to $exponent decimals"
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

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

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.chunked(3).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { category ->
                                val selected = selectedCategoryId == category.id
                                val accent = GoalStyleCatalog.parseHexColor(category.color)
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(72.dp)
                                        .clip(RoundedCornerShape(Lucy2.RadiusTile))
                                        .clickable {
                                            selectedCategoryId = if (selected) null else category.id
                                        },
                                    shape = RoundedCornerShape(Lucy2.RadiusTile),
                                    color = if (selected) MaterialTheme.colorScheme.primary else tonal.containerLow,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(text = category.icon, style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            text = category.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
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
                    Lucy2Chip(
                        label = "Today",
                        selected = selectedDate == todayIsoDate,
                        onClick = { selectedDate = todayIsoDate },
                    )
                    if (yesterdayIso != null) {
                        Lucy2Chip(
                            label = "Yesterday",
                            selected = selectedDate == yesterdayIso,
                            onClick = { selectedDate = yesterdayIso },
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

            Lucy2PrimaryButton(
                label = when {
                    isSubmitting -> "Saving…"
                    existing == null -> "Save Transaction"
                    else -> "Save Changes"
                },
                enabled = !isSubmitting,
                onClick = {
                    if (isSubmitting) return@Lucy2PrimaryButton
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            )
            Text(
                text = "Mindful logging earns +10 XP toward your daily habit streak.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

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
