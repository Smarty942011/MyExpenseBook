package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TxType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    REFUND("Refund"),
    TRANSFER("Transfer");

    companion object {
        fun fromRaw(raw: String): TxType =
            entries.firstOrNull { it.name == raw.uppercase() } ?: EXPENSE
    }
}

enum class AccountType(val label: String) {
    BANK("Bank"),
    UPI("UPI / Wallet"),
    CASH("Cash"),
    CREDIT("Credit Card");

    companion object {
        fun fromRaw(raw: String): AccountType =
            entries.firstOrNull { it.name == raw.uppercase() } ?: BANK
    }
}

enum class CurrencyCode(val symbol: String, val displayName: String) {
    INR("₹", "Indian Rupee (₹)"),
    USD("$", "US Dollar ($)"),
    EUR("€", "Euro (€)"),
    GBP("£", "British Pound (£)");

    companion object {
        fun fromRaw(raw: String): CurrencyCode =
            entries.firstOrNull { it.name == raw.uppercase() } ?: INR
    }
}

enum class DarkModePreference(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromRaw(raw: String): DarkModePreference =
            entries.firstOrNull { it.name == raw.uppercase() } ?: SYSTEM
    }
}

enum class BudgetStatus {
    HEALTHY,
    WARNING,
    EXCEEDED
}

enum class TxSortOrder(val label: String) {
    DATE_DESC("Newest"),
    DATE_ASC("Oldest"),
    AMOUNT_DESC("Highest"),
    AMOUNT_ASC("Lowest")
}

object FinanceCategories {
    val expenseCategories = listOf(
        "Housing",
        "Groceries",
        "Dining",
        "Transport",
        "Utilities",
        "Shopping",
        "Health",
        "Entertainment",
        "Education",
        "Travel",
        "Subscriptions",
        "General"
    )

    val incomeCategories = listOf(
        "Salary",
        "Freelance",
        "Business",
        "Investments",
        "Dividends",
        "Gift",
        "Other Income"
    )

    val allCategories: List<String> = (expenseCategories + incomeCategories).distinct()
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val currencyCode: String = CurrencyCode.INR.name,
    val darkModePreference: String = DarkModePreference.SYSTEM.name,
    val budgetAlertsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val currency: CurrencyCode get() = CurrencyCode.fromRaw(currencyCode)
    val darkMode: DarkModePreference get() = DarkModePreference.fromRaw(darkModePreference)
}

@Keep
@IgnoreExtraProperties
data class FinancialAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val accountType: String = AccountType.BANK.name,
    val openingBalanceMinor: Long = 0L,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val type: AccountType get() = AccountType.fromRaw(accountType)
}

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txType: String = TxType.EXPENSE.name,
    val amountMinor: Long = 0L,
    val category: String = "General",
    val title: String = "",
    val notes: String = "",
    val occurredOn: String = "",
    val monthKey: String = "",
    val accountId: String = "",
    val toAccountId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val type: TxType get() = TxType.fromRaw(txType)
}

@Keep
@IgnoreExtraProperties
data class MonthlyBudget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "",
    val monthKey: String = "",
    val limitMinor: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RecurringRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txType: String = TxType.EXPENSE.name,
    val amountMinor: Long = 0L,
    val category: String = "Utilities",
    val title: String = "",
    val accountId: String = "",
    val dayOfMonth: Long = 1L,
    val lastAppliedMonth: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val type: TxType get() = TxType.fromRaw(txType)
}

