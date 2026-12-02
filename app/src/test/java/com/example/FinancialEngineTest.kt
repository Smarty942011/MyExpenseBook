package com.example

import com.example.data.model.AccountType
import com.example.data.model.BudgetStatus
import com.example.data.model.CurrencyCode
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialTransaction
import com.example.data.model.MonthlyBudget
import com.example.data.model.SavingsGoal
import com.example.data.model.TxSortOrder
import com.example.data.model.TxType
import com.example.data.model.UserProfile
import com.example.domain.FinancialContextCompressor
import com.example.domain.FinancialEngine
import com.example.ui.viewmodel.FinanceDataBundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class FinancialEngineTest {

    @Test
    fun `exact minor unit parsing avoids floating point drift`() {
        val a = FinancialEngine.parsePositiveMajorToMinor("0.10")!!
        val b = FinancialEngine.parsePositiveMajorToMinor("0.20")!!
        val c = FinancialEngine.parsePositiveMajorToMinor("0.30")!!
        assertEquals(30L, a + b)
        assertEquals(c, a + b)
        assertEquals(199999L, FinancialEngine.parsePositiveMajorToMinor("1,999.99"))
        assertNull(FinancialEngine.parsePositiveMajorToMinor("0"))
        assertNull(FinancialEngine.parsePositiveMajorToMinor("-12.50"))
        assertNull(FinancialEngine.parsePositiveMajorToMinor("abc"))
    }

    @Test
    fun `currency formatting respects Indian lakh grouping and Western grouping`() {
        assertEquals("₹1,25,000.50", FinancialEngine.formatMinor(12500050L, CurrencyCode.INR))
        assertEquals("$125,000.50", FinancialEngine.formatMinor(12500050L, CurrencyCode.USD))
        assertEquals("-₹450.05", FinancialEngine.formatMinor(-45005L, CurrencyCode.INR))
        assertEquals("+₹100.00", FinancialEngine.formatMinor(10000L, CurrencyCode.INR, signed = true))
    }

    @Test
    fun `transfers never double-count total balance or inflate income and expense`() {
        val bank = FinancialAccount(id = "acc_bank", name = "Bank", accountType = AccountType.BANK.name, openingBalanceMinor = 100_000L)
        val upi = FinancialAccount(id = "acc_upi", name = "UPI", accountType = AccountType.UPI.name, openingBalanceMinor = 20_000L)

        val txs = listOf(
            FinancialTransaction(
                id = "t1", txType = TxType.INCOME.name, amountMinor = 50_000L,
                category = "Salary", title = "Pay", occurredOn = "2026-11-01", monthKey = "2026-11", accountId = "acc_bank"
            ),
            FinancialTransaction(
                id = "t2", txType = TxType.TRANSFER.name, amountMinor = 30_000L,
                category = "Transfer", title = "Top-up UPI", occurredOn = "2026-11-02", monthKey = "2026-11",
                accountId = "acc_bank", toAccountId = "acc_upi"
            )
        )

        val metrics = FinancialEngine.computeDashboard("2026-11", listOf(bank, upi), txs, emptyList())
        assertEquals(170_000L, metrics.totalBalanceMinor) // 100k + 20k + 50k (transfer invariant!)
        assertEquals(50_000L, metrics.monthIncomeMinor)
        assertEquals(0L, metrics.monthNetExpenseMinor)

        val bankBal = metrics.accountBalances.first { it.account.id == "acc_bank" }.currentBalanceMinor
        val upiBal = metrics.accountBalances.first { it.account.id == "acc_upi" }.currentBalanceMinor
        assertEquals(120_000L, bankBal) // 100k + 50k - 30k
        assertEquals(50_000L, upiBal)   // 20k + 30k
    }

    @Test
    fun `refund reduces category net expense and restores budget headroom accurately`() {
        val acc = FinancialAccount(id = "acc_1", name = "Bank", openingBalanceMinor = 100_000L)
        val txs = listOf(
            FinancialTransaction(
                id = "e1", txType = TxType.EXPENSE.name, amountMinor = 20_000L,
                category = "Shopping", title = "Shoes", occurredOn = "2026-11-05", monthKey = "2026-11", accountId = "acc_1"
            ),
            FinancialTransaction(
                id = "r1", txType = TxType.REFUND.name, amountMinor = 5_000L,
                category = "Shopping", title = "Partial Refund", occurredOn = "2026-11-06", monthKey = "2026-11", accountId = "acc_1"
            )
        )
        val budgets = listOf(
            MonthlyBudget(id = "b1", category = "Shopping", monthKey = "2026-11", limitMinor = 10_000L)
        )

        val metrics = FinancialEngine.computeDashboard("2026-11", listOf(acc), txs, budgets)
        assertEquals(85_000L, metrics.totalBalanceMinor)   // 100k - 20k + 5k
        assertEquals(15_000L, metrics.monthNetExpenseMinor) // 20k - 5k
        assertEquals(5_000L, metrics.monthRefundMinor)
        assertEquals(15_000L, metrics.budgetProgressList.first().spentMinor)
        assertEquals(-5_000L, metrics.budgetProgressList.first().remainingMinor)
        assertEquals(BudgetStatus.EXCEEDED, metrics.budgetProgressList.first().status)
    }

    @Test
    fun `month shifting handles year boundaries accurately`() {
        assertEquals("2025-12", FinancialEngine.shiftMonth("2026-01", -1))
        assertEquals("2027-01", FinancialEngine.shiftMonth("2026-12", 1))
        assertEquals("Nov 2026", FinancialEngine.formatMonthLabel("2026-11"))
    }

    @Test
    fun `csv export neutralizes spreadsheet formula injection`() {
        assertEquals("'=CMD|' /C calc'!A0", FinancialEngine.safeCsvCell("=CMD|' /C calc'!A0"))
        assertEquals("'+SUM(A1:A2)", FinancialEngine.safeCsvCell("+SUM(A1:A2)"))
        assertEquals("\"'@HYPERLINK,test\"", FinancialEngine.safeCsvCell("@HYPERLINK,test"))
        assertEquals("Groceries", FinancialEngine.safeCsvCell("Groceries"))
    }

    @Test
    fun `transaction search, category filter, and sorting work accurately`() {
        val txs = listOf(
            FinancialTransaction(id = "1", txType = TxType.EXPENSE.name, amountMinor = 500L, category = "Dining", title = "Coffee", occurredOn = "2026-11-01", monthKey = "2026-11"),
            FinancialTransaction(id = "2", txType = TxType.EXPENSE.name, amountMinor = 2500L, category = "Dining", title = "Dinner Bistro", occurredOn = "2026-11-05", monthKey = "2026-11"),
            FinancialTransaction(id = "3", txType = TxType.INCOME.name, amountMinor = 90000L, category = "Salary", title = "Payroll", occurredOn = "2026-11-02", monthKey = "2026-11")
        )
        val filtered = FinancialEngine.filterAndSortTransactions(
            transactions = txs,
            query = "bistro",
            typeFilter = TxType.EXPENSE,
            categoryFilter = "Dining",
            monthFilter = "2026-11",
            startDate = null,
            endDate = null,
            sortOrder = TxSortOrder.AMOUNT_DESC
        )
        assertEquals(1, filtered.size)
        assertEquals("2", filtered.first().id)

        val sortedAll = FinancialEngine.filterAndSortTransactions(
            transactions = txs, query = "", typeFilter = null, categoryFilter = null,
            monthFilter = "2026-11", startDate = null, endDate = null, sortOrder = TxSortOrder.AMOUNT_DESC
        )
        assertTrue(sortedAll.first().amountMinor == 90000L)
    }

    @Test
    fun `ai context compressor stays compact and includes accurate budget status`() {
        val acc = FinancialAccount(id = "acc_1", name = "Primary Bank", accountType = AccountType.BANK.name, openingBalanceMinor = 500_000L)
        val txs = (1..20).map { i ->
            FinancialTransaction(
                id = "tx_$i",
                txType = TxType.EXPENSE.name,
                amountMinor = 10_000L,
                category = "Dining",
                title = "Meal #$i",
                occurredOn = String.format("2026-11-%02d", i),
                monthKey = "2026-11",
                accountId = "acc_1"
            )
        }
        val budgets = listOf(MonthlyBudget(id = "b1", category = "Dining", monthKey = "2026-11", limitMinor = 150_000L))
        val metrics = FinancialEngine.computeDashboard("2026-11", listOf(acc), txs, budgets)
        val bundle = FinanceDataBundle(
            profile = UserProfile(id = "u1", userId = "u1", displayName = "Test", currencyCode = CurrencyCode.INR.name),
            accounts = listOf(acc),
            transactions = txs,
            budgets = budgets,
            recurring = emptyList(),
            dashboard = metrics,
            filteredTransactions = txs,
            customRangeSummary = FinancialEngine.computeDateRangeSummary("2026-11-01", "2026-11-30", txs)
        )

        val snapshot = FinancialContextCompressor.buildCompactSnapshot(bundle)
        assertTrue(snapshot.contains("LEDGER[m=2026-11,cur=INR"))
        assertTrue(snapshot.contains("Dining:₹2,000.00/₹1,500.00[OVER]"))
        assertTrue(snapshot.length < 1000) // Strictly token-efficient even with 20+ transactions
        assertEquals(8, snapshot.lines().count { it.startsWith("2026-11-") })
    }

    @Test
    fun `savings goal progress calculates remaining amount, completion, and monthly pace`() {
        val activeGoal = SavingsGoal(
            id = "g1",
            name = "Emergency Fund",
            category = "Emergency Fund",
            targetMinor = 1_200_000L, // 12,000.00
            savedMinor = 600_000L,    // 6,000.00
            targetDate = "2027-05-01"
        )
        val active = FinancialEngine.computeGoalProgress(activeGoal, todayIso = "2026-11-01")
        assertEquals(50.0, active.percentComplete, 0.01)
        assertEquals(600_000L, active.remainingMinor)
        assertFalse(active.completed)
        assertEquals(100_000L, active.suggestedMonthlyMinor) // 600,000 / 6 months

        val doneGoal = activeGoal.copy(savedMinor = 1_300_000L)
        val done = FinancialEngine.computeGoalProgress(doneGoal, todayIso = "2026-11-01")
        assertTrue(done.completed)
        assertEquals(0L, done.remainingMinor)
        assertNull(done.suggestedMonthlyMinor)
    }

    @Test
    fun `one-tap amount chips add exact minor units without floating point error`() {
        val afterFirst = FinancialEngine.addMinorToEditableAmount("", 25_000L)
        assertEquals("250.00", afterFirst)
        val afterSecond = FinancialEngine.addMinorToEditableAmount(afterFirst, 50_000L)
        assertEquals("750.00", afterSecond)
        val afterFractional = FinancialEngine.addMinorToEditableAmount("12.35", 500L)
        assertEquals("17.35", afterFractional)
    }

    @Test
    fun `midnight countdown formats hours and minutes accurately`() {
        val utc = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply {
            set(2026, Calendar.NOVEMBER, 30, 21, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals("2h 30m", FinancialEngine.formatCountdownUntilMidnight(cal.timeInMillis, utc))

        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 18)
        assertEquals("42m", FinancialEngine.formatCountdownUntilMidnight(cal.timeInMillis, utc))
    }
}
