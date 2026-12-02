package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountType
import com.example.data.model.CurrencyCode
import com.example.data.model.FinanceCategories
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialTransaction
import com.example.data.model.GoalCategories
import com.example.data.model.TxType
import com.example.domain.FinancialEngine
import com.example.domain.SavingsGoalProgress
import com.example.ui.theme.FinanceTheme
import com.example.ui.theme.TabularNumberStyle
import java.util.UUID

data class TransactionDraft(
    val txType: TxType,
    val amountMinor: Long,
    val category: String,
    val title: String,
    val notes: String = "",
    val occurredOn: String = "",
    val accountId: String = "",
    val toAccountId: String = "",
    val headerLabel: String = "Record Transaction"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorSheet(
    editingTx: FinancialTransaction?,
    prefillDraft: TransactionDraft? = null,
    initialType: TxType,
    accounts: List<FinancialAccount>,
    currency: CurrencyCode,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        idempotencyDocId: String,
        txType: TxType,
        amountMajor: String,
        category: String,
        title: String,
        notes: String,
        occurredOn: String,
        accountId: String,
        toAccountId: String,
        saveAsTemplate: Boolean,
        onError: (String) -> Unit
    ) -> Unit
) {
    val ext = FinanceTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Deterministic document ID generated once per sheet open to prevent duplicate submissions on double-tap
    val idempotencyDocId = remember(editingTx?.id, prefillDraft) {
        editingTx?.id?.ifBlank { null } ?: "tx_${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
    }

    var txType by remember(editingTx, prefillDraft, initialType) {
        mutableStateOf(editingTx?.type ?: prefillDraft?.txType ?: initialType)
    }
    var amount by remember(editingTx, prefillDraft) {
        mutableStateOf(
            editingTx?.let { FinancialEngine.minorToEditableMajor(it.amountMinor) }
                ?: prefillDraft?.let { if (it.amountMinor > 0L) FinancialEngine.minorToEditableMajor(it.amountMinor) else "" }
                ?: ""
        )
    }
    var title by remember(editingTx, prefillDraft) {
        mutableStateOf(editingTx?.title ?: prefillDraft?.title ?: "")
    }
    var category by remember(editingTx, prefillDraft, txType) {
        mutableStateOf(
            editingTx?.category
                ?: prefillDraft?.category?.ifBlank { null }
                ?: if (txType == TxType.INCOME) "Salary" else "Groceries"
        )
    }
    var occurredOn by remember(editingTx, prefillDraft) {
        mutableStateOf(
            editingTx?.occurredOn
                ?: prefillDraft?.occurredOn?.ifBlank { null }
                ?: FinancialEngine.todayIsoDate()
        )
    }
    var accountId by remember(editingTx, prefillDraft, accounts) {
        val candidate = editingTx?.accountId?.ifBlank { null }
            ?: prefillDraft?.accountId?.ifBlank { null }
        val resolved = if (candidate != null && accounts.any { it.id == candidate }) candidate else accounts.firstOrNull()?.id.orEmpty()
        mutableStateOf(resolved)
    }
    var toAccountId by remember(editingTx, prefillDraft, accounts) {
        val candidate = editingTx?.toAccountId?.ifBlank { null }
            ?: prefillDraft?.toAccountId?.ifBlank { null }
        val resolved = if (candidate != null && candidate != accountId && accounts.any { it.id == candidate }) {
            candidate
        } else {
            accounts.firstOrNull { it.id != accountId }?.id.orEmpty()
        }
        mutableStateOf(resolved)
    }
    var notes by remember(editingTx, prefillDraft) {
        mutableStateOf(editingTx?.notes ?: prefillDraft?.notes ?: "")
    }
    var saveAsTemplate by remember(editingTx, prefillDraft) { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val availableCategories = when (txType) {
        TxType.INCOME -> FinanceCategories.incomeCategories
        TxType.EXPENSE, TxType.REFUND -> FinanceCategories.expenseCategories
        TxType.TRANSFER -> listOf("Transfer")
    }
    val quickAmountPresets = remember(currency) { FinancialEngine.quickAmountPresetsMinor(currency) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = when {
                    editingTx != null -> "Edit Transaction"
                    prefillDraft != null -> prefillDraft.headerLabel
                    else -> "Record Transaction"
                },
                style = MaterialTheme.typography.titleLarge
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TxType.entries.forEachIndexed { idx, type ->
                    SegmentedButton(
                        selected = txType == type,
                        onClick = {
                            txType = type
                            errorMsg = null
                            if (type == TxType.INCOME && category !in FinanceCategories.incomeCategories) {
                                category = "Salary"
                            } else if ((type == TxType.EXPENSE || type == TxType.REFUND) && category !in FinanceCategories.expenseCategories) {
                                category = "Groceries"
                            } else if (type == TxType.TRANSFER) {
                                category = "Transfer"
                                if (toAccountId.isBlank() || toAccountId == accountId) {
                                    toAccountId = accounts.firstOrNull { it.id != accountId }?.id.orEmpty()
                                }
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(idx, TxType.entries.size)
                    ) {
                        Text(type.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = FinanceTheme.colors.expense
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; errorMsg = null },
                    label = { Text("Amount (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_amount_input")
                )
                OutlinedTextField(
                    value = occurredOn,
                    onValueChange = { occurredOn = it; errorMsg = null },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_date_input")
                )
            }

            // One-tap additive amount chips (exact minor-unit arithmetic)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(quickAmountPresets, key = { it }) { deltaMinor ->
                    val majorInt = deltaMinor / 100L
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ext.surfaceSubtle,
                        border = BorderStroke(1.dp, ext.border),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                amount = FinancialEngine.addMinorToEditableAmount(amount, deltaMinor)
                                errorMsg = null
                            }
                            .testTag("tx_amount_chip_$majorInt")
                    ) {
                        Text(
                            text = "+${currency.symbol}$majorInt",
                            style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                if (amount.isNotBlank()) {
                    item(key = "clear_amount") {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ext.expenseSoft,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    amount = ""
                                    errorMsg = null
                                }
                        ) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = ext.expense,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 100) title = it; errorMsg = null },
                label = { Text("Title / Payee") },
                placeholder = { Text("e.g. Supermarket, Monthly Rent, Salary") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_title_input")
            )

            if (txType != TxType.TRANSFER) {
                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availableCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            Text(
                text = if (txType == TxType.TRANSFER) "From Account" else "Account",
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                accounts.forEach { acc ->
                    FilterChip(
                        selected = accountId == acc.id,
                        onClick = {
                            accountId = acc.id
                            if (txType == TxType.TRANSFER && toAccountId == acc.id) {
                                toAccountId = accounts.firstOrNull { it.id != acc.id }?.id.orEmpty()
                            }
                        },
                        label = { Text(acc.name) }
                    )
                }
            }

            if (txType == TxType.TRANSFER) {
                Text("To Account", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    accounts.filter { it.id != accountId }.forEach { acc ->
                        FilterChip(
                            selected = toAccountId == acc.id,
                            onClick = { toAccountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 300) notes = it },
                label = { Text("Notes (optional)") },
                maxLines = 2,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (editingTx == null && (txType == TxType.EXPENSE || txType == TxType.INCOME)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.surfaceSubtle,
                    border = BorderStroke(1.dp, ext.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Save as Quick Template",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Reuse in 1 tap from your Dashboard",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textMuted
                            )
                        }
                        Switch(
                            checked = saveAsTemplate,
                            onCheckedChange = { saveAsTemplate = it },
                            modifier = Modifier.testTag("tx_save_as_template_switch")
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    onSave(
                        editingTx?.id,
                        idempotencyDocId,
                        txType,
                        amount,
                        category,
                        title,
                        notes,
                        occurredOn,
                        accountId,
                        toAccountId,
                        saveAsTemplate
                    ) { err -> errorMsg = err }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("tx_save_button")
            ) {
                Text(if (editingTx == null) "Save Transaction" else "Update Transaction")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountEditorDialog(
    currency: CurrencyCode,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, type: AccountType, openingMajor: String, onError: (String) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AccountType.BANK) }
    var opening by remember { mutableStateOf("0") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Financial Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = FinanceTheme.colors.expense)
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 50) name = it; errorMsg = null },
                    label = { Text("Account Name") },
                    placeholder = { Text("e.g. Savings Bank, Visa Card") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Account Type", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = opening,
                    onValueChange = { opening = it; errorMsg = null },
                    label = { Text("Opening Balance (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, type, opening) { errorMsg = it } },
                enabled = !isBusy
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetEditorDialog(
    monthKey: String,
    currency: CurrencyCode,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (category: String, limitMajor: String, onError: (String) -> Unit) -> Unit
) {
    var category by remember { mutableStateOf(FinanceCategories.expenseCategories.first()) }
    var limit by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Budget · ${FinancialEngine.formatMonthLabel(monthKey)}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = FinanceTheme.colors.expense)
                }
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinanceCategories.expenseCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = limit,
                    onValueChange = { limit = it; errorMsg = null },
                    label = { Text("Monthly Limit (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(category, limit) { errorMsg = it } },
                enabled = !isBusy
            ) {
                Text("Save Budget")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecurringEditorDialog(
    accounts: List<FinancialAccount>,
    currency: CurrencyCode,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        txType: TxType,
        amountMajor: String,
        category: String,
        title: String,
        accountId: String,
        dayOfMonth: Int,
        onError: (String) -> Unit
    ) -> Unit
) {
    var txType by remember { mutableStateOf(TxType.EXPENSE) }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Utilities") }
    var dayText by remember { mutableStateOf("1") }
    var accountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Recurring Rule") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = FinanceTheme.colors.expense)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = txType == TxType.EXPENSE,
                        onClick = { txType = TxType.EXPENSE; category = "Utilities" },
                        label = { Text("Expense") }
                    )
                    FilterChip(
                        selected = txType == TxType.INCOME,
                        onClick = { txType = TxType.INCOME; category = "Salary" },
                        label = { Text("Income") }
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it; errorMsg = null },
                    label = { Text("Title") },
                    placeholder = { Text("e.g. Apartment Rent, Fiber Internet") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it; errorMsg = null },
                        label = { Text("Amount (${currency.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dayText,
                        onValueChange = { dayText = it; errorMsg = null },
                        label = { Text("Day (1-28)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { if (it.length <= 40) category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Account", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = accountId == acc.id,
                            onClick = { accountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val day = dayText.trim().toIntOrNull()
                    if (day == null || day !in 1..28) {
                        errorMsg = "Day of month must be between 1 and 28."
                    } else {
                        onSave(txType, amount, category, title, accountId, day) { errorMsg = it }
                    }
                },
                enabled = !isBusy
            ) {
                Text("Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun LegalInfoDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Privacy Policy & Terms of Use") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Privacy Practices", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "MyExpenseBook stores only the financial accounts, transactions, budgets, savings goals, quick templates, recurring rules, daily AI usage count, and display preferences you explicitly create. Records are scoped strictly to your Google account UID in Cloud Firestore and protected by server-side security rules.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Third-Party Services", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Authentication uses Google Sign-In via Android Credential Manager and Firebase Authentication. Cloud synchronization uses Google Cloud Firestore, and AI coaching uses Firebase AI Logic with a 15-message base daily quota. Optional rewarded video ads inside the Rewards Hub use Google AdMob and Unity Ads; ads are never forced in core finance screens and no financial ledger records are shared with ad networks.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Data Retention & Deletion", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "You may export all records as CSV or JSON at any time, or permanently delete all your accounts, transactions, budgets, goals, templates, recurring rules, and profile from Settings.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Terms of Use", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "MyExpenseBook is a personal financial organization tool and does not provide tax, legal, or investment advice. Always verify important filings against official bank statements.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplateEditorDialog(
    accounts: List<FinancialAccount>,
    currency: CurrencyCode,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        label: String,
        txType: TxType,
        amountMajor: String,
        category: String,
        title: String,
        accountId: String,
        onError: (String) -> Unit
    ) -> Unit
) {
    var txType by remember { mutableStateOf(TxType.EXPENSE) }
    var label by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Dining") }
    var accountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val categories = if (txType == TxType.INCOME) FinanceCategories.incomeCategories else FinanceCategories.expenseCategories

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Quick Template") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = FinanceTheme.colors.expense)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = txType == TxType.EXPENSE,
                        onClick = { txType = TxType.EXPENSE; category = "Dining" },
                        label = { Text("Expense") }
                    )
                    FilterChip(
                        selected = txType == TxType.INCOME,
                        onClick = { txType = TxType.INCOME; category = "Salary" },
                        label = { Text("Income") }
                    )
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { if (it.length <= 40) label = it; errorMsg = null },
                    label = { Text("Shortcut Label") },
                    placeholder = { Text("e.g. Morning Coffee, Metro Ride") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("template_label_input")
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; errorMsg = null },
                    label = { Text("Default Amount (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("template_amount_input")
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Text("Default Account", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = accountId == acc.id,
                            onClick = { accountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(label, txType, amount, category, label, accountId) { errorMsg = it }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("template_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalEditorDialog(
    currency: CurrencyCode,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        category: String,
        targetMajor: String,
        initialSavedMajor: String,
        targetDate: String,
        onError: (String) -> Unit
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(GoalCategories.presets.first()) }
    var target by remember { mutableStateOf("") }
    var initialSaved by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Savings Goal") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = FinanceTheme.colors.expense)
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 50) name = it; errorMsg = null },
                    label = { Text("Goal Name") },
                    placeholder = { Text("e.g. Emergency Fund, Japan Trip") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_name_input")
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GoalCategories.presets.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it; errorMsg = null },
                    label = { Text("Target Amount (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_target_input")
                )
                OutlinedTextField(
                    value = initialSaved,
                    onValueChange = { initialSaved = it; errorMsg = null },
                    label = { Text("Already Saved (optional)") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it; errorMsg = null },
                    label = { Text("Target Date (YYYY-MM-DD, optional)") },
                    placeholder = { Text("e.g. 2027-12-31") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name, category, target, initialSaved, targetDate) { errorMsg = it }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("goal_save_button")
            ) {
                Text("Create Goal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun GoalContributionDialog(
    progress: SavingsGoalProgress,
    currency: CurrencyCode,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (amountMajor: String, isWithdrawal: Boolean, onError: (String) -> Unit) -> Unit
) {
    val ext = FinanceTheme.colors
    var amount by remember { mutableStateOf("") }
    var isWithdrawal by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val presets = remember(currency) { FinancialEngine.goalContributionPresetsMinor(currency) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(progress.goal.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${FinancialEngine.formatMinor(progress.goal.savedMinor, currency)} of ${FinancialEngine.formatMinor(progress.goal.targetMinor, currency)} saved",
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                    color = ext.textMuted
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = ext.expense)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isWithdrawal,
                        onClick = { isWithdrawal = false; errorMsg = null },
                        label = { Text("Add Funds") }
                    )
                    FilterChip(
                        selected = isWithdrawal,
                        onClick = { isWithdrawal = true; errorMsg = null },
                        label = { Text("Withdraw") }
                    )
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; errorMsg = null },
                    label = { Text("Amount (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_contrib_amount_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets, key = { it }) { minor ->
                        val majorInt = minor / 100L
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ext.surfaceSubtle,
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    amount = FinancialEngine.addMinorToEditableAmount(amount, minor)
                                    errorMsg = null
                                }
                        ) {
                            Text(
                                text = "+${currency.symbol}$majorInt",
                                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(amount, isWithdrawal) { errorMsg = it } },
                enabled = !isBusy,
                modifier = Modifier.testTag("goal_contrib_save_button")
            ) {
                Text(if (isWithdrawal) "Withdraw" else "Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
