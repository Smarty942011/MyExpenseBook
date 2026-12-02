package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PieChartOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.FinancialEngine
import com.example.domain.SavingsGoalProgress
import com.example.ui.components.BudgetProgressRow
import com.example.ui.components.CashFlowBarChart
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GoalProgressRing
import com.example.ui.components.KpiBentoCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SurfaceCard
import com.example.ui.theme.FinanceTheme
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.FinanceDataBundle
import java.util.Locale

@Composable
fun BudgetsReportsScreen(
    bundle: FinanceDataBundle,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onAddBudget: () -> Unit,
    onDeleteBudget: (String) -> Unit,
    onAddGoal: () -> Unit,
    onContributeGoal: (SavingsGoalProgress) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    var reportPeriod by rememberSaveable { mutableIntStateOf(0) } // 0 = Monthly, 1 = Yearly
    var pendingDeleteGoal by remember { mutableStateOf<SavingsGoalProgress?>(null) }

    val dash = bundle.dashboard
    val currency = bundle.profile.currency
    val ext = FinanceTheme.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "segment_switch") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                    modifier = Modifier.testTag("tab_budgets")
                ) {
                    Text("Budgets", maxLines = 1)
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                    modifier = Modifier.testTag("tab_goals")
                ) {
                    Text("Goals", maxLines = 1)
                }
                SegmentedButton(
                    selected = selectedTab == 2,
                    onClick = { onSelectTab(2) },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                    modifier = Modifier.testTag("tab_reports")
                ) {
                    Text("Reports", maxLines = 1)
                }
            }
        }

        if (selectedTab == 0) {
            // Budget Summary KPIs
            item(key = "budget_summary") {
                val remaining = dash.totalBudgetLimitMinor - dash.totalBudgetSpentMinor
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiBentoCard(
                        label = "Total Allocated",
                        value = FinancialEngine.formatMinor(dash.totalBudgetLimitMinor, currency),
                        subtitle = "${dash.budgetProgressList.size} category caps",
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    KpiBentoCard(
                        label = if (remaining >= 0L) "Remaining" else "Over Budget",
                        value = FinancialEngine.formatMinor(kotlin.math.abs(remaining), currency),
                        subtitle = "Net spend: ${FinancialEngine.formatCompactMinor(dash.totalBudgetSpentMinor, currency)}",
                        accentColor = if (remaining >= 0L) ext.income else ext.expense,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "budget_header_cta") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Caps for ${FinancialEngine.formatMonthLabel(dash.selectedMonth)}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Button(
                        onClick = onAddBudget,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("add_budget_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Set Budget")
                    }
                }
            }

            if (dash.budgetProgressList.isEmpty()) {
                item(key = "empty_budgets") {
                    EmptyStatePanel(
                        icon = Icons.Rounded.PieChartOutline,
                        title = "No budgets set for this month",
                        description = "Create category spending limits to track progress, catch overspending early, and keep refunds automatically credited back.",
                        primaryLabel = "Create First Budget",
                        onPrimaryClick = onAddBudget
                    )
                }
            } else {
                item(key = "budget_list_card") {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            dash.budgetProgressList.forEachIndexed { idx, progress ->
                                BudgetProgressRow(
                                    progress = progress,
                                    currency = currency,
                                    onDelete = { onDeleteBudget(progress.budget.id) }
                                )
                                if (idx < dash.budgetProgressList.lastIndex) {
                                    HorizontalDivider(color = ext.border)
                                }
                            }
                        }
                    }
                }
            }
        } else if (selectedTab == 1) {
            // Savings Goals Tab
            val goalsList = bundle.goalProgressList
            val totalSaved = goalsList.sumOf { it.goal.savedMinor }
            val totalTarget = goalsList.sumOf { it.goal.targetMinor }
            val completedCount = goalsList.count { it.completed }
            val overallPct = if (totalTarget > 0L) ((totalSaved.toDouble() / totalTarget.toDouble()) * 100.0).toInt().coerceIn(0, 100) else 0

            item(key = "goals_summary") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiBentoCard(
                        label = "Total Saved",
                        value = FinancialEngine.formatMinor(totalSaved, currency),
                        subtitle = "of ${FinancialEngine.formatCompactMinor(totalTarget, currency)} target",
                        accentColor = ext.income,
                        modifier = Modifier.weight(1f)
                    )
                    KpiBentoCard(
                        label = "Overall Progress",
                        value = if (goalsList.isEmpty()) "0%" else "$overallPct%",
                        subtitle = "$completedCount of ${goalsList.size} reached",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "goals_header_cta") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Savings Goals",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Button(
                        onClick = onAddGoal,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("add_goal_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Goal")
                    }
                }
            }

            if (goalsList.isEmpty()) {
                item(key = "empty_goals") {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Flag,
                        title = "No savings goals yet",
                        description = "Track milestones like an Emergency Fund, Vacation, or New Laptop with live progress rings and monthly saving pace.",
                        primaryLabel = "Create First Goal",
                        onPrimaryClick = onAddGoal
                    )
                }
            } else {
                items(goalsList, key = { it.goal.id }) { gp ->
                    SurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goal_card_${gp.goal.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                GoalProgressRing(
                                    percentComplete = gp.percentComplete,
                                    completed = gp.completed,
                                    size = 66.dp,
                                    strokeWidth = 6.dp
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = gp.goal.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (gp.completed) {
                                            StatusPill(
                                                text = "Reached",
                                                containerColor = ext.incomeSoft,
                                                contentColor = ext.income
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${FinancialEngine.formatMinor(gp.goal.savedMinor, currency)} / ${FinancialEngine.formatMinor(gp.goal.targetMinor, currency)}",
                                        style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val subLine = buildString {
                                        append(gp.goal.category)
                                        if (gp.goal.targetDate.isNotBlank()) {
                                            append(" · Target ${gp.goal.targetDate}")
                                        }
                                        if (!gp.completed && gp.suggestedMonthlyMinor != null) {
                                            append(" · ${FinancialEngine.formatCompactMinor(gp.suggestedMonthlyMinor, currency)}/mo")
                                        }
                                    }
                                    Text(
                                        text = subLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (gp.completed) {
                                        "Target achieved!"
                                    } else {
                                        "${FinancialEngine.formatMinor(gp.remainingMinor, currency)} to go"
                                    },
                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                    color = if (gp.completed) ext.income else ext.textMuted
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onContributeGoal(gp) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("goal_contribute_${gp.goal.id}")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Contribute", style = MaterialTheme.typography.labelMedium)
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteGoal = gp },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete goal",
                                            tint = ext.expense,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Reports & Analytics Tab
            item(key = "report_period_toggle") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = reportPeriod == 0,
                        onClick = { reportPeriod = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Monthly (${FinancialEngine.formatMonthLabel(dash.selectedMonth)})")
                    }
                    SegmentedButton(
                        selected = reportPeriod == 1,
                        onClick = { reportPeriod = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("Yearly (${dash.selectedMonth.take(4)})")
                    }
                }
            }

            item(key = "report_kpis") {
                val income = if (reportPeriod == 0) dash.monthIncomeMinor else dash.yearlyIncomeMinor
                val expense = if (reportPeriod == 0) dash.monthNetExpenseMinor else dash.yearlyNetExpenseMinor
                val net = income - expense
                val rate = if (income > 0L) (net.toDouble() / income.toDouble()) * 100.0 else 0.0

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiBentoCard(
                            label = if (reportPeriod == 0) "Month Income" else "Year Income",
                            value = FinancialEngine.formatMinor(income, currency),
                            subtitle = "Total inflows",
                            accentColor = ext.income,
                            modifier = Modifier.weight(1f)
                        )
                        KpiBentoCard(
                            label = if (reportPeriod == 0) "Month Net Spend" else "Year Net Spend",
                            value = FinancialEngine.formatMinor(expense, currency),
                            subtitle = "Expenses net of refunds",
                            accentColor = ext.expense,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    KpiBentoCard(
                        label = if (reportPeriod == 0) "Monthly Net Cash Flow" else "Annual Net Cash Flow",
                        value = FinancialEngine.formatMinor(net, currency, signed = true),
                        subtitle = "Savings rate: ${String.format(Locale.US, "%.1f%%", rate)}",
                        accentColor = if (net >= 0L) ext.income else ext.expense,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "report_trend_chart") {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (reportPeriod == 0) "6-Month Income vs Expenses" else "${dash.selectedMonth.take(4)} Monthly Cash Flow",
                            style = MaterialTheme.typography.titleMedium
                        )
                        CashFlowBarChart(
                            points = if (reportPeriod == 0) dash.sixMonthTrend else dash.yearlyTrend,
                            currency = currency
                        )
                    }
                }
            }

            item(key = "report_category_table") {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Category Breakdown (${FinancialEngine.formatMonthLabel(dash.selectedMonth)})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        CategoryDonutChart(
                            categories = dash.categoryBreakdown,
                            totalNetExpenseMinor = dash.monthNetExpenseMinor,
                            currency = currency
                        )
                        if (dash.categoryBreakdown.isNotEmpty()) {
                            HorizontalDivider(color = ext.border)
                            dash.categoryBreakdown.forEach { cat ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = cat.category,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = String.format(Locale.US, "%.1f%%", cat.sharePercent),
                                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                                            color = ext.textMuted
                                        )
                                        Text(
                                            text = FinancialEngine.formatMinor(cat.netAmountMinor, currency),
                                            style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "report_export_card") {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Export Financial Reports", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Download formula-sanitized CSV ledgers for spreadsheets or complete JSON backups.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onExportCsv,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_csv_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export CSV")
                            }
                            OutlinedButton(
                                onClick = onExportJson,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_json_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("JSON Backup")
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteGoal?.let { gp ->
        AlertDialog(
            onDismissRequest = { pendingDeleteGoal = null },
            title = { Text("Delete Savings Goal?") },
            text = {
                Text("Remove \"${gp.goal.name}\" from your savings goals tracker? Your account balances and ledger transactions will not be affected.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGoal(gp.goal.id)
                        pendingDeleteGoal = null
                    }
                ) {
                    Text("Delete", color = ext.expense)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteGoal = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
