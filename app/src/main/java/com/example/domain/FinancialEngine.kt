package com.example.domain

import com.example.data.model.BudgetStatus
import com.example.data.model.CurrencyCode
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialTransaction
import com.example.data.model.MonthlyBudget
import com.example.data.model.QuickTemplate
import com.example.data.model.RecurringRule
import com.example.data.model.SavingsGoal
import com.example.data.model.TxSortOrder
import com.example.data.model.TxType
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.ceil

data class AccountBalanceSummary(
    val account: FinancialAccount,
    val currentBalanceMinor: Long
)

data class CategorySpendSummary(
    val category: String,
    val netAmountMinor: Long,
    val sharePercent: Double
)

data class BudgetProgress(
    val budget: MonthlyBudget,
    val spentMinor: Long,
    val remainingMinor: Long,
    val percentUsed: Double,
    val status: BudgetStatus
)

data class MonthlyTrendPoint(
    val monthKey: String,
    val shortLabel: String,
    val incomeMinor: Long,
    val netExpenseMinor: Long
)

enum class InsightTone {
    POSITIVE,
    WARNING,
    NEGATIVE,
    NEUTRAL
}

data class FinancialInsight(
    val tone: InsightTone,
    val title: String,
    val detail: String
)

data class PeriodComparison(
    val incomeDeltaMinor: Long,
    val expenseDeltaMinor: Long,
    val previousMonthKey: String
)

data class DashboardMetrics(
    val selectedMonth: String,
    val totalBalanceMinor: Long,
    val monthIncomeMinor: Long,
    val monthGrossExpenseMinor: Long,
    val monthRefundMinor: Long,
    val monthNetExpenseMinor: Long,
    val monthNetSavingsMinor: Long,
    val savingsRatePercent: Double,
    val totalBudgetLimitMinor: Long,
    val totalBudgetSpentMinor: Long,
    val accountBalances: List<AccountBalanceSummary>,
    val categoryBreakdown: List<CategorySpendSummary>,
    val budgetProgressList: List<BudgetProgress>,
    val sixMonthTrend: List<MonthlyTrendPoint>,
    val yearlyTrend: List<MonthlyTrendPoint>,
    val yearlyIncomeMinor: Long,
    val yearlyNetExpenseMinor: Long,
    val comparison: PeriodComparison,
    val insights: List<FinancialInsight>
)

data class DateRangeSummary(
    val startDate: String,
    val endDate: String,
    val incomeMinor: Long,
    val netExpenseMinor: Long,
    val refundMinor: Long,
    val netSavingsMinor: Long,
    val transactionCount: Int,
    val categoryBreakdown: List<CategorySpendSummary>
)

data class SavingsGoalProgress(
    val goal: SavingsGoal,
    val percentComplete: Double,
    val remainingMinor: Long,
    val completed: Boolean,
    val suggestedMonthlyMinor: Long?
)

object FinancialEngine {

    private const val MAX_MINOR_AMOUNT = 100_000_000_000L // 1 Billion major units
    private val DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    private val MONTH_REGEX = Regex("^[0-9]{4}-[0-9]{2}$")
    private val MONTH_SHORT_NAMES = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    /**
     * Parses a user-entered positive decimal string into exact integer minor units (paise/cents).
     * Never uses floating-point math. Returns null if invalid or out of bounds.
     */
    fun parsePositiveMajorToMinor(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd <= BigDecimal.ZERO) return null
            val scaled = bd.movePointRight(2).setScale(0, RoundingMode.HALF_UP)
            val minor = scaled.longValueExact()
            if (minor in 1L..MAX_MINOR_AMOUNT) minor else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parses a signed decimal string (for opening balances, including 0 or negative credit balances).
     */
    fun parseSignedMajorToMinor(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return 0L
        return try {
            val bd = BigDecimal(cleaned)
            val scaled = bd.movePointRight(2).setScale(0, RoundingMode.HALF_UP)
            val minor = scaled.longValueExact()
            if (minor in -MAX_MINOR_AMOUNT..MAX_MINOR_AMOUNT) minor else null
        } catch (_: Exception) {
            null
        }
    }

