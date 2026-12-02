package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AccountType
import com.example.data.model.BudgetStatus
import com.example.data.model.CurrencyCode
import com.example.data.model.FinancialTransaction
import com.example.data.model.TxType
import com.example.domain.BudgetProgress
import com.example.domain.FinancialEngine
import com.example.ui.theme.FinanceTheme
import com.example.ui.theme.TabularNumberStyle
import java.util.Locale

fun categoryIcon(category: String, txType: TxType = TxType.EXPENSE): ImageVector {
    if (txType == TxType.TRANSFER) return Icons.Rounded.SwapHoriz
    if (txType == TxType.REFUND) return Icons.Rounded.Replay
    return when (category.lowercase(Locale.US)) {
        "housing", "rent" -> Icons.Rounded.Home
        "groceries" -> Icons.Rounded.ShoppingCart
        "dining", "food" -> Icons.Rounded.Restaurant
        "transport", "commute" -> Icons.Rounded.DirectionsCar
        "utilities" -> Icons.Rounded.ElectricBolt
        "shopping" -> Icons.Rounded.ShoppingBag
        "health", "medical" -> Icons.Rounded.LocalHospital
        "entertainment" -> Icons.Rounded.Movie
        "education" -> Icons.Rounded.School
        "travel" -> Icons.Rounded.Flight
        "subscriptions" -> Icons.Rounded.Subscriptions
        "salary", "freelance", "business" -> Icons.Rounded.WorkOutline
        "investments", "dividends" -> Icons.AutoMirrored.Rounded.TrendingUp
        else -> Icons.AutoMirrored.Rounded.ReceiptLong
    }
}

fun accountTypeIcon(type: AccountType): ImageVector = when (type) {
    AccountType.BANK -> Icons.Rounded.AccountBalance
    AccountType.UPI -> Icons.Rounded.AccountBalanceWallet
    AccountType.CASH -> Icons.Rounded.Payments
    AccountType.CREDIT -> Icons.Rounded.CreditCard
}

