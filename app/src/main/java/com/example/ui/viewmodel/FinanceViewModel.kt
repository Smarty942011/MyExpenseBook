package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.FinanceRepository
import com.example.data.model.AccountType
import com.example.data.model.CurrencyCode
import com.example.data.model.DarkModePreference
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialTransaction
import com.example.data.model.MonthlyBudget
import com.example.data.model.QuickTemplate
import com.example.data.model.RecurringRule
import com.example.data.model.RewardPerk
import com.example.data.model.RewardWallet
import com.example.data.model.SavingsGoal
import com.example.data.model.TxSortOrder
import com.example.data.model.TxType
import com.example.data.model.UserProfile
import com.example.domain.DashboardMetrics
import com.example.domain.DateRangeSummary
import com.example.domain.FinancialEngine
import com.example.domain.SavingsGoalProgress
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LedgerScope(val label: String) {
    SELECTED_MONTH("This Month"),
    ALL_TIME("All Time"),
    CUSTOM_RANGE("Custom Range")
}

data class LedgerFilterState(
    val query: String = "",
    val typeFilter: TxType? = null,
    val categoryFilter: String? = null,
    val scope: LedgerScope = LedgerScope.SELECTED_MONTH,
    val startDate: String = FinancialEngine.shiftMonth(FinancialEngine.currentMonthKey(), -2) + "-01",
    val endDate: String = FinancialEngine.todayIsoDate(),
    val sortOrder: TxSortOrder = TxSortOrder.DATE_DESC
)

data class FinanceDataBundle(
    val profile: UserProfile,
    val accounts: List<FinancialAccount>,
    val transactions: List<FinancialTransaction>,
    val budgets: List<MonthlyBudget>,
    val recurring: List<RecurringRule>,
    val goals: List<SavingsGoal> = emptyList(),
    val goalProgressList: List<SavingsGoalProgress> = emptyList(),
    val templates: List<QuickTemplate> = emptyList(),
    val rewardWallet: RewardWallet = RewardWallet(),
    val dashboard: DashboardMetrics,
    val filteredTransactions: List<FinancialTransaction>,
    val customRangeSummary: DateRangeSummary
)

sealed interface FinanceUiState {
    data object Loading : FinanceUiState
    data class Success(val data: FinanceDataBundle) : FinanceUiState
    data class Error(val message: String) : FinanceUiState
}