    fun minorToEditableMajor(minor: Long): String {
        val bd = BigDecimal.valueOf(minor).movePointLeft(2)
        return bd.setScale(2, RoundingMode.HALF_UP).toPlainString()
    }

    /**
     * Formats integer minor units into currency string with proper grouping (Indian lakh/crore for INR).
     */
    fun formatMinor(minor: Long, currency: CurrencyCode, signed: Boolean = false): String {
        val isNegative = minor < 0L
        val absMinor = abs(minor)
        val majorPart = absMinor / 100L
        val minorPart = absMinor % 100L
        val formattedMajor = if (currency == CurrencyCode.INR) {
            formatIndianGrouping(majorPart)
        } else {
            val df = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
            df.format(majorPart)
        }
        val fraction = minorPart.toString().padStart(2, '0')
        val prefix = when {
            isNegative -> "-"
            signed && minor > 0L -> "+"
            else -> ""
        }
        return "$prefix${currency.symbol}$formattedMajor.$fraction"
    }

    /**
     * Compact formatter for chart axes (e.g. ₹1.2L, ₹45K, $12.5K).
     */
    fun formatCompactMinor(minor: Long, currency: CurrencyCode): String {
        val absMajor = abs(minor) / 100.0
        val sign = if (minor < 0) "-" else ""
        return if (currency == CurrencyCode.INR) {
            when {
                absMajor >= 10_000_000.0 -> "${sign}${currency.symbol}${String.format(Locale.US, "%.1fCr", absMajor / 10_000_000.0)}"
                absMajor >= 100_000.0 -> "${sign}${currency.symbol}${String.format(Locale.US, "%.1fL", absMajor / 100_000.0)}"
                absMajor >= 1_000.0 -> "${sign}${currency.symbol}${String.format(Locale.US, "%.0fK", absMajor / 1_000.0)}"
                else -> "${sign}${currency.symbol}${absMajor.toLong()}"
            }
        } else {
            when {
                absMajor >= 1_000_000.0 -> "${sign}${currency.symbol}${String.format(Locale.US, "%.1fM", absMajor / 1_000_000.0)}"
                absMajor >= 1_000.0 -> "${sign}${currency.symbol}${String.format(Locale.US, "%.0fK", absMajor / 1_000.0)}"
                else -> "${sign}${currency.symbol}${absMajor.toLong()}"
            }
        }
    }

    private fun formatIndianGrouping(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRest,$lastThree"
    }

    fun isValidIsoDate(date: String): Boolean = DATE_REGEX.matches(date)

    fun isValidMonthKey(monthKey: String): Boolean = MONTH_REGEX.matches(monthKey)

