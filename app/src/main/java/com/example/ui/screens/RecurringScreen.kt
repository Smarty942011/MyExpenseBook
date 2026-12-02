package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.TxType
import com.example.domain.FinancialEngine
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.SurfaceCard
import com.example.ui.theme.FinanceTheme
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.FinanceDataBundle

@Composable
fun RecurringScreen(
    bundle: FinanceDataBundle,
    onAddRecurring: () -> Unit,
    onApplyDueForMonth: () -> Unit,
    onDeleteRecurring: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FinanceTheme.colors
    val currency = bundle.profile.currency
    val monthKey = bundle.dashboard.selectedMonth
    val accountNameMap = bundle.accounts.associate { it.id to it.name }
    val dueCount = bundle.recurring.count { it.lastAppliedMonth != monthKey }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "recurring_header") {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Recurring Schedules", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Automate monthly rent, subscriptions, or salary entries with duplicate-safe one-tap posting for ${FinancialEngine.formatMonthLabel(monthKey)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onApplyDueForMonth,
                            enabled = dueCount > 0,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("apply_recurring_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (dueCount > 0) "Post $dueCount Due" else "All Posted")
                        }
                        OutlinedButton(
                            onClick = onAddRecurring,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_recurring_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Rule")
                        }
                    }
                }
            }
        }

        if (bundle.recurring.isEmpty()) {
            item(key = "empty_recurring") {
                EmptyStatePanel(
                    icon = Icons.Rounded.EventRepeat,
                    title = "No recurring bills yet",
                    description = "Schedule rent, utilities, subscriptions, or monthly salary once and post them accurately every month.",
                    primaryLabel = "Add Recurring Rule",
                    onPrimaryClick = onAddRecurring
                )
            }
        } else {
            item(key = "recurring_list") {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        bundle.recurring.forEachIndexed { idx, rule ->
                            val isPosted = rule.lastAppliedMonth == monthKey
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = rule.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        StatusPill(
                                            text = if (isPosted) "Posted" else "Due Day ${rule.dayOfMonth}",
                                            containerColor = if (isPosted) ext.incomeSoft else ext.warningSoft,
                                            contentColor = if (isPosted) ext.income else ext.warning
                                        )
                                    }
                                    Text(
                                        text = "${rule.category} · ${accountNameMap[rule.accountId] ?: "Account"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textMuted
                                    )
                                }
                                Text(
                                    text = "${if (rule.type == TxType.INCOME) "+" else "-"}${FinancialEngine.formatMinor(rule.amountMinor, currency)}",
                                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                    color = if (rule.type == TxType.INCOME) ext.income else MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(onClick = { onDeleteRecurring(rule.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete recurring rule",
                                        tint = ext.expense
                                    )
                                }
                            }
                            if (idx < bundle.recurring.lastIndex) {
                                HorizontalDivider(color = ext.border)
                            }
                        }
                    }
                }
            }
        }
    }
}
