package com.lucy.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lucy.app.core.analytics.CategorySpendSlice
import com.lucy.app.core.analytics.DailyBarPoint
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.tabular
import uniffi.lucy_core.CurrencyInfo
import java.math.BigDecimal
import java.math.RoundingMode

private data class PreparedDonutSlice(
    val slice: CategorySpendSlice,
    val color: Color,
    val pctText: String,
    val startAngle: Float,
    val sweepAngle: Float,
)

private data class PreparedDailyBars(
    val maxMinor: Long,
    val peakFormatted: String,
    val chartDesc: String,
    val incomeRatios: FloatArray,
    val expenseRatios: FloatArray,
)

@Composable
fun CategoryDonutChart(
    slices: List<CategorySpendSlice>,
    totalExpenseMinor: Long,
    currency: String,
    currencies: List<CurrencyInfo>,
    modifier: Modifier = Modifier,
) {
    val trackColor = LocalLucyTonalColors.current.containerMid
    val totalFormatted = remember(totalExpenseMinor, currency, currencies) {
        CurrencyFormatter.formatMinor(totalExpenseMinor, currency, currencies)
    }
    val preparedSlices = remember(slices) {
        var startAngle = -90f
        val gapDegrees = if (slices.size > 1) 1.5f else 0f
        slices.mapIndexed { index, slice ->
            val isLast = index == slices.lastIndex
            val rawSweep = if (isLast) {
                (270f - startAngle).coerceAtLeast(0f)
            } else {
                360f * (slice.shareBps.coerceIn(0, 10_000) / 10_000f)
            }
            val sweep = (rawSweep - gapDegrees).coerceAtLeast(if (rawSweep > 0f) 1f else 0f)
            val currentStart = startAngle
            startAngle += rawSweep
            PreparedDonutSlice(
                slice = slice,
                color = GoalStyleCatalog.parseHexColor(slice.colorHex),
                pctText = BigDecimal.valueOf(slice.shareBps.toLong())
                    .movePointLeft(2)
                    .setScale(1, RoundingMode.HALF_UP)
                    .toPlainString(),
                startAngle = currentStart,
                sweepAngle = sweep,
            )
        }
    }
    val summaryDescription = if (slices.isEmpty() || totalExpenseMinor <= 0L) {
        "No expenses recorded for this period."
    } else {
        "Spending breakdown totaling $totalFormatted across ${slices.size} groups."
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = summaryDescription
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(156.dp)) {
                val strokeStyle = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Butt)
                if (preparedSlices.isEmpty() || totalExpenseMinor <= 0L) {
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = strokeStyle,
                    )
                } else {
                    for (prepared in preparedSlices) {
                        if (prepared.sweepAngle > 0f) {
                            drawArc(
                                color = prepared.color,
                                startAngle = prepared.startAngle,
                                sweepAngle = prepared.sweepAngle,
                                useCenter = false,
                                style = strokeStyle,
                            )
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Total Spent",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = totalFormatted,
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            preparedSlices.forEachIndexed { index, prepared ->
                val slice = prepared.slice
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(prepared.color),
                        )
                        Text(text = slice.icon)
                        Text(
                            text = slice.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "${CurrencyFormatter.formatMinor(slice.totalMinor, currency, currencies)} · ${prepared.pctText}%",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (index < preparedSlices.lastIndex) {
                    LucyHairlineDivider()
                }
            }
        }
    }
}

@Composable
fun DailyCashflowBarChart(
    points: List<DailyBarPoint>,
    currency: String,
    currencies: List<CurrencyInfo>,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalLucySemanticColors.current
    val gridColor = LocalLucyTonalColors.current.hairline
    val prepared = remember(points, currency, currencies) {
        val maxMinor = points.maxOfOrNull { maxOf(it.incomeMinor, it.expenseMinor) }?.coerceAtLeast(1L) ?: 1L
        val maxBd = BigDecimal.valueOf(maxMinor)
        val hasPositive = points.any { it.incomeMinor > 0L || it.expenseMinor > 0L }
        val totalIncome = points.sumOf { it.incomeMinor }
        val totalExpense = points.sumOf { it.expenseMinor }
        val incomeRatios = FloatArray(points.size) { idx ->
            if (points[idx].incomeMinor <= 0L) 0f
            else BigDecimal.valueOf(points[idx].incomeMinor).divide(maxBd, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
        }
        val expenseRatios = FloatArray(points.size) { idx ->
            if (points[idx].expenseMinor <= 0L) 0f
            else BigDecimal.valueOf(points[idx].expenseMinor).divide(maxBd, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
        }
        PreparedDailyBars(
            maxMinor = maxMinor,
            peakFormatted = CurrencyFormatter.formatMinor(if (hasPositive) maxMinor else 0L, currency, currencies),
            chartDesc = "7-day cashflow: income ${CurrencyFormatter.formatMinor(totalIncome, currency, currencies)}, " +
                "expenses ${CurrencyFormatter.formatMinor(totalExpense, currency, currencies)}.",
            incomeRatios = incomeRatios,
            expenseRatios = expenseRatios,
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ChartLegendDot(color = semanticColors.income, label = "Income")
                ChartLegendDot(color = semanticColors.expense, label = "Expenses")
            }
            Text(
                text = "Peak: ${prepared.peakFormatted}",
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .semantics { contentDescription = prepared.chartDesc },
        ) {
            val w = size.width
            val h = size.height
            val slotCount = points.size.coerceAtLeast(1)
            val slotWidth = w / slotCount
            val barWidth = (slotWidth * 0.28f).coerceAtLeast(6f)
            val gap = (slotWidth * 0.08f).coerceAtLeast(2f)
            val barCorner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            val minBarH = 4.dp.toPx()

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
                strokeWidth = 1.5.dp.toPx(),
            )

            for (idx in points.indices) {
                val point = points[idx]
                val centerX = slotWidth * idx + slotWidth * 0.5f
                val incomeHeight = if (point.incomeMinor > 0L) (h * 0.9f * prepared.incomeRatios[idx]).coerceAtLeast(minBarH) else 0f
                val expenseHeight = if (point.expenseMinor > 0L) (h * 0.9f * prepared.expenseRatios[idx]).coerceAtLeast(minBarH) else 0f

                if (incomeHeight > 0f) {
                    drawRoundRect(
                        color = semanticColors.income,
                        topLeft = Offset(centerX - gap * 0.5f - barWidth, h - incomeHeight),
                        size = Size(barWidth, incomeHeight),
                        cornerRadius = barCorner,
                    )
                }
                if (expenseHeight > 0f) {
                    drawRoundRect(
                        color = semanticColors.expense,
                        topLeft = Offset(centerX + gap * 0.5f, h - expenseHeight),
                        size = Size(barWidth, expenseHeight),
                        cornerRadius = barCorner,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            points.forEach { point ->
                Text(
                    text = point.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ChartLegendDot(
    color: Color,
    label: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