    fun todayIsoDate(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date())
    }

    fun currentMonthKey(): String = todayIsoDate().substring(0, 7)

    fun shiftMonth(monthKey: String, deltaMonths: Int): String {
        if (!isValidMonthKey(monthKey)) return currentMonthKey()
        val year = monthKey.substring(0, 4).toInt()
        val month = monthKey.substring(5, 7).toInt()
        val cal = Calendar.getInstance(Locale.US).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatMonthLabel(monthKey: String): String {
        if (!isValidMonthKey(monthKey)) return monthKey
        val year = monthKey.substring(0, 4)
        val monthIdx = (monthKey.substring(5, 7).toIntOrNull() ?: 1).coerceIn(1, 12) - 1
        return "${MONTH_SHORT_NAMES[monthIdx]} $year"
    }

    fun shortMonthName(monthKey: String): String {
        if (!isValidMonthKey(monthKey)) return monthKey
        val monthIdx = (monthKey.substring(5, 7).toIntOrNull() ?: 1).coerceIn(1, 12) - 1
        return MONTH_SHORT_NAMES[monthIdx]
    }

    fun computeDashboard(
        selectedMonth: String,
        accounts: List<FinancialAccount>,
        transactions: List<FinancialTransaction>,
        budgets: List<MonthlyBudget>
    ): DashboardMetrics {
        val balanceMap = accounts.associate { it.id to it.openingBalanceMinor }.toMutableMap()

        var monthIncome = 0L
        var monthGrossExpense = 0L
        var monthRefund = 0L

        val prevMonth = shiftMonth(selectedMonth, -1)
        var prevIncome = 0L
        var prevGrossExpense = 0L
        var prevRefund = 0L

        val catExpense = mutableMapOf<String, Long>()
        val catRefund = mutableMapOf<String, Long>()

        val sixMonthKeys = (5 downTo 0).map { shiftMonth(selectedMonth, -it) }
        val selectedYear = selectedMonth.take(4)
        val yearlyKeys = (1..12).map { String.format(Locale.US, "%s-%02d", selectedYear, it) }

        val sixMonthIncome = sixMonthKeys.associateWith { 0L }.toMutableMap()
        val sixMonthGrossExp = sixMonthKeys.associateWith { 0L }.toMutableMap()
        val sixMonthRefunds = sixMonthKeys.associateWith { 0L }.toMutableMap()

        val yearIncomeMap = yearlyKeys.associateWith { 0L }.toMutableMap()
        val yearGrossExpMap = yearlyKeys.associateWith { 0L }.toMutableMap()
        val yearRefundMap = yearlyKeys.associateWith { 0L }.toMutableMap()

        for (tx in transactions) {
            val amt = tx.amountMinor.coerceAtLeast(0L)
            val mKey = tx.monthKey.ifBlank { tx.occurredOn.take(7) }

            // 1. Account balances (Transfers adjust source & destination -> zero double counting)
            when (tx.type) {
                TxType.INCOME, TxType.REFUND -> {
                    balanceMap[tx.accountId]?.let { balanceMap[tx.accountId] = it + amt }
                }
                TxType.EXPENSE -> {
                    balanceMap[tx.accountId]?.let { balanceMap[tx.accountId] = it - amt }
                }
                TxType.TRANSFER -> {
                    balanceMap[tx.accountId]?.let { balanceMap[tx.accountId] = it - amt }
                    if (tx.toAccountId.isNotBlank()) {
                        balanceMap[tx.toAccountId]?.let { balanceMap[tx.toAccountId] = it + amt }
                    }
                }
            }

            // 2. Selected month rollups (Transfers excluded from income/expense)
            if (mKey == selectedMonth) {
                when (tx.type) {
                    TxType.INCOME -> monthIncome += amt
                    TxType.EXPENSE -> {
                        monthGrossExpense += amt
                        catExpense[tx.category] = (catExpense[tx.category] ?: 0L) + amt
                    }
                    TxType.REFUND -> {
                        monthRefund += amt
                        catRefund[tx.category] = (catRefund[tx.category] ?: 0L) + amt
                    }
                    TxType.TRANSFER -> Unit
                }
            } else if (mKey == prevMonth) {
                when (tx.type) {
                    TxType.INCOME -> prevIncome += amt
                    TxType.EXPENSE -> prevGrossExpense += amt
                    TxType.REFUND -> prevRefund += amt
                    TxType.TRANSFER -> Unit
                }
            }

            // 3. 6-month trend buckets
            if (mKey in sixMonthIncome) {
                when (tx.type) {
                    TxType.INCOME -> sixMonthIncome[mKey] = (sixMonthIncome[mKey] ?: 0L) + amt
                    TxType.EXPENSE -> sixMonthGrossExp[mKey] = (sixMonthGrossExp[mKey] ?: 0L) + amt
                    TxType.REFUND -> sixMonthRefunds[mKey] = (sixMonthRefunds[mKey] ?: 0L) + amt
                    TxType.TRANSFER -> Unit
                }
            }

            // 4. Yearly 12-month trend buckets
            if (mKey in yearIncomeMap) {
                when (tx.type) {
                    TxType.INCOME -> yearIncomeMap[mKey] = (yearIncomeMap[mKey] ?: 0L) + amt
                    TxType.EXPENSE -> yearGrossExpMap[mKey] = (yearGrossExpMap[mKey] ?: 0L) + amt
                    TxType.REFUND -> yearRefundMap[mKey] = (yearRefundMap[mKey] ?: 0L) + amt
                    TxType.TRANSFER -> Unit
                }
            }
        }

        val activeAccounts = accounts.filterNot { it.archived }
        val accountSummaries = activeAccounts.map { acc ->
            AccountBalanceSummary(acc, balanceMap[acc.id] ?: acc.openingBalanceMinor)
        }
        val totalBalanceMinor = accountSummaries.sumOf { it.currentBalanceMinor }

        val monthNetExpense = (monthGrossExpense - monthRefund).coerceAtLeast(0L)
        val monthNetSavings = monthIncome - monthNetExpense
        val savingsRate = if (monthIncome > 0L) {
            (monthNetSavings.toDouble() / monthIncome.toDouble()) * 100.0
        } else {
            0.0
        }

        val prevNetExpense = (prevGrossExpense - prevRefund).coerceAtLeast(0L)

        // Category net spending (refunds reduce category spend)
        val allCats = catExpense.keys + catRefund.keys
        val netByCategory = mutableMapOf<String, Long>()
        for (cat in allCats) {
            val net = ((catExpense[cat] ?: 0L) - (catRefund[cat] ?: 0L)).coerceAtLeast(0L)
            if (net > 0L) netByCategory[cat] = net
        }
        val totalCategorySpend = netByCategory.values.sum()
        val categoryBreakdown = netByCategory.entries
            .sortedByDescending { it.value }
            .map { (cat, netAmt) ->
                val share = if (totalCategorySpend > 0L) {
                    (netAmt.toDouble() / totalCategorySpend.toDouble()) * 100.0
                } else 0.0
                CategorySpendSummary(cat, netAmt, share)
            }

        // Budgets for selected month
        val monthBudgets = budgets.filter { it.monthKey == selectedMonth }.sortedBy { it.category }
        val budgetProgressList = monthBudgets.map { budget ->
            val spent = netByCategory[budget.category] ?: 0L
            val remaining = budget.limitMinor - spent
            val pct = if (budget.limitMinor > 0L) {
                (spent.toDouble() / budget.limitMinor.toDouble()) * 100.0
            } else 0.0
            val status = when {
                spent > budget.limitMinor -> BudgetStatus.EXCEEDED
                pct >= 80.0 -> BudgetStatus.WARNING
                else -> BudgetStatus.HEALTHY
            }
            BudgetProgress(budget, spent, remaining, pct, status)
        }
        val totalBudgetLimit = budgetProgressList.sumOf { it.budget.limitMinor }
        val totalBudgetSpent = budgetProgressList.sumOf { it.spentMinor }

        val sixMonthTrend = sixMonthKeys.map { key ->
            val inc = sixMonthIncome[key] ?: 0L
            val netExp = ((sixMonthGrossExp[key] ?: 0L) - (sixMonthRefunds[key] ?: 0L)).coerceAtLeast(0L)
            MonthlyTrendPoint(key, shortMonthName(key), inc, netExp)
        }

        val yearlyTrend = yearlyKeys.map { key ->
            val inc = yearIncomeMap[key] ?: 0L
            val netExp = ((yearGrossExpMap[key] ?: 0L) - (yearRefundMap[key] ?: 0L)).coerceAtLeast(0L)
            MonthlyTrendPoint(key, shortMonthName(key), inc, netExp)
        }

        val yearlyIncome = yearlyTrend.sumOf { it.incomeMinor }
        val yearlyNetExpense = yearlyTrend.sumOf { it.netExpenseMinor }

        val insights = buildInsights(
            monthIncome = monthIncome,
            monthNetExpense = monthNetExpense,
            monthNetSavings = monthNetSavings,
            savingsRate = savingsRate,
            prevNetExpense = prevNetExpense,
            categoryBreakdown = categoryBreakdown,
            budgets = budgetProgressList
        )

        return DashboardMetrics(
            selectedMonth = selectedMonth,
            totalBalanceMinor = totalBalanceMinor,
            monthIncomeMinor = monthIncome,
            monthGrossExpenseMinor = monthGrossExpense,
            monthRefundMinor = monthRefund,
            monthNetExpenseMinor = monthNetExpense,
            monthNetSavingsMinor = monthNetSavings,
            savingsRatePercent = savingsRate,
            totalBudgetLimitMinor = totalBudgetLimit,
            totalBudgetSpentMinor = totalBudgetSpent,
            accountBalances = accountSummaries,
            categoryBreakdown = categoryBreakdown,
            budgetProgressList = budgetProgressList,
            sixMonthTrend = sixMonthTrend,
            yearlyTrend = yearlyTrend,
            yearlyIncomeMinor = yearlyIncome,
            yearlyNetExpenseMinor = yearlyNetExpense,
            comparison = PeriodComparison(
                incomeDeltaMinor = monthIncome - prevIncome,
                expenseDeltaMinor = monthNetExpense - prevNetExpense,
                previousMonthKey = prevMonth
            ),
            insights = insights
        )
    }

    private fun buildInsights(
        monthIncome: Long,
        monthNetExpense: Long,
        monthNetSavings: Long,
        savingsRate: Double,
        prevNetExpense: Long,
        categoryBreakdown: List<CategorySpendSummary>,
        budgets: List<BudgetProgress>
    ): List<FinancialInsight> {
        val list = mutableListOf<FinancialInsight>()
        if (monthIncome > 0L) {
            val formattedRate = String.format(Locale.US, "%.1f%%", savingsRate)
            when {
                savingsRate >= 25.0 -> list.add(
                    FinancialInsight(
                        InsightTone.POSITIVE,
                        "Strong savings velocity",
                        "You saved $formattedRate of your income this month."
                    )
                )
                monthNetSavings >= 0L -> list.add(
                    FinancialInsight(
                        InsightTone.WARNING,
                        "Moderate savings margin",
                        "Current savings rate is $formattedRate. Reviewing top categories could lift it above 25%."
                    )
                )
                else -> list.add(
                    FinancialInsight(
                        InsightTone.NEGATIVE,
                        "Monthly deficit detected",
                        "Net expenses exceed income this month. Inspect high-spend categories."
                    )
                )
            }
        }

        val exceeded = budgets.filter { it.status == BudgetStatus.EXCEEDED }
        if (exceeded.isNotEmpty()) {
            list.add(
                FinancialInsight(
                    InsightTone.NEGATIVE,
                    "${exceeded.size} budget limit${if (exceeded.size > 1) "s" else ""} exceeded",
                    "Over cap in: ${exceeded.joinToString(", ") { it.budget.category }}."
                )
            )
        } else {
            val nearCap = budgets.filter { it.status == BudgetStatus.WARNING }
            if (nearCap.isNotEmpty()) {
                list.add(
                    FinancialInsight(
                        InsightTone.WARNING,
                        "Approaching budget cap",
                        "Above 80% utilization in: ${nearCap.joinToString(", ") { it.budget.category }}."
                    )
                )
            }
        }

        val topCat = categoryBreakdown.firstOrNull()
        if (topCat != null) {
            val pct = String.format(Locale.US, "%.1f%%", topCat.sharePercent)
            list.add(
                FinancialInsight(
                    InsightTone.NEUTRAL,
                    "Primary spend driver: ${topCat.category}",
                    "${topCat.category} accounts for $pct of this month's net spending."
                )
            )
        }

        if (prevNetExpense > 0L && monthNetExpense > 0L) {
            val changePct = ((monthNetExpense - prevNetExpense).toDouble() / prevNetExpense.toDouble()) * 100.0
            val absPct = String.format(Locale.US, "%.1f%%", abs(changePct))
            if (changePct < -5.0) {
                list.add(
                    FinancialInsight(
                        InsightTone.POSITIVE,
                        "Spending down $absPct vs last month",
                        "Your net expenses decreased compared to the prior month."
                    )
                )
            } else if (changePct > 10.0) {
                list.add(
                    FinancialInsight(
                        InsightTone.WARNING,
                        "Spending up $absPct vs last month",
                        "Net expenses rose compared to the previous month."
                    )
                )
            }
        }

        return list
    }

    fun computeDateRangeSummary(
        startDate: String,
        endDate: String,
        transactions: List<FinancialTransaction>
    ): DateRangeSummary {
        val inRange = transactions.filter { it.occurredOn in startDate..endDate }
        var income = 0L
        var grossExpense = 0L
        var refund = 0L
        val catExp = mutableMapOf<String, Long>()
        val catRef = mutableMapOf<String, Long>()

        for (tx in inRange) {
            when (tx.type) {
                TxType.INCOME -> income += tx.amountMinor
                TxType.EXPENSE -> {
                    grossExpense += tx.amountMinor
                    catExp[tx.category] = (catExp[tx.category] ?: 0L) + tx.amountMinor
                }
                TxType.REFUND -> {
                    refund += tx.amountMinor
                    catRef[tx.category] = (catRef[tx.category] ?: 0L) + tx.amountMinor
                }
                TxType.TRANSFER -> Unit
            }
        }
        val netExpense = (grossExpense - refund).coerceAtLeast(0L)
        val netCats = (catExp.keys + catRef.keys)
            .mapNotNull { cat ->
                val net = ((catExp[cat] ?: 0L) - (catRef[cat] ?: 0L)).coerceAtLeast(0L)
                if (net > 0L) cat to net else null
            }
            .sortedByDescending { it.second }
        val totalNetCats = netCats.sumOf { it.second }
        val breakdown = netCats.map { (cat, net) ->
            CategorySpendSummary(
                category = cat,
                netAmountMinor = net,
                sharePercent = if (totalNetCats > 0L) (net.toDouble() / totalNetCats.toDouble()) * 100.0 else 0.0
            )
        }
        return DateRangeSummary(
            startDate = startDate,
            endDate = endDate,
            incomeMinor = income,
            netExpenseMinor = netExpense,
            refundMinor = refund,
            netSavingsMinor = income - netExpense,
            transactionCount = inRange.size,
            categoryBreakdown = breakdown
        )
    }

    fun filterAndSortTransactions(
        transactions: List<FinancialTransaction>,
        query: String,
        typeFilter: TxType?,
        categoryFilter: String?,
        monthFilter: String?,
        startDate: String?,
        endDate: String?,
        sortOrder: TxSortOrder
    ): List<FinancialTransaction> {
        val q = query.trim().lowercase(Locale.US)
        val filtered = transactions.filter { tx ->
            val matchType = typeFilter == null || tx.type == typeFilter
            val matchCat = categoryFilter.isNullOrBlank() || tx.category.equals(categoryFilter, ignoreCase = true)
            val matchMonth = monthFilter.isNullOrBlank() || tx.monthKey == monthFilter || tx.occurredOn.startsWith(monthFilter)
            val matchStart = startDate.isNullOrBlank() || tx.occurredOn >= startDate
            val matchEnd = endDate.isNullOrBlank() || tx.occurredOn <= endDate
            val matchQuery = q.isEmpty() ||
                tx.title.lowercase(Locale.US).contains(q) ||
                tx.category.lowercase(Locale.US).contains(q) ||
                tx.notes.lowercase(Locale.US).contains(q)
            matchType && matchCat && matchMonth && matchStart && matchEnd && matchQuery
        }

        return when (sortOrder) {
            TxSortOrder.DATE_DESC -> filtered.sortedWith(
                compareByDescending<FinancialTransaction> { it.occurredOn }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )
            TxSortOrder.DATE_ASC -> filtered.sortedWith(
                compareBy<FinancialTransaction> { it.occurredOn }
                    .thenBy { it.createdAt?.seconds ?: 0L }
            )
            TxSortOrder.AMOUNT_DESC -> filtered.sortedByDescending { it.amountMinor }
            TxSortOrder.AMOUNT_ASC -> filtered.sortedBy { it.amountMinor }
        }
    }

    /**
     * Neutralizes spreadsheet formula injection (CWE-1236) and escapes RFC 4180 CSV cells.
     */
    fun safeCsvCell(raw: String): String {
        val neutralized = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$raw"
        } else {
            raw
        }
        val escaped = neutralized.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n') || escaped.contains('\r')) {
            "\"$escaped\""
        } else {
            escaped
        }
    }

    fun generateSafeCsv(
        transactions: List<FinancialTransaction>,
        accounts: List<FinancialAccount>,
        currency: CurrencyCode
    ): String {
        val accNames = accounts.associate { it.id to it.name }
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Category,Title,Amount (${currency.name}),Account,To Account,Notes")
        val sorted = transactions.sortedByDescending { it.occurredOn }
        for (tx in sorted) {
            val amountStr = minorToEditableMajor(tx.amountMinor)
            sb.append(safeCsvCell(tx.occurredOn)).append(',')
            sb.append(safeCsvCell(tx.type.name)).append(',')
            sb.append(safeCsvCell(tx.category)).append(',')
            sb.append(safeCsvCell(tx.title)).append(',')
            sb.append(amountStr).append(',')
            sb.append(safeCsvCell(accNames[tx.accountId] ?: tx.accountId)).append(',')
            sb.append(safeCsvCell(if (tx.toAccountId.isNotBlank()) accNames[tx.toAccountId] ?: tx.toAccountId else "")).append(',')
            sb.appendLine(safeCsvCell(tx.notes))
        }
        return sb.toString()
    }

    fun generateJsonBackup(
        displayName: String,
        currency: CurrencyCode,
        accounts: List<FinancialAccount>,
        transactions: List<FinancialTransaction>,
        budgets: List<MonthlyBudget>,
        recurring: List<RecurringRule>
    ): String {
        val root = JSONObject().apply {
            put("app", "MyExpenseBook")
            put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
            put("profile", JSONObject().apply {
                put("displayName", displayName)
                put("currencyCode", currency.name)
            })
            put("accounts", JSONArray().apply {
                accounts.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("name", a.name)
                        put("accountType", a.accountType)
                        put("openingBalanceMinor", a.openingBalanceMinor)
                        put("archived", a.archived)
                    })
                }
            })
            put("transactions", JSONArray().apply {
                transactions.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("txType", t.txType)
                        put("amountMinor", t.amountMinor)
                        put("category", t.category)
                        put("title", t.title)
                        put("notes", t.notes)
                        put("occurredOn", t.occurredOn)
                        put("monthKey", t.monthKey)
                        put("accountId", t.accountId)
                        put("toAccountId", t.toAccountId)
                    })
                }
            })
            put("budgets", JSONArray().apply {
                budgets.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("category", b.category)
                        put("monthKey", b.monthKey)
                        put("limitMinor", b.limitMinor)
                    })
                }
            })
            put("recurring", JSONArray().apply {
                recurring.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("txType", r.txType)
                        put("amountMinor", r.amountMinor)
                        put("category", r.category)
                        put("title", r.title)
                        put("accountId", r.accountId)
                        put("dayOfMonth", r.dayOfMonth)
                        put("lastAppliedMonth", r.lastAppliedMonth)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun computeGoalProgress(
        goal: SavingsGoal,
        todayIso: String = todayIsoDate()
    ): SavingsGoalProgress {
        val safeTarget = goal.targetMinor.coerceAtLeast(1L)
        val safeSaved = goal.savedMinor.coerceAtLeast(0L)
        val remaining = (safeTarget - safeSaved).coerceAtLeast(0L)
        val pct = ((safeSaved.toDouble() / safeTarget.toDouble()) * 100.0).coerceAtLeast(0.0)
        val completed = safeSaved >= safeTarget

        val suggestedMonthly = if (!completed && isValidIsoDate(goal.targetDate) && isValidIsoDate(todayIso)) {
            val todayParts = todayIso.split("-")
            val targetParts = goal.targetDate.split("-")
            val monthsDiff = (targetParts[0].toInt() - todayParts[0].toInt()) * 12 +
                (targetParts[1].toInt() - todayParts[1].toInt()) +
                if (targetParts[2].toInt() > todayParts[2].toInt()) 1 else 0
            val divisor = monthsDiff.coerceAtLeast(1)
            ceil(remaining.toDouble() / divisor.toDouble()).toLong().coerceAtLeast(1L)
        } else null

        return SavingsGoalProgress(
            goal = goal,
            percentComplete = pct,
            remainingMinor = remaining,
            completed = completed,
            suggestedMonthlyMinor = suggestedMonthly
        )
    }

    fun quickAmountPresetsMinor(currency: CurrencyCode): List<Long> = when (currency) {
        CurrencyCode.INR -> listOf(5_000L, 10_000L, 25_000L, 50_000L, 100_000L) // ₹50, ₹100, ₹250, ₹500, ₹1000
        CurrencyCode.USD, CurrencyCode.EUR, CurrencyCode.GBP -> listOf(500L, 1_000L, 2_500L, 5_000L, 10_000L) // 5, 10, 25, 50, 100
    }

    fun goalContributionPresetsMinor(currency: CurrencyCode): List<Long> = when (currency) {
        CurrencyCode.INR -> listOf(50_000L, 100_000L, 250_000L, 500_000L) // ₹500, ₹1000, ₹2500, ₹5000
        CurrencyCode.USD, CurrencyCode.EUR, CurrencyCode.GBP -> listOf(2_500L, 5_000L, 10_000L, 25_000L) // 25, 50, 100, 250
    }

    /**
     * Exact minor-unit addition for one-tap amount chips in the transaction and goal editors.
     */
    fun addMinorToEditableAmount(currentMajorText: String, deltaMinor: Long): String {
        val existingMinor = if (currentMajorText.isBlank()) {
            0L
        } else {
            parseSignedMajorToMinor(currentMajorText) ?: 0L
        }
        val updated = (existingMinor + deltaMinor).coerceIn(0L, 100_000_000_000L)
        return minorToEditableMajor(updated)
    }

    /**
     * Formats remaining time until local midnight (next daily AI quota reset), e.g. "6h 14m" or "42m".
     */
    fun formatCountdownUntilMidnight(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val nextMidnight = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMillis = (nextMidnight.timeInMillis - nowMillis).coerceAtLeast(60_000L)
        val totalMinutes = ((diffMillis + 59_999L) / 60_000L).toInt()
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    /**
     * Non-persisted starter quick-add presets shown when the user has not saved custom templates yet.
     */
    fun defaultQuickTemplates(
        accounts: List<FinancialAccount>,
        currency: CurrencyCode
    ): List<QuickTemplate> {
        val defaultAcc = accounts.firstOrNull { !it.archived }?.id.orEmpty()
        val isInr = currency == CurrencyCode.INR
        return listOf(
            QuickTemplate(
                id = "builtin_coffee",
                label = "Coffee",
                txType = TxType.EXPENSE.name,
                amountMinor = if (isInr) 15_000L else 550L,
                category = "Dining",
                title = "Coffee & Snack",
                accountId = defaultAcc
            ),
            QuickTemplate(
                id = "builtin_commute",
                label = "Commute",
                txType = TxType.EXPENSE.name,
                amountMinor = if (isInr) 20_000L else 1_200L,
                category = "Transport",
                title = "Daily Commute",
                accountId = defaultAcc
            ),
            QuickTemplate(
                id = "builtin_groceries",
                label = "Groceries",
                txType = TxType.EXPENSE.name,
                amountMinor = if (isInr) 50_000L else 3_500L,
                category = "Groceries",
                title = "Quick Groceries",
                accountId = defaultAcc
            ),
            QuickTemplate(
                id = "builtin_lunch",
                label = "Lunch",
                txType = TxType.EXPENSE.name,
                amountMinor = if (isInr) 30_000L else 1_500L,
                category = "Dining",
                title = "Lunch",
                accountId = defaultAcc
            )
        )
    }
}

