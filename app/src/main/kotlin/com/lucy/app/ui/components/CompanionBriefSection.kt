package com.lucy.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lucy.app.core.analytics.CompanionInsightItem
import com.lucy.app.core.analytics.CompanionNavigationTarget
import com.lucy.app.core.analytics.CompanionStatementKind
import com.lucy.app.core.analytics.FinancialCompanionBrief
import com.lucy.app.ui.theme.LocalLucySemanticColors

@Composable
fun CompanionStatementKindBadge(
    kind: CompanionStatementKind,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalLucySemanticColors.current
    val (container, content) = when (kind) {
        CompanionStatementKind.FACT ->
            semanticColors.income.copy(alpha = 0.14f) to semanticColors.income
        CompanionStatementKind.ESTIMATE ->
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f) to MaterialTheme.colorScheme.tertiary
        CompanionStatementKind.SUGGESTION ->
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) to MaterialTheme.colorScheme.primary
    }
    LucyStatusTag(
        text = kind.badgeLabel,
        containerColor = container,
        contentColor = content,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FinancialCompanionBriefDetails(
    brief: FinancialCompanionBrief,
    maxItems: Int = 4,
    onAction: (CompanionNavigationTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleItems = brief.items.take(maxItems.coerceAtLeast(1))
    val hasGaps = !brief.dataGapsNote.isNullOrBlank()
    if (visibleItems.isEmpty() && !hasGaps) return

    LucyGroupedSection(
        modifier = modifier
            .fillMaxWidth()
            .testTag("financial_companion_brief_details"),
        contentPadding = PaddingValues(LucyDimens.CardPadding),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            visibleItems.forEachIndexed { index, item ->
                if (index > 0) {
                    LucyHairlineDivider()
                }
                CompanionInsightRow(
                    item = item,
                    onAction = onAction,
                )
            }
            if (hasGaps) {
                if (visibleItems.isNotEmpty()) {
                    LucyHairlineDivider()
                }
                Text(
                    text = "Data note: ${brief.dataGapsNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("companion_data_gaps_note"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompanionInsightRow(
    item: CompanionInsightItem,
    onAction: (CompanionNavigationTarget) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("companion_item_${item.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CompanionStatementKindBadge(kind = item.statementKind)
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
        Text(
            text = item.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val actionLabel = item.actionLabel
        val actionTarget = item.actionTarget
        if (!actionLabel.isNullOrBlank() && actionTarget != null) {
            Row(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onAction(actionTarget) },
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(LucyDimens.InputRadius),
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
