package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AiPowerService
import com.example.data.firebase.MoneyLeakAuditReport
import com.example.data.firebase.ParsedExpenseDraft
import com.example.data.firebase.ProHubRepository
import com.example.data.model.BookScope
import com.example.data.model.CurrencyCode
import com.example.data.model.KhataDirection
import com.example.data.model.KhataEntry
import com.example.data.model.SecurityAuditEvent
import com.example.data.model.SecuritySeverity
import com.example.data.model.SplitExpense
import com.example.data.model.SplitGroup
import com.example.data.security.EnterpriseSecurityVault
import com.example.data.security.SecurityPostureReport
import com.example.data.security.VaultSecurityConfig
import com.example.domain.FinancialEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class ProHubState(
    val khataEntries: List<KhataEntry> = emptyList(),
    val splitGroups: List<SplitGroup> = emptyList(),
    val splitExpenses: List<SplitExpense> = emptyList(),
    val securityEvents: List<SecurityAuditEvent> = emptyList(),
    val vaultConfig: VaultSecurityConfig = VaultSecurityConfig(),
    val postureReport: SecurityPostureReport? = null,
    val isVaultLocked: Boolean = false,
    val aiBusyLabel: String? = null,
    val leakAuditReport: MoneyLeakAuditReport? = null,
    val aiErrorMessage: String? = null,
    val isMutating: Boolean = false
)

