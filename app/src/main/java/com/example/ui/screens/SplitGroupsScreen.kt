package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CurrencyCode
import com.example.data.model.SplitExpense
import com.example.data.model.SplitGroup
import com.example.data.model.SplitGroupCategories
import com.example.domain.FinancialEngine
import com.example.domain.GroupSplitSummary
import com.example.domain.SplitExpenseEngine
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.SurfaceCard
import com.example.ui.theme.FinanceTheme
import com.example.ui.theme.HeroEmeraldAccent
import com.example.ui.theme.HeroGoldAccent
import com.example.ui.theme.HeroObsidianEnd
import com.example.ui.theme.HeroObsidianMid
import com.example.ui.theme.HeroObsidianStart
import com.example.ui.theme.HeroTextMuted
import com.example.ui.theme.HeroTextPrimary
import com.example.ui.theme.TabularNumberStyle

/**
 * Full-screen Splitwise-style Expense Splitter & Group Khata.
 * Supports unlimited friends/trip/flatmate expenses, exact minor-unit remainder splitting,
 * greedy minimum-transfer settlements, and 1-tap WhatsApp / Share Sheet settlement export.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitGroupsScreen(
    groups: List<SplitGroup>,
    expenses: List<SplitExpense>,
    currency: CurrencyCode,
    isProActive: Boolean,
    isBusy: Boolean,
    onCreateGroup: (name: String, category: String, membersCsv: String, onCreated: (String) -> Unit, onError: (String) -> Unit) -> Unit,
    onAddExpense: (groupId: String, title: String, amountMajor: String, paidBy: String, participants: List<String>, notes: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onToggleGroupSettled: (groupId: String, settled: Boolean) -> Unit,
    onDeleteExpense: (expenseId: String) -> Unit,
    onDeleteGroup: (groupId: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = FinanceTheme.colors

    var selectedGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }

    val selectedGroup = remember(groups, selectedGroupId) {
        groups.firstOrNull { it.id == selectedGroupId }
    }
    val selectedSummary = remember(selectedGroup, expenses) {
        selectedGroup?.let { SplitExpenseEngine.computeGroupSummary(it, expenses) }
    }

    BackHandler {
        if (selectedGroup != null) {
            selectedGroupId = null
        } else {
            onClose()
        }
    }

    val activeCount = groups.count { !it.settled }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (selectedGroup != null) selectedGroupId = null else onClose()
                            },
                            modifier = Modifier.testTag("split_groups_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = selectedGroup?.name ?: "Group Expense Splitter",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (selectedGroup != null) {
                                    "${selectedGroup.category} · ${selectedGroup.members.size} members"
                                } else if (isProActive) {
                                    "Pro Pass · Unlimited Active Split Groups"
                                } else {
                                    "1 Active Group Free · Extra Groups via Pro or 2 Credits"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (selectedSummary != null) {
                            IconButton(
                                onClick = {
                                    val shareText = SplitExpenseEngine.buildSettlementShareText(selectedSummary, currency)
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "${selectedSummary.group.name} Settlement")
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Group Settlement"))
                                },
                                modifier = Modifier.testTag("split_group_share_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share settlement")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                HorizontalDivider(color = ext.border)
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (selectedGroup != null) showAddExpenseDialog = true else showCreateGroupDialog = true
                },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(if (selectedGroup != null) "Add Split" else "New Group") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag(if (selectedGroup != null) "fab_add_split_expense" else "fab_create_split_group")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (selectedSummary != null) {
                SplitGroupDetailContent(
                    summary = selectedSummary,
                    currency = currency,
                    onShare = {
                        val shareText = SplitExpenseEngine.buildSettlementShareText(selectedSummary, currency)
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Group Settlement"))
                    },
                    onToggleSettled = { onToggleGroupSettled(selectedSummary.group.id, !selectedSummary.group.settled) },
                    onDeleteExpense = onDeleteExpense,
                    onDeleteGroup = {
                        val id = selectedSummary.group.id
                        selectedGroupId = null
                        onDeleteGroup(id)
                    }
                )
            } else {
                SplitGroupsListContent(
                    groups = groups,
                    expenses = expenses,
                    activeCount = activeCount,
                    currency = currency,
                    onSelectGroup = { selectedGroupId = it.id },
                    onCreateGroup = { showCreateGroupDialog = true }
                )
            }
        }
    }

    if (showCreateGroupDialog) {
        CreateSplitGroupDialog(
            isBusy = isBusy,
            needsUnlock = activeCount >= 1 && !isProActive,
            onDismiss = { showCreateGroupDialog = false },
            onCreate = { name, category, membersCsv, onErr ->
                onCreateGroup(name, category, membersCsv, { newId ->
                    showCreateGroupDialog = false
                    selectedGroupId = newId
                }, onErr)
            }
        )
    }

    if (showAddExpenseDialog && selectedGroup != null) {
        AddSplitExpenseDialog(
            group = selectedGroup,
            currency = currency,
            isBusy = isBusy,
            onDismiss = { showAddExpenseDialog = false },
            onSave = { title, amountMajor, paidBy, participants, notes, onErr ->
                onAddExpense(selectedGroup.id, title, amountMajor, paidBy, participants, notes, {
                    showAddExpenseDialog = false
                }, onErr)
            }
        )
    }
}

@Composable
private fun SplitGroupsListContent(
    groups: List<SplitGroup>,
    expenses: List<SplitExpense>,
    activeCount: Int,
    currency: CurrencyCode,
    onSelectGroup: (SplitGroup) -> Unit,
    onCreateGroup: () -> Unit
) {
    val ext = FinanceTheme.colors
    val totalVolume = remember(expenses) { expenses.sumOf { it.amountMinor } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "split_hero") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = HeroObsidianStart,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(HeroObsidianStart, HeroObsidianMid, HeroObsidianEnd)))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TOTAL GROUP SPEND",
                            style = MaterialTheme.typography.labelSmall,
                            color = HeroTextMuted
                        )
                        StatusPill(
                            text = "$activeCount Active",
                            containerColor = HeroEmeraldAccent.copy(alpha = 0.22f),
                            contentColor = HeroEmeraldAccent
                        )
                    }
                    Text(
                        text = FinancialEngine.formatMinor(totalVolume, currency),
                        style = MaterialTheme.typography.headlineMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                        color = HeroTextPrimary
                    )
                    Text(
                        text = "Split trip bills, flatmate rent, or dinners evenly—auto-calculates who owes whom with minimum transfers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = HeroTextMuted
                    )
                }
            }
        }

        if (groups.isEmpty()) {
            item(key = "split_empty") {
                EmptyStatePanel(
                    icon = Icons.Rounded.Groups,
                    title = "No split groups yet",
                    description = "Create a group for your next Goa trip, flatmates, or team dinner to split expenses fairly and share 1-tap WhatsApp settlements.",
                    primaryLabel = "Create First Group (Free)",
                    onPrimaryClick = onCreateGroup
                )
            }
        } else {
            items(groups, key = { it.id }) { group ->
                val summary = remember(group, expenses) {
                    SplitExpenseEngine.computeGroupSummary(group, expenses)
                }
                SurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectGroup(group) }
                        .testTag("split_group_card_${group.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${group.category} · ${group.members.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            StatusPill(
                                text = if (group.settled) "Settled" else "${summary.simplifiedTransfers.size} Due",
                                containerColor = if (group.settled || summary.simplifiedTransfers.isEmpty()) ext.incomeSoft else ext.warningSoft,
                                contentColor = if (group.settled || summary.simplifiedTransfers.isEmpty()) ext.income else ext.warning
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${summary.expenses.size} expense${if (summary.expenses.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textMuted
                            )
                            Text(
                                text = FinancialEngine.formatMinor(summary.totalSpendMinor, currency),
                                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitGroupDetailContent(
    summary: GroupSplitSummary,
    currency: CurrencyCode,
    onShare: () -> Unit,
    onToggleSettled: () -> Unit,
    onDeleteExpense: (String) -> Unit,
    onDeleteGroup: () -> Unit
) {
    val ext = FinanceTheme.colors
    var confirmDeleteGroup by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Group Totals & Actions
        item(key = "detail_hero") {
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
                            Text("Total Group Spend", style = MaterialTheme.typography.labelMedium, color = ext.textMuted)
                            Text(
                                text = FinancialEngine.formatMinor(summary.totalSpendMinor, currency),
                                style = MaterialTheme.typography.headlineSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        StatusPill(
                            text = if (summary.group.settled) "Settled" else "Active",
                            containerColor = if (summary.group.settled) ext.incomeSoft else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (summary.group.settled) ext.income else MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onShare,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Summary")
                        }
                        OutlinedButton(
                            onClick = onToggleSettled,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (summary.group.settled) "Reopen" else "Mark Settled")
                        }
                    }
                }
            }
        }

        // 2. Simplified Minimum-Transfer Settlements
        item(key = "settlements_card") {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Who Owes Whom (Simplified)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    if (summary.simplifiedTransfers.isEmpty()) {
                        Text(
                            text = "Everyone is all settled up! Add an expense to calculate splits automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.income
                        )
                    } else {
                        summary.simplifiedTransfers.forEach { t ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.surfaceSubtle,
                                border = BorderStroke(1.dp, ext.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(t.fromMember, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = "pays",
                                            tint = ext.textMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(t.toMember, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = ext.income)
                                    }
                                    Text(
                                        text = FinancialEngine.formatMinor(t.amountMinor, currency),
                                        style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Per-Member Net Balances
        item(key = "balances_card") {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Member Balances", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    summary.memberBalances.forEach { mb ->
                        val positive = mb.netMinor >= 0L
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(mb.member, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    text = "Paid ${FinancialEngine.formatCompactMinor(mb.totalPaidMinor, currency)} · Share ${FinancialEngine.formatCompactMinor(mb.totalShareMinor, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textMuted
                                )
                            }
                            Text(
                                text = when {
                                    mb.netMinor > 0L -> "+${FinancialEngine.formatMinor(mb.netMinor, currency)}"
                                    mb.netMinor < 0L -> FinancialEngine.formatMinor(mb.netMinor, currency)
                                    else -> "Settled"
                                },
                                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                color = when {
                                    mb.netMinor > 0L -> ext.income
                                    mb.netMinor < 0L -> ext.expense
                                    else -> ext.textMuted
                                }
                            )
                        }
                        HorizontalDivider(color = ext.border.copy(alpha = 0.6f))
                    }
                }
            }
        }

        // 4. Shared Expenses List
        item(key = "expenses_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Shared Expenses (${summary.expenses.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                TextButton(onClick = { confirmDeleteGroup = true }) {
                    Text("Delete Group", color = ext.expense)
                }
            }
        }

        if (summary.expenses.isEmpty()) {
            item(key = "no_group_expenses") {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No expenses in this group yet. Tap \"+ Add Split\" below to log a bill.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(summary.expenses, key = { it.id }) { exp ->
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Receipt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(exp.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                text = "Paid by ${exp.paidBy} · Split ${exp.participants.size} ways · ${exp.occurredOn}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textMuted
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = FinancialEngine.formatMinor(exp.amountMinor, currency),
                                style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold)
                            )
                            IconButton(
                                onClick = { onDeleteExpense(exp.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete expense", tint = ext.textMuted, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDeleteGroup) {
        AlertDialog(
            onDismissRequest = { confirmDeleteGroup = false },
            title = { Text("Delete Split Group?") },
            text = { Text("This permanently deletes '${summary.group.name}' and all ${summary.expenses.size} shared expenses inside it.") },
            confirmButton = {
                Button(onClick = { confirmDeleteGroup = false; onDeleteGroup() }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteGroup = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateSplitGroupDialog(
    isBusy: Boolean,
    needsUnlock: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, (String) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(SplitGroupCategories.presets.first()) }
    var membersCsv by remember { mutableStateOf("You, Rohan, Priya") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Create Split Group") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (needsUnlock) {
                    Text(
                        text = "You already have 1 free active group. Creating an extra active group uses Pro Pass (Free) or 2 Reward Credits.",
                        style = MaterialTheme.typography.labelSmall,
                        color = FinanceTheme.colors.warning
                    )
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = FinanceTheme.colors.expense)
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Group Name") },
                    placeholder = { Text("e.g., Goa Trip or Flat 402") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("split_group_name_input")
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SplitGroupCategories.presets.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = membersCsv,
                    onValueChange = { membersCsv = it; errorMsg = null },
                    label = { Text("Members (comma-separated)") },
                    placeholder = { Text("You, Aarav, Neha") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("split_group_members_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, category, membersCsv) { errorMsg = it } },
                enabled = !isBusy,
                modifier = Modifier.testTag("split_group_create_submit")
            ) {
                Text(if (isBusy) "Creating..." else "Create Group")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddSplitExpenseDialog(
    group: SplitGroup,
    currency: CurrencyCode,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, List<String>, String, (String) -> Unit) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var paidBy by remember { mutableStateOf(group.members.firstOrNull().orEmpty()) }
    var selectedParticipants by remember { mutableStateOf(group.members.toSet()) }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Add Shared Expense") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = FinanceTheme.colors.expense)
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("What was it for?") },
                    placeholder = { Text("e.g., Hotel, Dinner, Cab") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("split_expense_title_input")
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; errorMsg = null },
                    label = { Text("Total Amount (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("split_expense_amount_input")
                )
                Text("Paid By", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    group.members.forEach { member ->
                        FilterChip(
                            selected = paidBy == member,
                            onClick = { paidBy = member },
                            label = { Text(member) }
                        )
                    }
                }
                Text("Split Equally Between", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    group.members.forEach { member ->
                        val included = member in selectedParticipants
                        FilterChip(
                            selected = included,
                            onClick = {
                                selectedParticipants = if (included) selectedParticipants - member else selectedParticipants + member
                                errorMsg = null
                            },
                            label = { Text(member) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, amount, paidBy, selectedParticipants.toList(), notes) { errorMsg = it }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("split_expense_save_button")
            ) {
                Text(if (isBusy) "Saving..." else "Add Split")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
        }
    )
}
