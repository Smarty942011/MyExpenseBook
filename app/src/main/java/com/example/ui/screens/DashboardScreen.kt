package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FinancialTransaction
import com.example.data.model.QuickTemplate
import com.example.data.model.TxType
import com.example.domain.FinancialEngine
import com.example.domain.InsightTone
import com.example.domain.SavingsGoalProgress
import com.example.ui.components.AiQuotaPill
import com.example.ui.components.BudgetProgressRow
import com.example.ui.components.CashFlowBarChart
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GoalProgressRing
import com.example.ui.components.KpiBentoCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SurfaceCard
import com.example.ui.components.TransactionRowItem
import com.example.ui.components.accountTypeIcon
import com.example.ui.components.categoryIcon
import com.example.ui.theme.FinanceTheme
import com.example.ui.theme.HeroEmeraldAccent
import com.example.ui.theme.HeroGoldAccent
import com.example.ui.theme.HeroObsidianEnd
import com.example.ui.theme.HeroObsidianMid
import com.example.ui.theme.HeroObsidianStart
import com.example.ui.theme.HeroTextMuted
import com.example.ui.theme.HeroTextPrimary
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.FinanceDataBundle
import java.util.Locale

@Composable
fun DashboardScreen(
    bundle: FinanceDataBundle,
    aiRemainingToday: Int,
    aiDailyLimit: Int,
    aiMidnightCountdown: String,
    onQuickAdd: (TxType) -> Unit,
    onUseTemplate: (QuickTemplate) -> Unit,
    onAddTemplate: () -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onAddAccount: () -> Unit,
    onEditTransaction: (FinancialTransaction) -> Unit,
    onNavigateToLedger: (String?) -> Unit,
    onNavigateToBudgets: () -> Unit,
    onNavigateToGoals: () -> Unit,
    onAddGoal: () -> Unit,
    onContributeGoal: (SavingsGoalProgress) -> Unit,
    onLoadSampleData: () -> Unit,
    onOpenAiChat: (String?) -> Unit,
    onOpenRewards: () -> Unit,
    stealthBalanceBlur: Boolean = false,
    onToggleStealthBlur: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val dash = bundle.dashboard
    val currency = bundle.profile.currency
    val ext = FinanceTheme.colors
    val accountNameMap = bundle.accounts.associate { it.id to it.name }
    fun maskedOr(formatted: String): String = if (stealthBalanceBlur) "${currency.symbol}••••••" else formatted

    val recentMonthTx = bundle.transactions
        .filter { it.monthKey == dash.selectedMonth || it.occurredOn.startsWith(dash.selectedMonth) }
        .sortedWith(
            compareByDescending<FinancialTransaction> { it.occurredOn }
                .thenByDescending { it.createdAt?.seconds ?: 0L }
        )
        .take(5)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Signature Executive Metal Balance Card + Glassmorphic Quick Actions
        item(key = "hero_balance") {
            val netDelta = dash.monthNetSavingsMinor
            val netPositive = netDelta >= 0L
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = HeroObsidianStart,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(HeroObsidianStart, HeroObsidianMid, HeroObsidianEnd)
                            )
                        )
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        HeroEmeraldAccent.copy(alpha = 0.24f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.92f, size.height * 0.14f),
                                    radius = size.width * 0.58f
                                ),
                                radius = size.width * 0.58f,
                                center = Offset(size.width * 0.92f, size.height * 0.14f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        HeroGoldAccent.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.08f, size.height * 0.96f),
                                    radius = size.width * 0.48f
                                ),
                                radius = size.width * 0.48f,
                                center = Offset(size.width * 0.08f, size.height * 0.96f)
                            )
                        }
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = "TOTAL NET BALANCE",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                                color = HeroTextMuted
                            )
                            Text(
                                text = maskedOr(FinancialEngine.formatMinor(dash.totalBalanceMinor, currency)),
                                style = MaterialTheme.typography.displaySmall.merge(TabularNumberStyle).copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 33.sp
                                ),
                                color = HeroTextPrimary,
                                modifier = Modifier.testTag("total_balance_text")
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    text = if (stealthBalanceBlur) "Hidden" else "${FinancialEngine.formatMinor(netDelta, currency, signed = true)} net",
                                    containerColor = if (netPositive) HeroEmeraldAccent.copy(alpha = 0.2f) else Color(0xFFFB7185).copy(alpha = 0.22f),
                                    contentColor = if (netPositive) HeroEmeraldAccent else Color(0xFFFDA4AF)
                                )
                                Text(
                                    text = FinancialEngine.formatMonthLabel(dash.selectedMonth),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HeroTextMuted
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable { onToggleStealthBlur() }
                                    .testTag("dashboard_stealth_blur_toggle")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (stealthBalanceBlur) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (stealthBalanceBlur) "Show balances" else "Hide balances",
                                        tint = HeroTextPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            if (bundle.rewardWallet.isProPassActive()) {
                                StatusPill(
                                    text = "PRO",
                                    containerColor = HeroGoldAccent.copy(alpha = 0.24f),
                                    contentColor = HeroGoldAccent
                                )
                            }
                            StatusPill(
                                text = "${dash.accountBalances.size} accts",
                                containerColor = Color.White.copy(alpha = 0.11f),
                                contentColor = HeroTextPrimary
                            )
                        }
                    }

                    // 4 Glassmorphic Quick Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        QuickActionChip(
                            icon = Icons.Rounded.ArrowUpward,
                            label = "Expense",
                            tint = Color(0xFFFB7185),
                            onClick = { onQuickAdd(TxType.EXPENSE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_expense")
                        )
                        QuickActionChip(
                            icon = Icons.Rounded.ArrowDownward,
                            label = "Income",
                            tint = HeroEmeraldAccent,
                            onClick = { onQuickAdd(TxType.INCOME) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_income")
                        )
                        QuickActionChip(
                            icon = Icons.Rounded.SwapHoriz,
                            label = "Transfer",
                            tint = Color(0xFF60A5FA),
                            onClick = { onQuickAdd(TxType.TRANSFER) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_transfer")
                        )
                        QuickActionChip(
                            icon = Icons.Rounded.Replay,
                            label = "Refund",
                            tint = HeroGoldAccent,
                            onClick = { onQuickAdd(TxType.REFUND) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_refund")
                        )
                    }
                }
            }
        }

        // 1b. Quick-Add Templates Strip (1-tap prefilled entries)
        item(key = "quick_templates_strip") {
            val isUsingDefaults = bundle.templates.isEmpty()
            val displayTemplates = remember(bundle.templates, bundle.accounts, currency) {
                bundle.templates.ifEmpty { FinancialEngine.defaultQuickTemplates(bundle.accounts, currency) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Quick Templates",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TextButton(
                        onClick = onAddTemplate,
                        modifier = Modifier.testTag("dashboard_add_template_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("New")
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(displayTemplates, key = { it.id }) { tpl ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onUseTemplate(tpl) }
                                .testTag("quick_template_${tpl.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = categoryIcon(tpl.category, tpl.type),
                                    contentDescription = tpl.category,
                                    tint = if (tpl.type == TxType.INCOME) ext.income else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column {
                                    Text(
                                        text = tpl.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = FinancialEngine.formatCompactMinor(tpl.amountMinor, currency),
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = ext.textMuted
                                    )
                                }
                                if (!isUsingDefaults) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove template",
                                        tint = ext.textMuted,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .clickable { onDeleteTemplate(tpl.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. 2x2 Bento KPI Grid
        item(key = "kpi_grid") {
            val savRate = String.format(Locale.US, "%.0f%%", dash.savingsRatePercent)
            val budgetPct = if (dash.totalBudgetLimitMinor > 0L) {
                ((dash.totalBudgetSpentMinor.toDouble() / dash.totalBudgetLimitMinor.toDouble()) * 100.0).toInt()
            } else 0

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiBentoCard(
                        label = "Income",
                        value = maskedOr(FinancialEngine.formatMinor(dash.monthIncomeMinor, currency)),
                        subtitle = if (dash.comparison.incomeDeltaMinor != 0L && !stealthBalanceBlur) {
                            "${FinancialEngine.formatCompactMinor(dash.comparison.incomeDeltaMinor, currency)} vs prev"
                        } else FinancialEngine.formatMonthLabel(dash.selectedMonth),
                        accentColor = ext.income,
                        icon = Icons.Rounded.ArrowDownward,
                        iconContainerColor = ext.incomeSoft,
                        modifier = Modifier.weight(1f)
                    )
                    KpiBentoCard(
                        label = "Expenses",
                        value = maskedOr(FinancialEngine.formatMinor(dash.monthNetExpenseMinor, currency)),
                        subtitle = if (dash.monthRefundMinor > 0L && !stealthBalanceBlur) {
                            "After ${FinancialEngine.formatCompactMinor(dash.monthRefundMinor, currency)} refund"
                        } else "Net spend",
                        accentColor = ext.expense,
                        icon = Icons.Rounded.ArrowUpward,
                        iconContainerColor = ext.expenseSoft,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiBentoCard(
                        label = "Net Savings",
                        value = maskedOr(FinancialEngine.formatMinor(dash.monthNetSavingsMinor, currency, signed = true)),
                        subtitle = "Income minus spend",
                        accentColor = if (dash.monthNetSavingsMinor >= 0L) MaterialTheme.colorScheme.onSurface else ext.expense,
                        pillText = savRate,
                        pillContainer = if (dash.savingsRatePercent >= 20.0) ext.incomeSoft else ext.warningSoft,
                        pillContent = if (dash.savingsRatePercent >= 20.0) ext.income else ext.warning,
                        icon = Icons.Rounded.Savings,
                        iconContainerColor = if (dash.monthNetSavingsMinor >= 0L) ext.incomeSoft else ext.expenseSoft,
                        modifier = Modifier.weight(1f)
                    )
                    KpiBentoCard(
                        label = "Budget",
                        value = if (dash.totalBudgetLimitMinor > 0L) "$budgetPct%" else "No Caps",
                        subtitle = if (dash.totalBudgetLimitMinor > 0L) {
                            "${FinancialEngine.formatCompactMinor(dash.totalBudgetSpentMinor, currency)} / ${FinancialEngine.formatCompactMinor(dash.totalBudgetLimitMinor, currency)}"
                        } else "Set monthly caps",
                        accentColor = if (budgetPct > 100) ext.expense else MaterialTheme.colorScheme.primary,
                        icon = Icons.Rounded.PieChart,
                        iconContainerColor = if (budgetPct > 100) ext.expenseSoft else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2b. MyExpenseBook AI Coach Quick Entry Card
        item(key = "ai_coach_entry") {
            val aiLocked = aiRemainingToday <= 0
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
                shadowElevation = 1.5.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_ai_coach_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "MyExpenseBook AI",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "MyExpenseBook AI",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    AiQuotaPill(
                                        remainingToday = aiRemainingToday,
                                        dailyLimit = aiDailyLimit,
                                        midnightCountdown = if (aiLocked) aiMidnightCountdown else null
                                    )
                                }
                                Text(
                                    text = if (aiLocked) {
                                        "Resets at 12:00 AM (in $aiMidnightCountdown)"
                                    } else {
                                        "Low-token chat on your live ledger"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (aiLocked) ext.expense else ext.textMuted
                                )
                            }
                        }
                        if (aiLocked) {
                            TextButton(
                                onClick = onOpenRewards,
                                modifier = Modifier.testTag("dashboard_unlock_ai_button")
                            ) {
                                Text("Unlock +")
                            }
                        } else {
                            TextButton(
                                onClick = { onOpenAiChat(null) },
                                modifier = Modifier.testTag("dashboard_open_ai_button")
                            ) {
                                Text("Chat")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val quickItems = listOf(
                            "Summarize month" to "Summarize my month",
                            "Budget risks" to "Check my budget limits",
                            "Save more" to "How can I boost savings?"
                        )
                        quickItems.forEach { (label, prompt) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.surfaceSubtle,
                                border = BorderStroke(1.dp, ext.border),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !aiLocked) { onOpenAiChat(prompt) }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (aiLocked) ext.textMuted else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2c. Savings Goals Progress Rings Carousel
        item(key = "savings_goals_carousel") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Savings Goals",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onAddGoal,
                            modifier = Modifier.testTag("dashboard_add_goal_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Add")
                        }
                        if (bundle.goalProgressList.isNotEmpty()) {
                            TextButton(
                                onClick = onNavigateToGoals,
                                modifier = Modifier.testTag("dashboard_view_all_goals_button")
                            ) {
                                Text("View All")
                            }
                        }
                    }
                }

                if (bundle.goalProgressList.isEmpty()) {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Start a Savings Goal",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Track Emergency Fund, Travel, or Tech targets with progress rings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textMuted
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            OutlinedButton(
                                onClick = onAddGoal,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Create")
                            }
                        }
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(bundle.goalProgressList, key = { it.goal.id }) { gp ->
                            SurfaceCard(
                                modifier = Modifier
                                    .width(210.dp)
                                    .clickable { onContributeGoal(gp) }
                                    .testTag("dashboard_goal_${gp.goal.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        GoalProgressRing(
                                            percentComplete = gp.percentComplete,
                                            completed = gp.completed,
                                            size = 48.dp,
                                            strokeWidth = 5.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = gp.goal.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${FinancialEngine.formatCompactMinor(gp.goal.savedMinor, currency)} / ${FinancialEngine.formatCompactMinor(gp.goal.targetMinor, currency)}",
                                                style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                                                color = ext.textMuted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (gp.completed) "Completed" else "${FinancialEngine.formatCompactMinor(gp.remainingMinor, currency)} left",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                            color = if (gp.completed) ext.income else ext.textMuted
                                        )
                                        StatusPill(
                                            text = "+ Add",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Accounts Strip
        item(key = "accounts_strip") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Accounts",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = onAddAccount,
                        modifier = Modifier.testTag("add_account_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Account")
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(dash.accountBalances, key = { it.account.id }) { item ->
                        SurfaceCard(modifier = Modifier.width(172.dp)) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = accountTypeIcon(item.account.type),
                                        contentDescription = item.account.type.label,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    StatusPill(
                                        text = item.account.type.name,
                                        containerColor = ext.surfaceSubtle,
                                        contentColor = ext.textMuted
                                    )
                                }
                                Text(
                                    text = item.account.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = maskedOr(FinancialEngine.formatMinor(item.currentBalanceMinor, currency)),
                                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                    color = if (item.currentBalanceMinor >= 0L) MaterialTheme.colorScheme.onSurface else ext.expense,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // First-run onboarding empty state when no transactions exist yet
        if (bundle.transactions.isEmpty()) {
            item(key = "empty_onboarding") {
                EmptyStatePanel(
                    icon = Icons.Rounded.AutoGraph,
                    title = "Your ledger is ready",
                    description = "Record your first expense or income above, or load a sample multi-month ledger to explore charts and budgets right away.",
                    primaryLabel = "Add First Entry",
                    onPrimaryClick = { onQuickAdd(TxType.EXPENSE) },
                    secondaryLabel = "Load Sample Data",
                    onSecondaryClick = onLoadSampleData
                )
            }
        } else {
            // 4. Interactive 6-Month Cash Flow Bar Chart
            item(key = "cashflow_chart") {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("6-Month Cash Flow", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Tap any month bar to inspect figures",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textMuted
                                )
                            }
                        }
                        CashFlowBarChart(points = dash.sixMonthTrend, currency = currency)
                    }
                }
            }

            // 5. Category Breakdown Donut Chart
            item(key = "category_donut") {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Expense Breakdown", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Tap a category to filter transactions",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textMuted
                                )
                            }
                        }
                        CategoryDonutChart(
                            categories = dash.categoryBreakdown,
                            totalNetExpenseMinor = dash.monthNetExpenseMinor,
                            currency = currency,
                            onCategorySelected = { cat -> onNavigateToLedger(cat) }
                        )
                    }
                }
            }
        }

        // 6. Budget Overview (if budgets exist or quick CTA)
        item(key = "budget_overview") {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Budget Overview", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = onNavigateToBudgets) {
                            Text("Manage")
                        }
                    }
                    if (dash.budgetProgressList.isEmpty()) {
                        Text(
                            text = "No monthly caps set for ${FinancialEngine.formatMonthLabel(dash.selectedMonth)}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.textMuted
                        )
                    } else {
                        dash.budgetProgressList.take(4).forEachIndexed { index, progress ->
                            BudgetProgressRow(progress = progress, currency = currency)
                            if (index < dash.budgetProgressList.take(4).lastIndex) {
                                HorizontalDivider(color = ext.border)
                            }
                        }
                    }
                }
            }
        }

        // 7. Data-Driven Financial Insights
        if (dash.insights.isNotEmpty() && bundle.profile.budgetAlertsEnabled) {
            item(key = "insights_card") {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Financial Insights", style = MaterialTheme.typography.titleMedium)
                        dash.insights.forEach { insight ->
                            val dotColor = when (insight.tone) {
                                InsightTone.POSITIVE -> ext.income
                                InsightTone.WARNING -> ext.warning
                                InsightTone.NEGATIVE -> ext.expense
                                InsightTone.NEUTRAL -> MaterialTheme.colorScheme.primary
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ext.surfaceSubtle)
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 5.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = insight.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = insight.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. Recent Transactions
        if (recentMonthTx.isNotEmpty()) {
            item(key = "recent_transactions") {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recent Transactions", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { onNavigateToLedger(null) }) {
                                Text("View All")
                            }
                        }
                        recentMonthTx.forEachIndexed { idx, tx ->
                            TransactionRowItem(
                                tx = tx,
                                currency = currency,
                                accountName = accountNameMap[tx.accountId] ?: "Account",
                                toAccountName = accountNameMap[tx.toAccountId],
                                onEdit = { onEditTransaction(tx) }
                            )
                            if (idx < recentMonthTx.lastIndex) {
                                HorizontalDivider(
                                    color = ext.border,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(17.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = HeroTextPrimary,
                maxLines = 1
            )
        }
    }
}
