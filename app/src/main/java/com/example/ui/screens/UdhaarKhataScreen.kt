package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.data.model.BookScope
import com.example.data.model.CurrencyCode
import com.example.data.model.KhataDirection
import com.example.data.model.KhataEntry
import com.example.data.model.KhataStatus
import com.example.domain.FinancialEngine
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.SurfaceCard
import com.example.ui.theme.FinanceTheme
import com.example.ui.theme.HeroEmeraldAccent
import com.example.ui.theme.HeroObsidianEnd
import com.example.ui.theme.HeroObsidianMid
import com.example.ui.theme.HeroObsidianStart
import com.example.ui.theme.HeroTextMuted
import com.example.ui.theme.HeroTextPrimary
import com.example.ui.theme.TabularNumberStyle

private enum class KhataFilter(val label: String) {
    ALL("All"),
    LENT("To Receive"),
    BORROWED("To Pay"),
    BUSINESS("Business"),
    PERSONAL("Personal"),
    OPEN_ONLY("Open Only")
}

/**
 * Full-screen Personal & Business Udhaar (Lent / Borrowed) Party Khata Ledger.
 * Features partial/full settlements with optional auto-posting into the main Ledger
 * and 1-tap WhatsApp / Share Sheet payment reminders (zero contacts permission required).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UdhaarKhataScreen(
    entries: List<KhataEntry>,
    currency: CurrencyCode,
    isBusy: Boolean,
    onAddEntry: (
        partyName: String,
        phoneLabel: String,
        direction: KhataDirection,
        bookScope: BookScope,
        amountMajor: String,
        dueDate: String,
        notes: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onSettleEntry: (
        entry: KhataEntry,
        amountMajor: String,
        alsoRecordInLedger: Boolean,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val ext = FinanceTheme.colors

    var activeFilter by rememberSaveable { mutableStateOf(KhataFilter.ALL) }
    var showAddDialog by remember { mutableStateOf(false) }
    var settlingEntry by remember { mutableStateOf<KhataEntry?>(null) }

    val openEntries = remember(entries) { entries.filter { it.khataStatus != KhataStatus.SETTLED } }
    val totalToReceive = remember(openEntries) {
        openEntries.filter { it.khataDirection == KhataDirection.LENT }.sumOf { it.remainingMinor }
    }
    val totalToPay = remember(openEntries) {
        openEntries.filter { it.khataDirection == KhataDirection.BORROWED }.sumOf { it.remainingMinor }
    }
    val filteredEntries = remember(entries, activeFilter) {
        when (activeFilter) {
            KhataFilter.ALL -> entries
            KhataFilter.LENT -> entries.filter { it.khataDirection == KhataDirection.LENT }
            KhataFilter.BORROWED -> entries.filter { it.khataDirection == KhataDirection.BORROWED }
            KhataFilter.BUSINESS -> entries.filter { it.scope == BookScope.BUSINESS }
            KhataFilter.PERSONAL -> entries.filter { it.scope == BookScope.PERSONAL }
            KhataFilter.OPEN_ONLY -> entries.filter { it.khataStatus != KhataStatus.SETTLED }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("khata_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "Udhaar & Business Khata",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Personal & Business party balances · Cloud synced",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textMuted
                            )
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
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Add Udhaar") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("fab_add_khata")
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Khata Net Summary Hero
                item(key = "khata_hero") {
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
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            val netKhata = totalToReceive - totalToPay
                            Text(
                                text = "NET KHATA POSITION",
                                style = MaterialTheme.typography.labelSmall,
                                color = HeroTextMuted
                            )
                            Text(
                                text = FinancialEngine.formatMinor(netKhata, currency, signed = true),
                                style = MaterialTheme.typography.headlineMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                color = if (netKhata >= 0L) HeroEmeraldAccent else Color(0xFFFDA4AF)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = HeroEmeraldAccent.copy(alpha = 0.14f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("To Receive (Lent)", style = MaterialTheme.typography.labelSmall, color = HeroTextMuted)
                                        Text(
                                            text = FinancialEngine.formatMinor(totalToReceive, currency),
                                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                            color = HeroEmeraldAccent
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFFFB7185).copy(alpha = 0.16f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("To Pay (Borrowed)", style = MaterialTheme.typography.labelSmall, color = HeroTextMuted)
                                        Text(
                                            text = FinancialEngine.formatMinor(totalToPay, currency),
                                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFFFDA4AF)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Filter Chips
                item(key = "khata_filters") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(KhataFilter.entries) { filter ->
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = { Text(filter.label) }
                            )
                        }
                    }
                }

                // 3. Party Ledger Cards
                if (filteredEntries.isEmpty()) {
                    item(key = "khata_empty") {
                        EmptyStatePanel(
                            icon = Icons.Rounded.AccountBalance,
                            title = if (entries.isEmpty()) "Your Khata is clean" else "No matching records",
                            description = "Track money lent to friends or business client invoices, record partial settlements, and send polite 1-tap WhatsApp reminders.",
                            primaryLabel = "Add Udhaar Entry",
                            onPrimaryClick = { showAddDialog = true }
                        )
                    }
                } else {
                    items(filteredEntries, key = { it.id }) { entry ->
                        val isLent = entry.khataDirection == KhataDirection.LENT
                        val isSettled = entry.khataStatus == KhataStatus.SETTLED
                        val accent = if (isLent) ext.income else ext.expense
                        val soft = if (isLent) ext.incomeSoft else ext.expenseSoft
                        val progress = if (entry.amountMinor > 0L) {
                            (entry.settledMinor.toFloat() / entry.amountMinor.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(15.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = entry.partyName,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            StatusPill(
                                                text = entry.scope.label,
                                                containerColor = if (entry.scope == BookScope.BUSINESS) ext.transferSoft else ext.surfaceSubtle,
                                                contentColor = if (entry.scope == BookScope.BUSINESS) ext.transfer else ext.textMuted
                                            )
                                        }
                                        val meta = buildList {
                                            add(if (isLent) "You Gave" else "You Took")
                                            if (entry.dueDate.isNotBlank()) add("Due ${entry.dueDate}")
                                            if (entry.phoneLabel.isNotBlank()) add(entry.phoneLabel)
                                        }.joinToString(" · ")
                                        Text(meta, style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = FinancialEngine.formatMinor(
                                                if (isSettled) entry.amountMinor else entry.remainingMinor,
                                                currency
                                            ),
                                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                            color = if (isSettled) ext.textMuted else accent
                                        )
                                        StatusPill(
                                            text = entry.khataStatus.label,
                                            containerColor = if (isSettled) ext.incomeSoft else soft,
                                            contentColor = if (isSettled) ext.income else accent
                                        )
                                    }
                                }

                                if (entry.notes.isNotBlank()) {
                                    Text(entry.notes, style = MaterialTheme.typography.bodySmall, color = ext.textMuted)
                                }

                                if (entry.settledMinor > 0L && !isSettled) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            color = accent,
                                            trackColor = soft,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                        )
                                        Text(
                                            text = "Settled ${FinancialEngine.formatMinor(entry.settledMinor, currency)} of ${FinancialEngine.formatMinor(entry.amountMinor, currency)}",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                            color = ext.textMuted
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!isSettled) {
                                        Button(
                                            onClick = { settlingEntry = entry },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("khata_settle_${entry.id}")
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Settle")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val amtStr = FinancialEngine.formatMinor(entry.remainingMinor, currency)
                                                val reminderText = if (isLent) {
                                                    "Hi ${entry.partyName}, friendly reminder regarding the pending balance of $amtStr" +
                                                        (if (entry.dueDate.isNotBlank()) " (due ${entry.dueDate})" else "") +
                                                        (if (entry.notes.isNotBlank()) " for ${entry.notes}" else "") +
                                                        ". Sent via MyExpenseBook."
                                                } else {
                                                    "Hi ${entry.partyName}, confirming my pending payable balance of $amtStr" +
                                                        (if (entry.notes.isNotBlank()) " for ${entry.notes}" else "") +
                                                        ". Tracked via MyExpenseBook."
                                                }
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, reminderText)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Send Payment Reminder"))
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Remind")
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                    IconButton(onClick = { onDeleteEntry(entry.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete entry", tint = ext.textMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddKhataEntryDialog(
            currency = currency,
            isBusy = isBusy,
            onDismiss = { showAddDialog = false },
            onSave = { party, phone, dir, scope, amt, due, notes, onErr ->
                onAddEntry(party, phone, dir, scope, amt, due, notes, { showAddDialog = false }, onErr)
            }
        )
    }

    val activeSettle = settlingEntry
    if (activeSettle != null) {
        SettleKhataDialog(
            entry = activeSettle,
            currency = currency,
            isBusy = isBusy,
            onDismiss = { settlingEntry = null },
            onConfirm = { amountMajor, postToLedger, onErr ->
                onSettleEntry(activeSettle, amountMajor, postToLedger, { settlingEntry = null }, onErr)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddKhataEntryDialog(
    currency: CurrencyCode,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, KhataDirection, BookScope, String, String, String, (String) -> Unit) -> Unit
) {
    var partyName by remember { mutableStateOf("") }
    var phoneLabel by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(KhataDirection.LENT) }
    var scope by remember { mutableStateOf(BookScope.PERSONAL) }
    var amount by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("New Udhaar / Khata Record") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = FinanceTheme.colors.expense)
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    KhataDirection.entries.forEachIndexed { idx, dir ->
                        SegmentedButton(
                            selected = direction == dir,
                            onClick = { direction = dir },
                            shape = SegmentedButtonDefaults.itemShape(idx, KhataDirection.entries.size)
                        ) {
                            Text(if (dir == KhataDirection.LENT) "You Gave" else "You Took", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    BookScope.entries.forEachIndexed { idx, sc ->
                        SegmentedButton(
                            selected = scope == sc,
                            onClick = { scope = sc },
                            shape = SegmentedButtonDefaults.itemShape(idx, BookScope.entries.size)
                        ) {
                            Text(sc.label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                OutlinedTextField(
                    value = partyName,
                    onValueChange = { partyName = it; errorMsg = null },
                    label = { Text("Person / Client Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("khata_party_input")
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; errorMsg = null },
                    label = { Text("Amount (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("khata_amount_input")
                )
                OutlinedTextField(
                    value = phoneLabel,
                    onValueChange = { phoneLabel = it },
                    label = { Text("Phone / Tag (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it; errorMsg = null },
                    label = { Text("Due Date YYYY-MM-DD (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Invoice #") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(partyName, phoneLabel, direction, scope, amount, dueDate, notes) { errorMsg = it }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("khata_save_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save Record")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
        }
    )
}

@Composable
private fun SettleKhataDialog(
    entry: KhataEntry,
    currency: CurrencyCode,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Boolean, (String) -> Unit) -> Unit
) {
    var amount by remember(entry.id) {
        mutableStateOf(FinancialEngine.minorToEditableMajor(entry.remainingMinor))
    }
    var postToLedger by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Settle with ${entry.partyName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Remaining balance: ${FinancialEngine.formatMinor(entry.remainingMinor, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = FinanceTheme.colors.textMuted
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = FinanceTheme.colors.expense)
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; errorMsg = null },
                    label = { Text("Settlement Amount (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("khata_settle_amount_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Post to Main Ledger", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                        Text(
                            text = if (entry.khataDirection == KhataDirection.LENT) "Records as Income in primary account" else "Records as Expense in primary account",
                            style = MaterialTheme.typography.labelSmall,
                            color = FinanceTheme.colors.textMuted
                        )
                    }
                    Switch(checked = postToLedger, onCheckedChange = { postToLedger = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amount, postToLedger) { errorMsg = it } },
                enabled = !isBusy,
                modifier = Modifier.testTag("khata_settle_confirm_button")
            ) {
                Text(if (isBusy) "Recording..." else "Record Settlement")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
        }
    )
}