@Composable
fun MonthSelectorPill(
    monthKey: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FinanceTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.border),
        shadowElevation = 1.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
        ) {
            IconButton(
                onClick = onPrevious,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("month_prev_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous month",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = FinancialEngine.formatMonthLabel(monthKey),
                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("month_next_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next month",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.9.dp, FinanceTheme.colors.border),
        shadowElevation = 1.5.dp,
        tonalElevation = 0.5.dp
    ) {
        content()
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .padding(horizontal = 9.dp, vertical = 3.5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun KpiBentoCard(
    label: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    pillText: String? = null,
    pillContainer: Color = FinanceTheme.colors.surfaceSubtle,
    pillContent: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    icon: ImageVector? = null,
    iconContainerColor: Color = accentColor.copy(alpha = 0.12f),
    modifier: Modifier = Modifier
) {
    SurfaceCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(iconContainerColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (pillText != null) {
                    Spacer(Modifier.width(4.dp))
                    StatusPill(text = pillText, containerColor = pillContainer, contentColor = pillContent)
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle).copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                ),
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = FinanceTheme.colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun categoryTintColor(category: String): Color = when (category.lowercase(Locale.US)) {
    "housing", "rent" -> Color(0xFF4F46E5)
    "groceries" -> Color(0xFF059669)
    "dining", "food" -> Color(0xFFD97706)
    "transport", "commute" -> Color(0xFF2563EB)
    "utilities" -> Color(0xFF0891B2)
    "shopping" -> Color(0xFFE11D48)
    "health", "medical" -> Color(0xFF0D9488)
    "entertainment" -> Color(0xFF7C3AED)
    "education" -> Color(0xFF0284C7)
    "travel" -> Color(0xFFEA580C)
    "subscriptions" -> Color(0xFF9333EA)
    else -> Color(0xFF047857)
}

@Composable
fun TransactionRowItem(
    tx: FinancialTransaction,
    currency: CurrencyCode,
    accountName: String,
    toAccountName: String?,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = FinanceTheme.colors
    val catAccent = categoryTintColor(tx.category)
    val (badgeBg, badgeFg, amtColor, signPrefix) = when (tx.type) {
        TxType.INCOME -> Quad(ext.incomeSoft, ext.income, ext.income, "+")
        TxType.REFUND -> Quad(ext.incomeSoft, ext.income, ext.income, "+")
        TxType.TRANSFER -> Quad(ext.transferSoft, ext.transfer, ext.transfer, "")
        TxType.EXPENSE -> Quad(catAccent.copy(alpha = 0.12f), catAccent, MaterialTheme.colorScheme.onSurface, "-")
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = categoryIcon(tx.category, tx.type),
                contentDescription = tx.category,
                tint = badgeFg,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tx.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = buildString {
                append(tx.category)
                append(" · ")
                if (tx.type == TxType.TRANSFER && !toAccountName.isNullOrBlank()) {
                    append("$accountName → $toAccountName")
                } else {
                    append(accountName)
                }
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = ext.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (tx.notes.isNotBlank()) {
                Text(
                    text = tx.notes,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "$signPrefix${FinancialEngine.formatMinor(tx.amountMinor, currency)}",
                style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                color = amtColor,
                maxLines = 1
            )
            Text(
                text = tx.occurredOn,
                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                color = ext.textMuted
            )
        }
        if (onDuplicate != null) {
            Spacer(Modifier.width(2.dp))
            IconButton(
                onClick = onDuplicate,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("tx_duplicate_${tx.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Duplicate transaction",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        if (onDelete != null) {
            IconButton(
                onClick = onEdit,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit transaction",
                    tint = ext.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete transaction",
                    tint = ext.expense,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
fun BudgetProgressRow(
    progress: BudgetProgress,
    currency: CurrencyCode,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = FinanceTheme.colors
    val (barColor, pillBg, pillFg, statusLabel) = when (progress.status) {
        BudgetStatus.EXCEEDED -> Quad(ext.expense, ext.expenseSoft, ext.expense, "Exceeded")
        BudgetStatus.WARNING -> Quad(ext.warning, ext.warningSoft, ext.warning, "Near Cap")
        BudgetStatus.HEALTHY -> Quad(ext.income, ext.incomeSoft, ext.income, "On Track")
    }
    val targetFraction = (progress.percentUsed.toFloat() / 100f).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 350),
        label = "budget_bar"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = progress.budget.category,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                StatusPill(
                    text = "${String.format(Locale.US, "%.0f", progress.percentUsed)}% · $statusLabel",
                    containerColor = pillBg,
                    contentColor = pillFg
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete budget",
                        tint = ext.expense,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(ext.surfaceSubtle)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction)
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(barColor.copy(alpha = 0.78f), barColor)
                        )
                    )
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${FinancialEngine.formatMinor(progress.spentMinor, currency)} of ${FinancialEngine.formatMinor(progress.budget.limitMinor, currency)}",
                style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (progress.remainingMinor >= 0L) {
                    "${FinancialEngine.formatMinor(progress.remainingMinor, currency)} left"
                } else {
                    "${FinancialEngine.formatMinor(-progress.remainingMinor, currency)} over"
                },
                style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                color = if (progress.remainingMinor >= 0L) ext.textMuted else ext.expense
            )
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    description: String,
    primaryLabel: String? = null,
    onPrimaryClick: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    SurfaceCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = FinanceTheme.colors.textMuted
            )
            if (primaryLabel != null && onPrimaryClick != null) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onPrimaryClick,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(primaryLabel)
                    }
                    if (secondaryLabel != null && onSecondaryClick != null) {
                        OutlinedButton(
                            onClick = onSecondaryClick,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(secondaryLabel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ErrorStateBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    val ext = FinanceTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ext.expenseSoft,
        border = BorderStroke(1.dp, ext.expense.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Error",
                tint = ext.expense
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.expense
            )
        }
    }
}

@Composable
fun GoalProgressRing(
    percentComplete: Double,
    completed: Boolean,
    size: Dp = 64.dp,
    strokeWidth: Dp = 6.dp,
    modifier: Modifier = Modifier
) {
    val ext = FinanceTheme.colors
    val targetSweep = (percentComplete.toFloat() / 100f).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "goal_ring_sweep"
    )
    val ringColor = if (completed) ext.income else MaterialTheme.colorScheme.primary
    val trackColor = ext.surfaceSubtle

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        if (completed) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Goal completed",
                tint = ext.income,
                modifier = Modifier.size(size * 0.38f)
            )
        } else {
            Text(
                text = "${percentComplete.toInt().coerceIn(0, 99)}%",
                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle).copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (size >= 60.dp) 13.sp else 11.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun AiQuotaPill(
    remainingToday: Int,
    dailyLimit: Int,
    midnightCountdown: String? = null,
    modifier: Modifier = Modifier
) {
    val ext = FinanceTheme.colors
    val isLocked = remainingToday <= 0
    val isLow = remainingToday in 1..3
    val (bg, fg) = when {
        isLocked -> ext.expenseSoft to ext.expense
        isLow -> ext.warningSoft to ext.warning
        else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    val label = when {
        isLocked && !midnightCountdown.isNullOrBlank() -> "0/$dailyLimit · $midnightCountdown"
        isLocked -> "0/$dailyLimit locked"
        else -> "$remainingToday/$dailyLimit left"
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (isLocked) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Daily limit reached",
                tint = fg,
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