class ProHubViewModel(
    private val repository: ProHubRepository,
    private val aiPowerService: AiPowerService,
    val securityVault: EnterpriseSecurityVault,
    private val currentUserId: String
) : ViewModel() {

    private val _vaultConfig = MutableStateFlow(securityVault.loadConfig())
    val vaultConfig: StateFlow<VaultSecurityConfig> = _vaultConfig.asStateFlow()

    private val _isVaultLocked = MutableStateFlow(
        _vaultConfig.value.biometricLockEnabled && securityVault.canAuthenticateDevice()
    )
    val isVaultLocked: StateFlow<Boolean> = _isVaultLocked.asStateFlow()

    private val _aiBusyLabel = MutableStateFlow<String?>(null)
    private val _leakAuditReport = MutableStateFlow<MoneyLeakAuditReport?>(null)
    private val _aiErrorMessage = MutableStateFlow<String?>(null)
    private val _isMutating = MutableStateFlow(false)
    private val _postureRefreshTick = MutableStateFlow(0)

    private val collectionsFlow = combine(
        repository.observeKhata(currentUserId),
        repository.observeSplitGroups(currentUserId),
        repository.observeSplitExpenses(currentUserId),
        repository.observeSecurityEvents(currentUserId)
    ) { khata, groups, expenses, events ->
        Quad(khata, groups, expenses, events)
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Error observing ProHub collections", firestoreError ?: error)
        emit(Quad(emptyList(), emptyList(), emptyList(), emptyList()))
    }

    private val uiFlagsFlow = combine(
        _vaultConfig,
        _isVaultLocked,
        _aiBusyLabel,
        _leakAuditReport,
        _aiErrorMessage
    ) { cfg, locked, busy, leak, err ->
        UiFlags(cfg, locked, busy, leak, err)
    }

    val state: StateFlow<ProHubState> = combine(
        collectionsFlow,
        uiFlagsFlow,
        _isMutating,
        _postureRefreshTick
    ) { cols, flags, mutating, _ ->
        val posture = securityVault.runPostureAudit(flags.cfg, cols.fourth.size)
        ProHubState(
            khataEntries = cols.first,
            splitGroups = cols.second,
            splitExpenses = cols.third,
            securityEvents = cols.fourth,
            vaultConfig = flags.cfg,
            postureReport = posture,
            isVaultLocked = flags.locked,
            aiBusyLabel = flags.busy,
            leakAuditReport = flags.leak,
            aiErrorMessage = flags.err,
            isMutating = mutating
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ProHubState(
            vaultConfig = _vaultConfig.value,
            postureReport = securityVault.runPostureAudit(_vaultConfig.value, 0),
            isVaultLocked = _isVaultLocked.value
        )
    )

    // --- Security Vault Controls ---

    fun onAppBackgrounded() {
        securityVault.markAppBackgrounded()
    }

    fun onAppForegrounded() {
        val cfg = _vaultConfig.value
        if (securityVault.shouldRelockOnForeground(cfg) && securityVault.canAuthenticateDevice()) {
            _isVaultLocked.value = true
        }
    }

    fun lockVaultNow(onNotice: (String) -> Unit) {
        if (!securityVault.canAuthenticateDevice()) {
            onNotice("Set a device PIN or Fingerprint in Android Settings to use Vault Lock.")
            return
        }
        _isVaultLocked.value = true
    }

    fun unlockVaultSucceeded() {
        _isVaultLocked.value = false
        recordAuditEvent(
            eventType = "APP_UNLOCK",
            severity = SecuritySeverity.INFO,
            summary = "Vault unlocked via hardware Biometric/Device Credential"
        )
    }

    fun setBiometricLockEnabled(enabled: Boolean, onNotice: (String) -> Unit) {
        if (enabled && !securityVault.canAuthenticateDevice()) {
            onNotice("Enroll a Fingerprint, Face, or Device PIN in Android Settings first.")
            return
        }
        val next = _vaultConfig.value.copy(biometricLockEnabled = enabled)
        if (securityVault.saveConfig(next)) {
            _vaultConfig.value = next
            if (!enabled) _isVaultLocked.value = false
            recordAuditEvent(
                eventType = if (enabled) "LOCK_ENABLED" else "LOCK_DISABLED",
                severity = if (enabled) SecuritySeverity.INFO else SecuritySeverity.WARN,
                summary = if (enabled) "Biometric & Device PIN vault lock enabled" else "Biometric vault lock disabled by owner"
            )
            onNotice(if (enabled) "Biometric Vault Lock enabled" else "Biometric Vault Lock disabled")
        }
    }

    fun setScreenShieldEnabled(enabled: Boolean, onNotice: (String) -> Unit) {
        val next = _vaultConfig.value.copy(screenShieldEnabled = enabled)
        if (securityVault.saveConfig(next)) {
            _vaultConfig.value = next
            recordAuditEvent(
                eventType = "SCREEN_SHIELD_CHANGED",
                severity = if (enabled) SecuritySeverity.INFO else SecuritySeverity.WARN,
                summary = if (enabled) "FLAG_SECURE screenshot & recents shield enabled" else "Screen capture shield paused"
            )
            onNotice(if (enabled) "Screen Shield (FLAG_SECURE) ON" else "Screen Shield paused")
        }
    }

    fun setStealthBalanceBlur(enabled: Boolean) {
        val next = _vaultConfig.value.copy(stealthBalanceBlur = enabled)
        if (securityVault.saveConfig(next)) {
            _vaultConfig.value = next
        }
    }

    fun setAutoLockSeconds(seconds: Int) {
        val next = _vaultConfig.value.copy(autoLockSeconds = seconds.coerceIn(0, 300))
        if (securityVault.saveConfig(next)) {
            _vaultConfig.value = next
        }
    }

    fun setBillAlertsEnabled(enabled: Boolean) {
        val next = _vaultConfig.value.copy(billAlertsEnabled = enabled)
        if (securityVault.saveConfig(next)) {
            _vaultConfig.value = next
        }
    }

    fun runIntegrityScan(onNotice: (String) -> Unit) {
        _postureRefreshTick.value++
        val report = securityVault.runPostureAudit(_vaultConfig.value, state.value.securityEvents.size)
        val severity = if (report.rootOrTamperSignals.isEmpty()) SecuritySeverity.INFO else SecuritySeverity.WARN
        val summary = "Posture scan ${report.score}/100 (${report.tierLabel})" +
            if (report.rootOrTamperSignals.isNotEmpty()) " · ${report.rootOrTamperSignals.first()}" else ""
        recordAuditEvent("INTEGRITY_CHECK", severity, summary)
        onNotice("Security Posture verified: ${report.score}/100 · ${report.tierLabel}")
    }

    fun recordAuditEvent(eventType: String, severity: SecuritySeverity, summary: String) {
        viewModelScope.launch {
            repository.logSecurityEvent(
                userId = currentUserId,
                eventType = eventType,
                severity = severity,
                summary = summary,
                deviceModel = securityVault.deviceModelLabel()
            )
        }
    }

    // --- AI Power Studio (Receipt Scan, Voice Entry, Subscription & Money-Leak Radar) ---

    fun dismissAiError() {
        _aiErrorMessage.value = null
    }

    fun scanReceiptImage(
        bitmap: Bitmap,
        currency: CurrencyCode,
        onExtracted: (ParsedExpenseDraft) -> Unit,
        onNotice: (String) -> Unit
    ) {
        viewModelScope.launch {
            _aiErrorMessage.value = null
            _aiBusyLabel.value = "Checking AI allowance & scanning receipt..."
            val today = FinancialEngine.todayIsoDate()
            val quotaRes = repository.consumeAiToolSlot(currentUserId, today)
            if (quotaRes.isFailure) {
                _aiBusyLabel.value = null
                val msg = quotaRes.exceptionOrNull()?.localizedMessage ?: "Daily AI limit reached."
                _aiErrorMessage.value = msg
                onNotice(msg)
                return@launch
            }
            val usedCredit = quotaRes.getOrDefault(false)
            _aiBusyLabel.value = "Extracting merchant, amount & category with Gemini..."
            val scanRes = withContext(Dispatchers.Default) {
                aiPowerService.scanReceipt(bitmap, currency)
            }
            _aiBusyLabel.value = null
            scanRes.onSuccess { draft ->
                val creditNote = if (usedCredit) " (1 Credit used)" else ""
                onNotice("Receipt extracted: ${draft.title}$creditNote")
                onExtracted(draft)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not extract receipt details."
                _aiErrorMessage.value = msg
                onNotice(msg)
            }
        }
    }

    fun parseVoiceOrTextExpense(
        transcript: String,
        currency: CurrencyCode,
        onExtracted: (ParsedExpenseDraft) -> Unit,
        onNotice: (String) -> Unit
    ) {
        viewModelScope.launch {
            _aiErrorMessage.value = null
            _aiBusyLabel.value = "Parsing spoken expense with Gemini..."
            val today = FinancialEngine.todayIsoDate()
            val quotaRes = repository.consumeAiToolSlot(currentUserId, today)
            if (quotaRes.isFailure) {
                _aiBusyLabel.value = null
                val msg = quotaRes.exceptionOrNull()?.localizedMessage ?: "Daily AI limit reached."
                _aiErrorMessage.value = msg
                onNotice(msg)
                return@launch
            }
            val parseRes = aiPowerService.parseVoiceExpense(transcript, currency)
            _aiBusyLabel.value = null
            parseRes.onSuccess { draft ->
                onNotice("Parsed: ${draft.title}")
                onExtracted(draft)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not parse voice expense."
                _aiErrorMessage.value = msg
                onNotice(msg)
            }
        }
    }

    fun runMoneyLeakAudit(bundle: FinanceDataBundle, onNotice: (String) -> Unit) {
        viewModelScope.launch {
            _aiErrorMessage.value = null
            _aiBusyLabel.value = "Scanning subscriptions & spending leaks..."
            val today = FinancialEngine.todayIsoDate()
            val quotaRes = repository.consumeAiToolSlot(currentUserId, today)
            if (quotaRes.isFailure) {
                _aiBusyLabel.value = null
                val msg = quotaRes.exceptionOrNull()?.localizedMessage ?: "Daily AI limit reached."
                _aiErrorMessage.value = msg
                onNotice(msg)
                return@launch
            }
            val res = aiPowerService.runMoneyLeakAudit(bundle)
            _aiBusyLabel.value = null
            res.onSuccess { report ->
                _leakAuditReport.value = report
                onNotice("AI Leak Radar complete · Health Score ${report.healthScore}/100")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Money leak audit failed."
                _aiErrorMessage.value = msg
                onNotice(msg)
            }
        }
    }

    // --- Daily Check-In Streak & Premium Feature Credit Unlocks ---

    fun claimDailyCheckIn(onNotice: (String) -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            val today = FinancialEngine.todayIsoDate()
            val yesterday = yesterdayIsoDate()
            val res = repository.claimDailyCheckIn(currentUserId, today, yesterday)
            _isMutating.value = false
            res.onSuccess { (streak, bonusEarned) ->
                val msg = if (bonusEarned) {
                    "7-Day Milestone! Streak: $streak days (+1 Bonus Credit earned!)"
                } else {
                    "Checked in! Active streak: $streak day${if (streak == 1L) "" else "s"}"
                }
                onNotice(msg)
            }.onFailure { err ->
                onNotice(err.localizedMessage ?: "Check-in failed.")
            }
        }
    }

    fun unlockPdfStatementExport(
        onUnlocked: () -> Unit,
        onNeedCredits: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.spendCreditsOrVerifyPro(
                userId = currentUserId,
                costCredits = PDF_EXPORT_CREDIT_COST,
                featureName = "CA PDF Financial Statement"
            )
            _isMutating.value = false
            res.onSuccess {
                recordAuditEvent(
                    eventType = "PDF_EXPORTED",
                    severity = SecuritySeverity.INFO,
                    summary = "CA-ready monthly PDF financial statement exported"
                )
                onUnlocked()
            }.onFailure { err ->
                onNeedCredits(err.localizedMessage ?: "Need Pro Pass or 2 Credits for PDF export.")
            }
        }
    }

    // --- Udhaar / Business Khata ---

    fun addKhataEntry(
        partyName: String,
        phoneLabel: String,
        direction: KhataDirection,
        bookScope: BookScope,
        amountMajor: String,
        dueDate: String,
        notes: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val minor = FinancialEngine.parsePositiveMajorToMinor(amountMajor)
        if (minor == null) {
            onError("Enter a valid positive amount.")
            return
        }
        if (partyName.trim().isEmpty()) {
            onError("Party name is required.")
            return
        }
        val cleanDue = dueDate.trim()
        if (cleanDue.isNotEmpty() && !FinancialEngine.isValidIsoDate(cleanDue)) {
            onError("Due date must be YYYY-MM-DD or left blank.")
            return
        }
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.addKhataEntry(
                userId = currentUserId,
                partyName = partyName,
                phoneLabel = phoneLabel,
                direction = direction,
                bookScope = bookScope,
                amountMinor = minor,
                dueDate = cleanDue,
                notes = notes
            )
            _isMutating.value = false
            res.onSuccess { onSuccess() }
                .onFailure { onError(it.localizedMessage ?: "Could not save Khata record.") }
        }
    }

    fun settleKhataEntry(
        entry: KhataEntry,
        amountMajor: String,
        onSettled: (settlementMinor: Long) -> Unit,
        onError: (String) -> Unit
    ) {
        val minor = FinancialEngine.parsePositiveMajorToMinor(amountMajor)
        if (minor == null || minor > entry.remainingMinor) {
            onError("Enter an amount up to the remaining balance.")
            return
        }
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.recordKhataSettlement(currentUserId, entry.id, minor)
            _isMutating.value = false
            res.onSuccess {
                recordAuditEvent(
                    eventType = "KHATA_SETTLED",
                    severity = SecuritySeverity.INFO,
                    summary = "Recorded settlement for ${entry.partyName.take(40)}"
                )
                onSettled(minor)
            }.onFailure { onError(it.localizedMessage ?: "Settlement failed.") }
        }
    }

    fun deleteKhataEntry(entryId: String, onNotice: (String) -> Unit) {
        viewModelScope.launch {
            repository.deleteKhataEntry(currentUserId, entryId)
                .onSuccess { onNotice("Khata entry deleted") }
                .onFailure { onNotice(it.localizedMessage ?: "Delete failed") }
        }
    }

    // --- AI Expense Splitter & Group Khata ---

    fun createSplitGroup(
        name: String,
        category: String,
        membersCsv: String,
        onCreated: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val members = membersCsv.split(",", "\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        if (name.trim().isEmpty()) {
            onError("Group name is required.")
            return
        }
        if (members.size < 2) {
            onError("Enter at least 2 member names separated by commas (e.g. You, Rohan, Priya).")
            return
        }
        val activeGroupsCount = state.value.splitGroups.count { !it.settled }
        viewModelScope.launch {
            _isMutating.value = true
            // 1 active group is free; additional concurrent active groups unlock via Pro Pass or 2 Reward Credits!
            if (activeGroupsCount >= FREE_ACTIVE_GROUPS) {
                val gate = repository.spendCreditsOrVerifyPro(
                    userId = currentUserId,
                    costCredits = EXTRA_GROUP_CREDIT_COST,
                    featureName = "Additional Split Group"
                )
                if (gate.isFailure) {
                    _isMutating.value = false
                    onError(gate.exceptionOrNull()?.localizedMessage ?: "Unlock extra groups with Pro Pass or 2 Credits.")
                    return@launch
                }
            }
            val res = repository.createSplitGroup(currentUserId, name, category, members)
            _isMutating.value = false
            res.onSuccess { groupId ->
                recordAuditEvent(
                    eventType = "GROUP_CREATED",
                    severity = SecuritySeverity.INFO,
                    summary = "Created split group '${name.trim().take(40)}' (${members.size} members)"
                )
                onCreated(groupId)
            }.onFailure { onError(it.localizedMessage ?: "Could not create group.") }
        }
    }

    fun addSplitExpense(
        groupId: String,
        title: String,
        amountMajor: String,
        paidBy: String,
        participants: List<String>,
        notes: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val minor = FinancialEngine.parsePositiveMajorToMinor(amountMajor)
        if (minor == null) {
            onError("Enter a valid positive amount.")
            return
        }
        if (title.trim().isEmpty()) {
            onError("Expense title is required.")
            return
        }
        if (participants.isEmpty()) {
            onError("Select at least one person to split with.")
            return
        }
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.addSplitExpense(
                userId = currentUserId,
                groupId = groupId,
                title = title,
                amountMinor = minor,
                paidBy = paidBy,
                participants = participants,
                occurredOn = FinancialEngine.todayIsoDate(),
                notes = notes
            )
            _isMutating.value = false
            res.onSuccess { onSuccess() }
                .onFailure { onError(it.localizedMessage ?: "Could not add group expense.") }
        }
    }

    fun toggleGroupSettled(groupId: String, settled: Boolean, onNotice: (String) -> Unit) {
        viewModelScope.launch {
            repository.setSplitGroupSettled(currentUserId, groupId, settled)
                .onSuccess { onNotice(if (settled) "Group marked settled" else "Group reopened") }
                .onFailure { onNotice(it.localizedMessage ?: "Update failed") }
        }
    }

    fun deleteSplitExpense(expenseId: String, onNotice: (String) -> Unit) {
        viewModelScope.launch {
            repository.deleteSplitExpense(currentUserId, expenseId)
                .onSuccess { onNotice("Group expense removed") }
                .onFailure { onNotice(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun deleteSplitGroup(groupId: String, onNotice: (String) -> Unit) {
        viewModelScope.launch {
            repository.deleteSplitGroup(currentUserId, groupId)
                .onSuccess { onNotice("Split group deleted") }
                .onFailure { onNotice(it.localizedMessage ?: "Delete failed") }
        }
    }

    private fun yesterdayIsoDate(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
    private data class UiFlags(
        val cfg: VaultSecurityConfig,
        val locked: Boolean,
        val busy: String?,
        val leak: MoneyLeakAuditReport?,
        val err: String?
    )

    companion object {
        private const val TAG = "ProHubVM"
        const val FREE_AI_RUNS_PER_DAY = 3
        const val FREE_ACTIVE_GROUPS = 1
        const val EXTRA_GROUP_CREDIT_COST = 2L
        const val PDF_EXPORT_CREDIT_COST = 2L
    }
}