@Keep
@IgnoreExtraProperties
data class AiUsageDaily(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val messageCount: Long = 0L,
    val bonusLimit: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RewardWallet(
    @DocumentId val id: String = "",
    val userId: String = "",
    val creditsBalance: Long = 0L,
    val adsWatchedToday: Long = 0L,
    val lastWatchDate: String = "",
    val totalAdsWatched: Long = 0L,
    val proPassUntilMillis: Long = 0L,
    val streakDays: Long = 0L,
    val lastCheckInDate: String = "",
    val aiToolsUsedToday: Long = 0L,
    val lastAiToolDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveAdsWatchedToday(todayIso: String): Int =
        if (lastWatchDate == todayIso) adsWatchedToday.toInt().coerceAtLeast(0) else 0

    fun effectiveAiToolsUsedToday(todayIso: String): Int =
        if (lastAiToolDate == todayIso) aiToolsUsedToday.toInt().coerceAtLeast(0) else 0

    fun hasCheckedInToday(todayIso: String): Boolean =
        lastCheckInDate == todayIso

    fun isProPassActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        proPassUntilMillis > nowMillis

    fun proPassRemainingHours(nowMillis: Long = System.currentTimeMillis()): Int {
        val diff = proPassUntilMillis - nowMillis
        if (diff <= 0L) return 0
        return ((diff + 3_599_999L) / 3_600_000L).toInt().coerceAtLeast(1)
    }
}

enum class RewardPerk(
    val title: String,
    val subtitle: String,
    val costCredits: Long,
    val bonusAiMessages: Long,
    val proPassHours: Long,
    val badge: String? = null
) {
    AI_SINGLE(
        title = "+1 AI Coach Message",
        subtitle = "Instantly adds 1 extra AI reply to today's allowance",
        costCredits = 1L,
        bonusAiMessages = 1L,
        proPassHours = 0L
    ),
    AI_PACK_5(
        title = "+5 AI Messages Pack",
        subtitle = "Save 1 credit · Great for deep budget & cash-flow reviews",
        costCredits = 4L,
        bonusAiMessages = 5L,
        proPassHours = 0L,
        badge = "Save 20%"
    ),
    PRO_PASS_24H(
        title = "24-Hour Pro Pass + 10 AI",
        subtitle = "Unlocks unlimited AI Scans, PDF Exports & Split Groups for 24h",
        costCredits = 5L,
        bonusAiMessages = 10L,
        proPassHours = 24L,
        badge = "Popular"
    ),
    PRO_PASS_72H(
        title = "3-Day Pro Pass + 15 AI",
        subtitle = "Full 72-hour Pro Pass + unlimited AI Studio, PDF Exports & Groups",
        costCredits = 10L,
        bonusAiMessages = 15L,
        proPassHours = 72L,
        badge = "Best Value"
    )
}

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "Savings",
    val targetMinor: Long = 0L,
    val savedMinor: Long = 0L,
    val targetDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuickTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val txType: String = TxType.EXPENSE.name,
    val amountMinor: Long = 0L,
    val category: String = "General",
    val title: String = "",
    val accountId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val type: TxType get() = TxType.fromRaw(txType)
}

enum class KhataDirection(val label: String) {
    LENT("You Gave (To Get)"),
    BORROWED("You Took (To Pay)");

    companion object {
        fun fromRaw(raw: String): KhataDirection =
            entries.firstOrNull { it.name == raw.uppercase() } ?: LENT
    }
}

enum class BookScope(val label: String) {
    PERSONAL("Personal"),
    BUSINESS("Business");

    companion object {
        fun fromRaw(raw: String): BookScope =
            entries.firstOrNull { it.name == raw.uppercase() } ?: PERSONAL
    }
}

enum class KhataStatus(val label: String) {
    OPEN("Open"),
    PARTIAL("Partial"),
    SETTLED("Settled");

    companion object {
        fun fromRaw(raw: String): KhataStatus =
            entries.firstOrNull { it.name == raw.uppercase() } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class KhataEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val partyName: String = "",
    val phoneLabel: String = "",
    val direction: String = KhataDirection.LENT.name,
    val bookScope: String = BookScope.PERSONAL.name,
    val amountMinor: Long = 0L,
    val settledMinor: Long = 0L,
    val status: String = KhataStatus.OPEN.name,
    val dueDate: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val khataDirection: KhataDirection get() = KhataDirection.fromRaw(direction)
    val scope: BookScope get() = BookScope.fromRaw(bookScope)
    val khataStatus: KhataStatus get() = KhataStatus.fromRaw(status)
    val remainingMinor: Long get() = (amountMinor - settledMinor).coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class SplitGroup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "Trip",
    val members: List<String> = emptyList(),
    val settled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SplitExpense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val groupId: String = "",
    val title: String = "",
    val amountMinor: Long = 0L,
    val paidBy: String = "",
    val participants: List<String> = emptyList(),
    val occurredOn: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class SecuritySeverity(val label: String) {
    INFO("Verified"),
    WARN("Attention");

    companion object {
        fun fromRaw(raw: String): SecuritySeverity =
            entries.firstOrNull { it.name == raw.uppercase() } ?: INFO
    }
}

@Keep
@IgnoreExtraProperties
data class SecurityAuditEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "INTEGRITY_CHECK",
    val severity: String = SecuritySeverity.INFO.name,
    val summary: String = "",
    val deviceModel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val level: SecuritySeverity get() = SecuritySeverity.fromRaw(severity)
}

object GoalCategories {
    val presets = listOf(
        "Emergency Fund",
        "Travel",
        "Home",
        "Tech & Gear",
        "Education",
        "Vehicle",
        "Investments",
        "General"
    )
}

object SplitGroupCategories {
    val presets = listOf("Trip", "Flatmates", "Dinner", "Office", "Family", "Event")
}



