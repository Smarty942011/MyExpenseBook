package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CurrencyCode
import com.example.domain.CategorySpendSummary
import com.example.domain.FinancialEngine
import com.example.domain.MonthlyTrendPoint
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.FinanceTheme
import com.example.ui.theme.TabularNumberStyle
import java.util.Locale

@Composable
fun CashFlowBarChart(
    points: List<MonthlyTrendPoint>,
    currency: CurrencyCode,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return

    val ext = FinanceTheme.colors
    val incomeColor = ext.income
    val expenseColor = MaterialTheme.colorScheme.primary
    val gridColor = ext.border
    val highlightBg = ext.surfaceSubtle

    var selectedIndex by remember(points) { mutableIntStateOf(points.lastIndex) }
    val selected = points.getOrNull(selectedIndex) ?: points.last()
    val maxVal = remember(points) {
        points.maxOf { maxOf(it.incomeMinor, it.netExpenseMinor) }.coerceAtLeast(100L)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Interactive tooltip banner for selected month
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = ext.surfaceSubtle,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = FinancialEngine.formatMonthLabel(selected.monthKey),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "In ${FinancialEngine.formatCompactMinor(selected.incomeMinor, currency)}",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                        color = incomeColor
                    )
                    Text(
                        text = "Out ${FinancialEngine.formatCompactMinor(selected.netExpenseMinor, currency)}",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                        color = expenseColor
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Responsive Canvas Chart using DrawScope size
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
                .semantics { contentDescription = "Cash flow comparison bar chart" }
                .pointerInput(points) {
                    detectTapGestures { tapOffset ->
                        val slotWidth = size.width.toFloat() / points.size.coerceAtLeast(1)
                        val idx = (tapOffset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                        selectedIndex = idx
                    }
                }
        ) {
            val slotCount = points.size
            val slotWidth = size.width / slotCount
            val chartHeight = size.height - 8.dp.toPx()

            // Subtle horizontal reference gridlines
            for (step in 0..3) {
                val y = chartHeight * (step / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val barGap = 4.dp.toPx()
            val barWidth = ((slotWidth * 0.56f) - barGap).coerceIn(6.dp.toPx(), 18.dp.toPx()) / 2f
            val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

            points.forEachIndexed { idx, pt ->
                val centerX = slotWidth * idx + slotWidth / 2f
                if (idx == selectedIndex) {
                    drawRoundRect(
                        color = highlightBg,
                        topLeft = Offset(slotWidth * idx + 4.dp.toPx(), 0f),
                        size = Size(slotWidth - 8.dp.toPx(), chartHeight),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }

                val incRatio = (pt.incomeMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val expRatio = (pt.netExpenseMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)

                val incH = (incRatio * (chartHeight - 6.dp.toPx())).coerceAtLeast(if (pt.incomeMinor > 0) 4.dp.toPx() else 0f)
                val expH = (expRatio * (chartHeight - 6.dp.toPx())).coerceAtLeast(if (pt.netExpenseMinor > 0) 4.dp.toPx() else 0f)

                if (incH > 0f) {
                    drawRoundRect(
                        color = incomeColor.copy(alpha = if (idx == selectedIndex) 1f else 0.72f),
                        topLeft = Offset(centerX - barWidth - barGap / 2f, chartHeight - incH),
                        size = Size(barWidth, incH),
                        cornerRadius = corner
                    )
                }
                if (expH > 0f) {
                    drawRoundRect(
                        color = expenseColor.copy(alpha = if (idx == selectedIndex) 1f else 0.72f),
                        topLeft = Offset(centerX + barGap / 2f, chartHeight - expH),
                        size = Size(barWidth, expH),
                        cornerRadius = corner
                    )
                }
            }
        }

        // X-axis month labels (tappable)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            points.forEachIndexed { idx, pt ->
                val isSelected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { selectedIndex = idx }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pt.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else ext.textMuted,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendDot(color = incomeColor, label = "Income")
            ChartLegendDot(color = expenseColor, label = "Net Expense")
        }
    }
}

@Composable
fun CategoryDonutChart(
    categories: List<CategorySpendSummary>,
    totalNetExpenseMinor: Long,
    currency: CurrencyCode,
    onCategorySelected: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = FinanceTheme.colors
    if (categories.isEmpty() || totalNetExpenseMinor <= 0L) {
        Text(
            text = "No net expenses recorded in this period.",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textMuted,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }

    val topCategories = categories.take(6)
    val trackColor = ext.surfaceSubtle

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(132.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(132.dp)
                    .semantics { contentDescription = "Expense category donut breakdown" }
            ) {
                val strokeWidth = 18.dp.toPx()
                val diameter = minOf(size.width, size.height) - strokeWidth
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth)
                )

                var startAngle = -90f
                topCategories.forEachIndexed { idx, item ->
                    val sweep = ((item.netAmountMinor.toFloat() / totalNetExpenseMinor.toFloat()) * 360f)
                        .coerceAtLeast(2f)
                    drawArc(
                        color = ChartPalette[idx % ChartPalette.size],
                        startAngle = startAngle,
                        sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = FinancialEngine.formatCompactMinor(totalNetExpenseMinor, currency),
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${categories.size} cats",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textMuted
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            topCategories.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (onCategorySelected != null) Modifier.clickable { onCategorySelected(item.category) }
                            else Modifier
                        )
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(ChartPalette[idx % ChartPalette.size])
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${String.format(Locale.US, "%.0f", item.sharePercent)}%",
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                        color = ext.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = FinanceTheme.colors.textMuted
        )
    }
}
