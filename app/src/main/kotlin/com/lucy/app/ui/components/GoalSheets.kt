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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.repository.GoalMutationOutcome
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.tabular
import kotlinx.coroutines.launch
import uniffi.lucy_core.CurrencyInfo
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateEditGoalSheet(
    existing: GoalEntity?,
    defaultCurrency: String,
    todayIsoDate: String,
    currencies: List<CurrencyInfo>,
    onSave: suspend (
        id: String,
        name: String,
        description: String?,
        targetInput: String,
        currency: String,
        deadlineDate: String?,
        icon: String,
        colorHex: String,
    ) -> AppResult<GoalEntity>,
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

    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var description by rememberSaveable(existing?.id) { mutableStateOf(existing?.description ?: "") }
    var targetInput by rememberSaveable(existing?.id) {
        mutableStateOf(
            if (existing != null) {
                CurrencyFormatter.minorToPlainInput(existing.targetMinor, exponent)
            } else {
                ""
            },
        )
    }
    var deadlineDate by rememberSaveable(existing?.id) { mutableStateOf(existing?.deadlineDate) }
    var selectedIcon by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.icon ?: GoalStyleCatalog.ICONS.first().id)
    }
    var selectedColor by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.color ?: GoalStyleCatalog.GOAL_COLORS.first().hex)
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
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
            Text(
                text = if (existing == null) "New Savings Goal" else "Edit Savings Goal",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                label = { Text("Goal name") },
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                colors = lucyTonalFieldColors(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = targetInput,
                onValueChange = {
                    targetInput = it
                    errorMessage = null
                },
                label = { Text("Target amount ($displaySymbol · $effectiveCurrency)") },
                textStyle = MaterialTheme.typography.titleLarge.tabular(),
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
                onValueChange = { description = it },
                label = { Text("Description (optional)") },
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                colors = lucyTonalFieldColors(),
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Target date (optional)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
                            text = deadlineDate?.let { DateLabelFormatter.formatReadableDate(it) }
                                ?: "Choose deadline",
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                    if (deadlineDate != null) {
                        IconButton(
                            onClick = { deadlineDate = null },
                            modifier = Modifier.defaultMinSize(
                                minWidth = LucyDimens.MinTouchTarget,
                                minHeight = LucyDimens.MinTouchTarget,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear deadline",
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Icon",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                val activeAccent = GoalStyleCatalog.parseHexColor(selectedColor)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GoalStyleCatalog.ICONS.forEach { option ->
                        val selected = selectedIcon == option.id
                        Box(
                            modifier = Modifier
                                .size(LucyDimens.MinTouchTarget)
                                .clip(RoundedCornerShape(LucyDimens.InputRadius))
                                .background(
                                    if (selected) activeAccent.copy(alpha = 0.22f)
                                    else tonal.containerLow,
                                )
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) activeAccent else Color.Transparent,
                                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                                )
                                .semantics { contentDescription = option.label }
                                .clickable { selectedIcon = option.id },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = null,
                                tint = if (selected) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Color",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GoalStyleCatalog.GOAL_COLORS.forEach { swatch ->
                        val selected = selectedColor.equals(swatch.hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(LucyDimens.MinTouchTarget)
                                .clip(CircleShape)
                                .semantics { contentDescription = swatch.label }
                                .clickable { selectedColor = swatch.hex },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatch.color)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape,
                                    ),
                            )
                        }
                    }
                }
            }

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
                            name,
                            description.takeIf { it.isNotBlank() },
                            targetInput,
                            effectiveCurrency,
                            deadlineDate,
                            selectedIcon,
                            selectedColor,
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
                Text(if (existing == null) "Create Goal" else "Save Changes")
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = deadlineDate?.let { IsoDateValidator.isoDateToUtcMidnightMs(it) }
            ?: IsoDateValidator.isoDateToUtcMidnightMs(todayIsoDate)
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            deadlineDate = IsoDateValidator.epochMsToIsoDate(millis, "UTC")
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContributeWithdrawGoalSheet(
    goalName: String,
    currency: String,
    isWithdrawal: Boolean,
    availableOrRemainingMinor: Long,
    currencies: List<CurrencyInfo>,
    onSubmit: suspend (entryId: String, amountInput: String, note: String?) -> AppResult<GoalMutationOutcome>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val entryId = rememberSaveable(goalName, isWithdrawal) { UUID.randomUUID().toString() }
    val exponent = CurrencyFormatter.exponentFor(currency, currencies)
    val displaySymbol = currencies.firstOrNull { it.code.equals(currency, ignoreCase = true) }
        ?.displaySymbol ?: currency
    val formattedHintAmount = CurrencyFormatter.formatMinor(availableOrRemainingMinor, currency, currencies)

    var amountInput by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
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
                .padding(horizontal = Lucy2.PageMargin)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(Lucy2.CardGap),
        ) {
            Lucy2Header(
                title = if (isWithdrawal) "Withdraw from $goalName" else "Contribute to $goalName",
                subtitle = if (isWithdrawal) "Move money back to your ledger" else "Add to your savings goal",
                onClose = onDismiss,
            )

            Lucy2Card(tonal = true) {
                Text(
                    text = if (isWithdrawal) {
                        "Available balance: $formattedHintAmount"
                    } else {
                        "Remaining to target: $formattedHintAmount"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = formattedHintAmount,
                    style = MaterialTheme.typography.headlineSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            OutlinedTextField(
                value = amountInput,
                onValueChange = {
                    amountInput = it
                    errorMessage = null
                },
                label = { Text("Amount ($displaySymbol · $currency)") },
                placeholder = { Text("0.00") },
                textStyle = MaterialTheme.typography.headlineSmall.tabular(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (exponent == 0) KeyboardType.Number else KeyboardType.Decimal,
                ),
                shape = RoundedCornerShape(Lucy2.RadiusInput),
                colors = lucyTonalFieldColors(),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_amount_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(100, 500, 1000).forEach { major ->
                    val preset = java.math.BigDecimal.valueOf(major.toLong())
                        .movePointLeft(exponent)
                        .stripTrailingZeros()
                        .toPlainString()
                    Lucy2Chip(
                        label = "$displaySymbol$major",
                        selected = amountInput == preset,
                        onClick = {
                            amountInput = preset
                            errorMessage = null
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                shape = RoundedCornerShape(Lucy2.RadiusInput),
                colors = lucyTonalFieldColors(),
                singleLine = true,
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
                        val res = onSubmit(entryId, amountInput, note.takeIf { it.isNotBlank() })
                        isSubmitting = false
                        when (res) {
                            is AppResult.Success -> onDismiss()
                            is AppResult.Failure -> errorMessage = res.error.userMessage
                        }
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(Lucy2.RadiusInput),
                colors = if (isWithdrawal) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(if (isWithdrawal) "Confirm Withdrawal" else "Add Contribution")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditGoalEntrySheet(
    entry: GoalEntryEntity,
    currency: String,
    currencies: List<CurrencyInfo>,
    onSave: suspend (entryId: String, newAmountInput: String, newNote: String?) -> AppResult<GoalMutationOutcome>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val exponent = CurrencyFormatter.exponentFor(currency, currencies)
    val displaySymbol = currencies.firstOrNull { it.code.equals(currency, ignoreCase = true) }
        ?.displaySymbol ?: currency

    var amountInput by rememberSaveable(entry.id) {
        mutableStateOf(CurrencyFormatter.minorToPlainInput(entry.amountMinor, exponent))
    }
    var note by rememberSaveable(entry.id) {
        mutableStateOf(entry.note ?: "")
    }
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
                .padding(horizontal = LucyDimens.ScreenHorizontal)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (entry.kind == "withdrawal") "Edit Withdrawal" else "Edit Contribution",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = amountInput,
                onValueChange = {
                    amountInput = it
                    errorMessage = null
                },
                label = { Text("Amount ($displaySymbol · $currency)") },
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
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                colors = lucyTonalFieldColors(),
                singleLine = true,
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
                        val res = onSave(entry.id, amountInput, note.takeIf { it.isNotBlank() })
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
                Text("Save Entry")
            }
        }
    }
}
