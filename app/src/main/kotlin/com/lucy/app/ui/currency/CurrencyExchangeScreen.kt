package com.lucy.app.ui.currency

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.data.currency.HistoricalRatePoint
import com.lucy.app.data.currency.HistoryRange
import com.lucy.app.data.currency.RateFreshnessState
import com.lucy.app.data.prefs.CurrencyPair
import com.lucy.app.ui.components.CurrencyPickerSheet
import com.lucy.app.ui.components.Lucy2
import com.lucy.app.ui.components.Lucy2Header
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyLoadingState
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.decimalPrecisionLabel
import com.lucy.app.ui.components.lucyPillChipColors
import com.lucy.app.ui.components.lucyTonalFieldColors
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.tabular
import uniffi.lucy_core.CurrencyInfo
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

private enum class ActiveCurrencyPickerTarget {
    SOURCE,
    TARGET,
    PREFERRED_BASE,
    ADD_WATCHLIST,
}

private val PRESET_AMOUNTS = listOf("1", "10", "100", "1000")

@Composable
fun CurrencyExchangeScreen(
    viewModel: CurrencyExchangeViewModel = hiltViewModel(),
    onNavigateBack: (() -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshIfCacheExpired()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    CurrencyExchangeScreenContent(
        state = uiState,
        onAmountInputChange = viewModel::onAmountInputChange,
        onClearAmount = viewModel::onClearAmount,
        onSelectSourceCurrency = viewModel::setSourceCurrency,
        onSelectTargetCurrency = viewModel::setTargetCurrency,
        onSwapCurrencies = viewModel::swapSourceAndTarget,
        onSelectRecentPair = viewModel::selectRecentPair,
        onSelectPreferredBaseCurrency = viewModel::setPreferredBaseCurrency,
        onSelectWatchlistComparison = viewModel::selectWatchlistComparison,
        onAddWatchlistCurrency = viewModel::addWatchlistCurrency,
        onRemoveWatchlistCurrency = viewModel::removeWatchlistCurrency,
        onSelectHistoryRange = viewModel::onSelectHistoryRange,
        onRefreshRates = viewModel::refreshRates,
        onNavigateBack = onNavigateBack,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CurrencyExchangeScreenContent(
    state: CurrencyExchangeUiState,
    onAmountInputChange: (String) -> Unit,
    onClearAmount: () -> Unit,
    onSelectSourceCurrency: (String) -> Unit,
    onSelectTargetCurrency: (String) -> Unit,
    onSwapCurrencies: () -> Unit,
    onSelectRecentPair: (CurrencyPair) -> Unit,
    onSelectPreferredBaseCurrency: (String) -> Unit,
    onSelectWatchlistComparison: (String) -> Unit,
    onAddWatchlistCurrency: (String) -> Unit,
    onRemoveWatchlistCurrency: (String) -> Unit,
    onSelectHistoryRange: (HistoryRange) -> Unit,
    onRefreshRates: () -> Unit,
    onNavigateBack: (() -> Unit)? = null,
) {
    if (state.isLoading) {
        LucyLoadingState(message = "Preparing currencies and reference rates…")
        return
    }

    var pickerTarget by rememberSaveable { mutableStateOf<ActiveCurrencyPickerTarget?>(null) }
    var watchlistQuery by rememberSaveable { mutableStateOf("") }

    val infoByCode = remember(state.currencies) {
        state.currencies.associateBy { it.code }
    }
    val sourceInfo = infoByCode[state.sourceCurrency]
    val targetInfo = infoByCode[state.targetCurrency]
    val baseInfo = infoByCode[state.preferredBaseCurrency]

    val filteredWatchlist = remember(state.watchlistRows, watchlistQuery) {
        val needle = watchlistQuery.trim().lowercase(Locale.US)
        if (needle.isEmpty()) {
            state.watchlistRows
        } else {
            state.watchlistRows.filter { row ->
                row.currency.code.lowercase(Locale.US).contains(needle) ||
                    row.currency.name.lowercase(Locale.US).contains(needle) ||
                    row.currency.displaySymbol.lowercase(Locale.US).contains(needle)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("currency_exchange_list"),
        contentPadding = PaddingValues(
            horizontal = LucyDimens.ScreenHorizontal,
            vertical = LucyDimens.ScreenVertical,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Lucy2Header(
                title = "Currencies",
                subtitle = "Exchange rates & converter",
                onBack = onNavigateBack,
            )
        }

        // 1. Freshness & Timestamp Status Strip
        item {
            RateStatusBannerCard(
                ratesState = state.ratesState,
                isRefreshing = state.isRefreshing,
                timezoneId = state.timezoneId,
                onRefresh = onRefreshRates,
            )
        }

        // 2. Instant Currency Converter Hero Deck
        item {
            LucyHeroSurface(accentColor = MaterialTheme.colorScheme.primary) {
                LucySectionHeader(title = "Quick converter", subtitle = "Amounts use the latest available rate")

                // Source & Target Currency Selectors with Swap Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CurrencySelectorChipButton(
                        label = "From",
                        currency = sourceInfo,
                        fallbackCode = state.sourceCurrency,
                        onClick = { pickerTarget = ActiveCurrencyPickerTarget.SOURCE },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("converter_source_button"),
                    )

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    ) {
                        IconButton(
                            onClick = onSwapCurrencies,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("converter_swap_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = "Swap source and target currencies",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    CurrencySelectorChipButton(
                        label = "To",
                        currency = targetInfo,
                        fallbackCode = state.targetCurrency,
                        onClick = { pickerTarget = ActiveCurrencyPickerTarget.TARGET },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("converter_target_button"),
                    )
                }

                val sourceExponent = sourceInfo?.exponent?.toInt() ?: 2
                val sourceSymbol = sourceInfo?.displaySymbol ?: state.sourceCurrency
                OutlinedTextField(
                    value = state.amountInput,
                    onValueChange = onAmountInputChange,
                    label = { Text("Amount ($sourceSymbol · ${state.sourceCurrency})") },
                    supportingText = {
                        Text(
                            if (sourceExponent == 0) {
                                "${state.sourceCurrency} uses whole numbers (0 decimals)."
                            } else {
                                "Supports up to ${decimalPrecisionLabel(sourceExponent)}."
                            },
                        )
                    },
                    trailingIcon = {
                        if (state.amountInput.isNotEmpty()) {
                            IconButton(
                                onClick = onClearAmount,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("converter_clear_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear amount",
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    colors = lucyTonalFieldColors(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (sourceExponent == 0) KeyboardType.Number else KeyboardType.Decimal,
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("converter_amount_input"),
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PRESET_AMOUNTS.forEach { preset ->
                        FilterChip(
                            selected = state.amountInput.trim() == preset,
                            onClick = { onAmountInputChange(preset) },
                            shape = CircleShape,
                            colors = lucyPillChipColors(),
                            border = null,
                            label = { Text("$sourceSymbol $preset") },
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        )
                    }
                }

                ConversionResultBox(
                    state = state.conversionState,
                    sourceCurrency = state.sourceCurrency,
                    targetCurrency = state.targetCurrency,
                    isRatesLoading = state.ratesState is CurrencyRatesSectionState.Loading,
                )

                if (state.recentPairs.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Recent Pairs",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            state.recentPairs.forEach { pair ->
                                AssistChip(
                                    onClick = { onSelectRecentPair(pair) },
                                    shape = CircleShape,
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = LocalLucyTonalColors.current.containerLow,
                                    ),
                                    border = null,
                                    label = { Text("${pair.fromCode} → ${pair.toCode}") },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("recent_pair_${pair.fromCode}_${pair.toCode}"),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Real Historical Trend Card (when Frankfurter returns >= 2 real points)
        item {
            HistoricalMovementCard(
                sourceCurrency = state.sourceCurrency,
                targetCurrency = state.targetCurrency,
                range = state.historyRange,
                historyState = state.historyState,
                onSelectRange = onSelectHistoryRange,
            )
        }

        // 4. Preferred Base & Watchlist Exchange-Rate Table Controls
        item {
            LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LucySectionHeader(
                        title = "Watchlist",
                        subtitle = "Preferred base ${state.preferredBaseCurrency} · Ledger ${state.activeLedgerCurrency}",
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { pickerTarget = ActiveCurrencyPickerTarget.PREFERRED_BASE },
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("base_currency_selector_button"),
                        ) {
                            Text(
                                text = baseInfo?.let { "Base: ${it.code} (${it.displaySymbol})" }
                                    ?: "Base: ${state.preferredBaseCurrency}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = { pickerTarget = ActiveCurrencyPickerTarget.ADD_WATCHLIST },
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("watchlist_add_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Add",
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                    }

                    if (state.watchlistRows.isNotEmpty()) {
                        OutlinedTextField(
                            value = watchlistQuery,
                            onValueChange = { watchlistQuery = it },
                            placeholder = { Text("Filter comparison currencies…") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (watchlistQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { watchlistQuery = "" },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear comparison filter",
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            colors = lucyTonalFieldColors(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("watchlist_search_input"),
                        )
                    }
                }
            }
        }

        if (state.ratesState is CurrencyRatesSectionState.Ready) {
            if (filteredWatchlist.isEmpty()) {
                item {
                    LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = if (state.watchlistRows.isEmpty()) {
                                "No comparison currencies selected yet. Tap Add above to pin currencies."
                            } else {
                                "No comparison currencies match \"$watchlistQuery\"."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                item {
                    LucyGroupedSection {
                        filteredWatchlist.forEachIndexed { index, row ->
                            WatchlistCurrencyRow(
                                baseCurrency = state.preferredBaseCurrency,
                                row = row,
                                onSelectForConverter = { onSelectWatchlistComparison(row.currency.code) },
                                onRemove = { onRemoveWatchlistCurrency(row.currency.code) },
                            )
                            if (index < filteredWatchlist.lastIndex) {
                                LucyHairlineDivider(insetStart = 14.dp)
                            }
                        }
                    }
                }
            }
        } else if (state.ratesState is CurrencyRatesSectionState.Unavailable) {
            item {
                LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = "Comparison rates are unavailable until a snapshot for ${state.preferredBaseCurrency} or a cached fallback can be loaded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("watchlist_unavailable_message"),
                    )
                }
            }
        }

        // 5. Disclaimer & Provider Attribution Footer
        item {
            LucyGroupedSection(
                containerColor = LocalLucyTonalColors.current.containerLow,
                contentPadding = PaddingValues(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Reference Rates Notice",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Exchange rates are indicative reference mid-market rates and may differ from your bank or payment provider. Converting amounts here never changes your saved transactions, balances, or goals.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val attribution = (state.ratesState as? CurrencyRatesSectionState.Ready)?.snapshot?.providerName
                        ?: "ExchangeRate-API & Frankfurter (ECB)"
                    Text(
                        text = "Rate source: $attribution",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    val currentPickerTarget = pickerTarget
    if (currentPickerTarget != null) {
        val selectedCode = when (currentPickerTarget) {
            ActiveCurrencyPickerTarget.SOURCE -> state.sourceCurrency
            ActiveCurrencyPickerTarget.TARGET -> state.targetCurrency
            ActiveCurrencyPickerTarget.PREFERRED_BASE -> state.preferredBaseCurrency
            ActiveCurrencyPickerTarget.ADD_WATCHLIST -> ""
        }
        val excluded = if (currentPickerTarget == ActiveCurrencyPickerTarget.ADD_WATCHLIST) {
            (state.watchlistCurrencies + state.preferredBaseCurrency).toSet()
        } else {
            emptySet()
        }
        val title = when (currentPickerTarget) {
            ActiveCurrencyPickerTarget.SOURCE -> "Source Currency"
            ActiveCurrencyPickerTarget.TARGET -> "Destination Currency"
            ActiveCurrencyPickerTarget.PREFERRED_BASE -> "Preferred Base Currency"
            ActiveCurrencyPickerTarget.ADD_WATCHLIST -> "Add Comparison Currency"
        }
        CurrencyPickerSheet(
            title = title,
            subtitle = "Choose from ${state.currencies.size} ISO 4217 currencies",
            currencies = state.currencies,
            selectedCode = selectedCode,
            excludedCodes = excluded,
            onSelect = { info ->
                when (currentPickerTarget) {
                    ActiveCurrencyPickerTarget.SOURCE -> onSelectSourceCurrency(info.code)
                    ActiveCurrencyPickerTarget.TARGET -> onSelectTargetCurrency(info.code)
                    ActiveCurrencyPickerTarget.PREFERRED_BASE -> onSelectPreferredBaseCurrency(info.code)
                    ActiveCurrencyPickerTarget.ADD_WATCHLIST -> onAddWatchlistCurrency(info.code)
                }
                pickerTarget = null
            },
            onDismiss = { pickerTarget = null },
        )
    }
}

@Composable
private fun RateStatusBannerCard(
    ratesState: CurrencyRatesSectionState,
    isRefreshing: Boolean,
    timezoneId: String,
    onRefresh: () -> Unit,
) {
    val semanticColors = LocalLucySemanticColors.current
    val isAlert = (ratesState is CurrencyRatesSectionState.Ready &&
        (ratesState.snapshot.freshness == RateFreshnessState.STALE ||
            ratesState.snapshot.freshness == RateFreshnessState.UNAVAILABLE)) ||
        ratesState is CurrencyRatesSectionState.Unavailable

    LucyGroupedSection(
        modifier = Modifier.testTag("rate_status_card"),
        borderColor = if (isAlert) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else null,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isRefreshing || ratesState is CurrencyRatesSectionState.Loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (ratesState) {
                    CurrencyRatesSectionState.Loading -> {
                        Text(
                            text = "Fetching exchange rates…",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    is CurrencyRatesSectionState.Ready -> {
                        val snapshot = ratesState.snapshot
                        val (badgeLabel, badgeContainer, badgeContent) = when (snapshot.freshness) {
                            RateFreshnessState.LIVE -> Triple(
                                "Live Rates",
                                semanticColors.income.copy(alpha = 0.16f),
                                semanticColors.income,
                            )
                            RateFreshnessState.CACHED -> Triple(
                                "Cached Rates",
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            RateFreshnessState.OFFLINE_CACHED -> Triple(
                                "Offline · Cached",
                                semanticColors.warning.copy(alpha = 0.18f),
                                semanticColors.warning,
                            )
                            RateFreshnessState.STALE -> Triple(
                                "Stale Cache (>24h)",
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer,
                            )
                            RateFreshnessState.UNAVAILABLE -> Triple(
                                "Unavailable",
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LucyStatusTag(
                                    text = badgeLabel,
                                    containerColor = badgeContainer,
                                    contentColor = badgeContent,
                                )
                                Text(
                                    text = "Base ${snapshot.baseCurrency}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "Last fetched ${DateLabelFormatter.formatTimestamp(snapshot.fetchedAtMs, timezoneId)}",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (snapshot.providerUpdatedAtMs != null) {
                                Text(
                                    text = "Provider update ${DateLabelFormatter.formatTimestamp(snapshot.providerUpdatedAtMs, timezoneId)}",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    is CurrencyRatesSectionState.Unavailable -> {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (ratesState.isOffline) Icons.Outlined.CloudOff else Icons.Outlined.SyncProblem,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Column {
                                Text(
                                    text = if (ratesState.isOffline) "Offline · Rates Unavailable" else "Rates Unavailable",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = ratesState.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("currency_refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh exchange rates",
                    )
                }
            }

            if (ratesState is CurrencyRatesSectionState.Ready && !ratesState.snapshot.noticeMessage.isNullOrBlank()) {
                Text(
                    text = ratesState.snapshot.noticeMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ratesState.snapshot.freshness == RateFreshnessState.STALE) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun CurrencySelectorChipButton(
    label: String,
    currency: CurrencyInfo?,
    fallbackCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 58.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(LucyDimens.InputRadius),
        color = LocalLucyTonalColors.current.containerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = currency?.let { "${it.code} · ${it.displaySymbol}" } ?: fallbackCode,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = currency?.name ?: "Select currency",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ConversionResultBox(
    state: ConversionOutputState,
    sourceCurrency: String,
    targetCurrency: String,
    isRatesLoading: Boolean = false,
) {
    Surface(
        color = LocalLucyTonalColors.current.containerLow,
        shape = RoundedCornerShape(LucyDimens.InputRadius),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            when (state) {
                ConversionOutputState.Empty -> {
                    Text(
                        text = "Enter an amount in $sourceCurrency to convert to $targetCurrency.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("converter_result_text"),
                    )
                }
                ConversionOutputState.WaitingForRate -> {
                    Text(
                        text = if (isRatesLoading) {
                            "Loading exchange rate for $sourceCurrency → $targetCurrency…"
                        } else {
                            "Exchange rate for $sourceCurrency → $targetCurrency is currently unavailable."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("converter_result_text"),
                    )
                }
                is ConversionOutputState.Error -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("converter_error_text"),
                    )
                }
                is ConversionOutputState.Valid -> {
                    Text(
                        text = "${state.formattedSource} =",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = state.formattedConverted,
                        style = MaterialTheme.typography.headlineSmall.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("converter_result_text"),
                    )
                    Text(
                        text = "1 ${state.sourceCurrency} = ${state.unitRateDisplay} ${state.targetCurrency}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!state.inverseRateDisplay.isNullOrBlank()) {
                        Text(
                            text = "1 ${state.targetCurrency} = ${state.inverseRateDisplay} ${state.sourceCurrency}",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.isCrossRateDerived) {
                        Text(
                            text = "Cross-rate calculated from active reference snapshot.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoricalMovementCard(
    sourceCurrency: String,
    targetCurrency: String,
    range: HistoryRange,
    historyState: CurrencyHistorySectionState,
    onSelectRange: (HistoryRange) -> Unit,
) {
    LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LucySectionHeader(
                title = "Historical Movement ($sourceCurrency / $targetCurrency)",
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HistoryRange.entries.forEach { option ->
                    FilterChip(
                        selected = range == option,
                        onClick = { onSelectRange(option) },
                        shape = CircleShape,
                        colors = lucyPillChipColors(),
                        border = null,
                        label = { Text(option.label) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("history_range_${option.label}"),
                    )
                }
            }

            when (historyState) {
                CurrencyHistorySectionState.Loading -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Loading reference history…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is CurrencyHistorySectionState.Unavailable -> {
                    Text(
                        text = historyState.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("history_unavailable_message"),
                    )
                }
                is CurrencyHistorySectionState.Ready -> {
                    val points = historyState.result.points
                    if (points.size < 2) {
                        Text(
                            text = "Not enough historical points returned for $sourceCurrency/$targetCurrency.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        HistoricalRateLineChart(
                            points = points,
                            sourceCurrency = sourceCurrency,
                            targetCurrency = targetCurrency,
                        )
                        val seriesPrefix = if (historyState.result.isCached) {
                            "Cached ECB reference series via ${historyState.result.providerName}"
                        } else {
                            "Historical ECB reference series via ${historyState.result.providerName}"
                        }
                        Text(
                            text = seriesPrefix,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoricalRateLineChart(
    points: List<HistoricalRatePoint>,
    sourceCurrency: String,
    targetCurrency: String,
) {
    val parsedValues = remember(points) {
        points.mapNotNull { point ->
            runCatching { BigDecimal(point.rateDecimal) }.getOrNull()?.let { point to it }
        }
    }
    if (parsedValues.size < 2) {
        return
    }

    val minVal = parsedValues.minOf { it.second }
    val maxVal = parsedValues.maxOf { it.second }
    val span = maxVal.subtract(minVal)
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = LocalLucyTonalColors.current.hairline
    val firstPoint = parsedValues.first().first
    val lastPoint = parsedValues.last().first
    val chartDescription = "$sourceCurrency to $targetCurrency movement from " +
        "${DateLabelFormatter.formatReadableDate(firstPoint.dateIso)} " +
        "(${CurrencyFormatter.formatRateDisplay(firstPoint.rateDecimal)}) to " +
        "${DateLabelFormatter.formatReadableDate(lastPoint.dateIso)} " +
        "(${CurrencyFormatter.formatRateDisplay(lastPoint.rateDecimal)})."

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "High: ${CurrencyFormatter.formatRateDisplay(maxVal.toPlainString())}",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Low: ${CurrencyFormatter.formatRateDisplay(minVal.toPlainString())}",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .testTag("history_rate_chart")
                .semantics { contentDescription = chartDescription },
        ) {
            val w = size.width
            val h = size.height
            val padY = 10.dp.toPx()
            val usableH = (h - padY * 2f).coerceAtLeast(1f)

            drawLine(
                color = gridColor,
                start = Offset(0f, h * 0.5f),
                end = Offset(w, h * 0.5f),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = gridColor,
                start = Offset(0f, h - 1.dp.toPx()),
                end = Offset(w, h - 1.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
            )

            val coords = parsedValues.mapIndexed { idx, (_, value) ->
                val x = if (parsedValues.size == 1) w * 0.5f else w * idx.toFloat() / parsedValues.lastIndex.toFloat()
                val ratio = if (span.compareTo(BigDecimal.ZERO) == 0) {
                    0.5f
                } else {
                    value.subtract(minVal)
                        .divide(span, 6, RoundingMode.HALF_UP)
                        .toFloat()
                        .coerceIn(0f, 1f)
                }
                val y = h - padY - usableH * ratio
                Offset(x, y)
            }

            val linePath = Path().apply {
                coords.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, h)
                lineTo(coords.first().x, h)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.22f), lineColor.copy(alpha = 0.02f)),
                ),
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = DateLabelFormatter.formatReadableDate(firstPoint.dateIso),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = DateLabelFormatter.formatReadableDate(lastPoint.dateIso),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WatchlistCurrencyRow(
    baseCurrency: String,
    row: CurrencyRateRowUi,
    onSelectForConverter: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clickable(onClick = onSelectForConverter)
            .testTag("watchlist_row_${row.currency.code}")
            .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "${row.currency.code} · ${row.currency.name}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "1 $baseCurrency = ${row.unitRateDisplay} ${row.currency.code}",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = row.sampleConvertedFormatted,
                style = MaterialTheme.typography.titleMedium.tabular(),
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "per ${row.sampleBaseFormatted}",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .testTag("watchlist_remove_${row.currency.code}"),
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove ${row.currency.code} from comparison",
            )
        }
    }
}