class FinanceViewModel(
    private val repository: FinanceRepository,
    private val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(FinancialEngine.currentMonthKey())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _filters = MutableStateFlow(LedgerFilterState())
    val filters: StateFlow<LedgerFilterState> = _filters.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val baseDataFlow = combine(
        repository.observeProfile(currentUserId),
        repository.observeAccounts(currentUserId),
        repository.observeTransactions(currentUserId),
        repository.observeBudgets(currentUserId),
        repository.observeRecurring(currentUserId)
    ) { profile, accounts, transactions, budgets, recurring ->
        RawCollections(
            profile = profile ?: UserProfile(
                id = currentUserId,
                userId = currentUserId,
                displayName = initialDisplayName.ifBlank { "MyExpenseBook User" }
            ),
            accounts = accounts,
            transactions = transactions,
            budgets = budgets,
            recurring = recurring
        )
    }

    private val rawDataFlow = combine(
        baseDataFlow,
        repository.observeGoals(currentUserId),
        repository.observeTemplates(currentUserId),
        repository.observeRewardWallet(currentUserId)
    ) { base, goals, templates, wallet ->
        base.copy(
            goals = goals,
            templates = templates,
            rewardWallet = wallet ?: RewardWallet(id = "wallet", userId = currentUserId)
        )
    }

    val uiState: StateFlow<FinanceUiState> = combine(
        rawDataFlow,
        _selectedMonth,
        _filters
    ) { raw, month, filter ->
        val dashboard = FinancialEngine.computeDashboard(
            selectedMonth = month,
            accounts = raw.accounts,
            transactions = raw.transactions,
            budgets = raw.budgets
        )
        val filtered = FinancialEngine.filterAndSortTransactions(
            transactions = raw.transactions,
            query = filter.query,
            typeFilter = filter.typeFilter,
            categoryFilter = filter.categoryFilter,
            monthFilter = if (filter.scope == LedgerScope.SELECTED_MONTH) month else null,
            startDate = if (filter.scope == LedgerScope.CUSTOM_RANGE) filter.startDate else null,
            endDate = if (filter.scope == LedgerScope.CUSTOM_RANGE) filter.endDate else null,
            sortOrder = filter.sortOrder
        )
        val rangeSummary = FinancialEngine.computeDateRangeSummary(
            startDate = filter.startDate,
            endDate = filter.endDate,
            transactions = raw.transactions
        )
        val todayIso = FinancialEngine.todayIsoDate()
        val goalProgressList = raw.goals.map { FinancialEngine.computeGoalProgress(it, todayIso) }
        FinanceUiState.Success(
            FinanceDataBundle(
                profile = raw.profile,
                accounts = raw.accounts,
                transactions = raw.transactions,
                budgets = raw.budgets,
                recurring = raw.recurring,
                goals = raw.goals,
                goalProgressList = goalProgressList,
                templates = raw.templates,
                rewardWallet = raw.rewardWallet,
                dashboard = dashboard,
                filteredTransactions = filtered,
                customRangeSummary = rangeSummary
            )
        ) as FinanceUiState
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Error observing financial data", root)
        emit(FinanceUiState.Error(root.message ?: "Unable to sync financial records."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = FinanceUiState.Loading
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialSetup(currentUserId, initialDisplayName)
                .onFailure { e ->
                    Log.w(TAG, "Initial account setup warning", e)
                }
        }
    }

    fun shiftMonth(delta: Int) {
        _selectedMonth.update { FinancialEngine.shiftMonth(it, delta) }
    }

    fun selectMonth(monthKey: String) {
        if (FinancialEngine.isValidMonthKey(monthKey)) {
            _selectedMonth.value = monthKey
        }
    }

    fun updateSearchQuery(query: String) {
        _filters.update { it.copy(query = query) }
    }

    fun updateTypeFilter(type: TxType?) {
        _filters.update { it.copy(typeFilter = type) }
    }

    fun updateCategoryFilter(category: String?) {
        _filters.update { it.copy(categoryFilter = category) }
    }

    fun updateScope(scope: LedgerScope) {
        _filters.update { it.copy(scope = scope) }
    }

    fun updateDateRange(startDate: String, endDate: String) {
        if (FinancialEngine.isValidIsoDate(startDate) && FinancialEngine.isValidIsoDate(endDate) && startDate <= endDate) {
            _filters.update { it.copy(startDate = startDate, endDate = endDate) }
        }
    }

    fun updateSortOrder(order: TxSortOrder) {
        _filters.update { it.copy(sortOrder = order) }
    }

    fun resetFilters() {
        _filters.value = LedgerFilterState()
    }

    fun saveTransaction(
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
        saveAsTemplate: Boolean = false,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val amountMinor = FinancialEngine.parsePositiveMajorToMinor(amountMajor)
        if (amountMinor == null) {
            onError("Enter a valid positive amount (e.g. 250.00).")
            return
        }
        if (title.trim().isEmpty()) {
            onError("Please enter a title or payee.")
            return
        }
        if (!FinancialEngine.isValidIsoDate(occurredOn)) {
            onError("Date must be YYYY-MM-DD.")
            return
        }
        if (accountId.isBlank()) {
            onError("Please choose an account.")
            return
        }
        if (txType == TxType.TRANSFER && (toAccountId.isBlank() || toAccountId == accountId)) {
            onError("Select a different destination account for transfer.")
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addTransaction(
                    userId = currentUserId,
                    idempotencyDocId = idempotencyDocId,
                    txType = txType,
                    amountMinor = amountMinor,
                    category = category,
                    title = title,
                    notes = notes,
                    occurredOn = occurredOn,
                    accountId = accountId,
                    toAccountId = toAccountId
                )
            } else {
                repository.updateTransaction(
                    userId = currentUserId,
                    transactionId = existingId,
                    txType = txType,
                    amountMinor = amountMinor,
                    category = category,
                    title = title,
                    notes = notes,
                    occurredOn = occurredOn,
                    accountId = accountId,
                    toAccountId = toAccountId
                )
            }
            if (result.isSuccess && saveAsTemplate && (txType == TxType.EXPENSE || txType == TxType.INCOME)) {
                repository.addTemplate(
                    userId = currentUserId,
                    label = title.trim().take(40),
                    txType = txType,
                    amountMinor = amountMinor,
                    category = category,
                    title = title.trim(),
                    accountId = accountId
                )
            }
            _isBusy.value = false
            result.onSuccess {
                val msg = when {
                    existingId != null -> "Transaction updated"
                    saveAsTemplate && (txType == TxType.EXPENSE || txType == TxType.INCOME) -> "Recorded & saved as quick template"
                    else -> "Transaction recorded"
                }
                _snackbarMessages.tryEmit(msg)
                onSuccess()
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Failed to save transaction.")
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            repository.deleteTransaction(currentUserId, transactionId)
                .onSuccess { _snackbarMessages.tryEmit("Transaction deleted") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun addAccount(
        name: String,
        type: AccountType,
        openingMajor: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val openingMinor = FinancialEngine.parseSignedMajorToMinor(openingMajor)
        if (openingMinor == null) {
            onError("Enter a valid opening balance.")
            return
        }
        if (name.trim().isEmpty()) {
            onError("Account name is required.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addAccount(currentUserId, name, type, openingMinor)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Account created")
                onSuccess()
            }.onFailure { onError(it.localizedMessage ?: "Could not create account") }
        }
    }

    fun saveBudget(
        category: String,
        limitMajor: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val limitMinor = FinancialEngine.parsePositiveMajorToMinor(limitMajor)
        if (limitMinor == null) {
            onError("Enter a valid positive budget limit.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.upsertBudget(currentUserId, category, _selectedMonth.value, limitMinor)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Budget saved for $category")
                onSuccess()
            }.onFailure { onError(it.localizedMessage ?: "Could not save budget") }
        }
    }

    fun deleteBudget(budgetId: String) {
        viewModelScope.launch {
            repository.deleteBudget(currentUserId, budgetId)
                .onSuccess { _snackbarMessages.tryEmit("Budget removed") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun addRecurringRule(
        txType: TxType,
        amountMajor: String,
        category: String,
        title: String,
        accountId: String,
        dayOfMonth: Int,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val amountMinor = FinancialEngine.parsePositiveMajorToMinor(amountMajor)
        if (amountMinor == null) {
            onError("Enter a valid positive amount.")
            return
        }
        if (title.trim().isEmpty()) {
            onError("Title is required.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addRecurringRule(
                userId = currentUserId,
                txType = txType,
                amountMinor = amountMinor,
                category = category,
                title = title,
                accountId = accountId,
                dayOfMonth = dayOfMonth
            )
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Recurring rule scheduled")
                onSuccess()
            }.onFailure { onError(it.localizedMessage ?: "Could not add rule") }
        }
    }

    fun applyDueRecurring() {
        val current = (uiState.value as? FinanceUiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.applyRecurringForMonth(currentUserId, _selectedMonth.value, current.recurring)
            _isBusy.value = false
            res.onSuccess { count ->
                val msg = if (count > 0) "Posted $count recurring entries for ${FinancialEngine.formatMonthLabel(_selectedMonth.value)}"
                else "All recurring entries are already posted for this month"
                _snackbarMessages.tryEmit(msg)
            }.onFailure {
                _snackbarMessages.tryEmit(it.localizedMessage ?: "Could not post recurring entries")
            }
        }
    }

    fun deleteRecurringRule(ruleId: String) {
        viewModelScope.launch {
            repository.deleteRecurringRule(currentUserId, ruleId)
                .onSuccess { _snackbarMessages.tryEmit("Recurring rule removed") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun updateSettings(
        displayName: String,
        currency: CurrencyCode,
        darkMode: DarkModePreference,
        budgetAlertsEnabled: Boolean
    ) {
        viewModelScope.launch {
            repository.updateProfile(currentUserId, displayName, currency, darkMode, budgetAlertsEnabled)
                .onSuccess { _snackbarMessages.tryEmit("Preferences updated") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Could not save preferences") }
        }
    }

    fun loadSampleLedger() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.loadSampleLedger(currentUserId)
            _isBusy.value = false
            res.onSuccess { _snackbarMessages.tryEmit("Sample ledger loaded") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Could not load sample ledger") }
        }
    }

    fun buildCsvExport(): String? {
        val bundle = (uiState.value as? FinanceUiState.Success)?.data ?: return null
        return FinancialEngine.generateSafeCsv(bundle.transactions, bundle.accounts, bundle.profile.currency)
    }

    fun buildJsonBackup(): String? {
        val bundle = (uiState.value as? FinanceUiState.Success)?.data ?: return null
        return FinancialEngine.generateJsonBackup(
            displayName = bundle.profile.displayName,
            currency = bundle.profile.currency,
            accounts = bundle.accounts,
            transactions = bundle.transactions,
            budgets = bundle.budgets,
            recurring = bundle.recurring
        )
    }

    fun deleteAccountData(onCompleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteAllUserData(currentUserId)
            _isBusy.value = false
            res.onSuccess { onCompleted() }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Could not delete account data") }
        }
    }

    fun addGoal(
        name: String,
        category: String,
        targetMajor: String,
        initialSavedMajor: String,
        targetDate: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val targetMinor = FinancialEngine.parsePositiveMajorToMinor(targetMajor)
        if (targetMinor == null) {
            onError("Enter a valid positive target amount.")
            return
        }
        val savedMinor = if (initialSavedMajor.isBlank()) {
            0L
        } else {
            val parsed = FinancialEngine.parseSignedMajorToMinor(initialSavedMajor)
            if (parsed == null || parsed < 0L) {
                onError("Initial saved amount must be 0 or greater.")
                return
            }
            parsed
        }
        if (name.trim().isEmpty()) {
            onError("Goal name is required.")
            return
        }
        val cleanDate = targetDate.trim()
        if (cleanDate.isNotEmpty() && !FinancialEngine.isValidIsoDate(cleanDate)) {
            onError("Target date must be YYYY-MM-DD or left blank.")
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addGoal(
                userId = currentUserId,
                name = name,
                category = category,
                targetMinor = targetMinor,
                initialSavedMinor = savedMinor,
                targetDate = cleanDate
            )
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Savings goal created")
                onSuccess()
            }.onFailure { onError(it.localizedMessage ?: "Could not create savings goal") }
        }
    }

    fun contributeToGoal(
        goalId: String,
        amountMajor: String,
        isWithdrawal: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val minor = FinancialEngine.parsePositiveMajorToMinor(amountMajor)
        if (minor == null) {
            onError("Enter a valid positive amount.")
            return
        }
        val delta = if (isWithdrawal) -minor else minor
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.contributeToGoal(currentUserId, goalId, delta)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit(if (isWithdrawal) "Goal balance adjusted" else "Contribution added to goal")
                onSuccess()
            }.onFailure { onError(it.localizedMessage ?: "Could not update goal") }
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteGoal(currentUserId, goalId)
                .onSuccess { _snackbarMessages.tryEmit("Savings goal removed") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun addTemplate(
        label: String,
        txType: TxType,
        amountMajor: String,
        category: String,
        title: String,
        accountId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val amountMinor = FinancialEngine.parsePositiveMajorToMinor(amountMajor)
        if (amountMinor == null) {
            onError("Enter a valid positive amount.")
            return
        }
        if (label.trim().isEmpty()) {
            onError("Template label is required.")
            return
        }
        if (accountId.isBlank()) {
            onError("Please select an account.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addTemplate(
                userId = currentUserId,
                label = label,
                txType = txType,
                amountMinor = amountMinor,
                category = category,
                title = title.ifBlank { label },
                accountId = accountId
            )
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Quick template saved")
                onSuccess()
            }.onFailure { onError(it.localizedMessage ?: "Could not save template") }
        }
    }

    fun deleteTemplate(templateId: String) {
        viewModelScope.launch {
            repository.deleteTemplate(currentUserId, templateId)
                .onSuccess { _snackbarMessages.tryEmit("Quick template deleted") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun recordWatchedAd(
        networkLabel: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val today = FinancialEngine.todayIsoDate()
            val res = repository.recordWatchedRewardAd(currentUserId, today)
            res.onSuccess { wallet ->
                val msg = "+1 Credit earned via $networkLabel (Balance: ${wallet.creditsBalance})"
                _snackbarMessages.tryEmit(msg)
                onResult(true, msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not record ad credit."
                _snackbarMessages.tryEmit(msg)
                onResult(false, msg)
            }
        }
    }

    fun redeemPerk(perk: RewardPerk) {
        viewModelScope.launch {
            _isBusy.value = true
            val today = FinancialEngine.todayIsoDate()
            val res = repository.redeemRewardPerk(currentUserId, today, perk)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Unlocked ${perk.title}!")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Could not redeem perk.")
            }
        }
    }

    fun notifyMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    private data class RawCollections(
        val profile: UserProfile,
        val accounts: List<FinancialAccount>,
        val transactions: List<FinancialTransaction>,
        val budgets: List<MonthlyBudget>,
        val recurring: List<RecurringRule>,
        val goals: List<SavingsGoal> = emptyList(),
        val templates: List<QuickTemplate> = emptyList(),
        val rewardWallet: RewardWallet = RewardWallet()
    )

    private companion object {
        const val TAG = "FinanceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
