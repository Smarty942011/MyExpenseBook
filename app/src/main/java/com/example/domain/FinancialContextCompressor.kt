package com.example.domain

import com.example.data.model.BudgetStatus
import com.example.data.model.FinancialTransaction
import com.example.ui.viewmodel.FinanceDataBundle
import java.util.Locale

/**
 * Compresses live MyExpenseBook ledger metrics into a minimal, token-efficient digest
 * so the AI assistant gives accurate, grounded financial guidance with minimal token overhead.
 */
object FinancialContextCompressor {

    fun buildCompactSnapshot(bundle: FinanceDataBundle): String {
        val dash = bundle.dashboard
        val currency = bundle.profile.currency
        val sb = StringBuilder(512)

        fun amt(minor: Long): String = FinancialEngine.formatMinor(minor, currency)

        sb.append("LEDGER[m=").append(dash.selectedMonth)
            .append(",cur=").append(currency.name)
            .append(",bal=").append(amt(dash.totalBalanceMinor))
            .append(",inc=").append(amt(dash.monthIncomeMinor))
            .append(",exp=").append(amt(dash.monthNetExpenseMinor))
            .append(",ref=").append(amt(dash.monthRefundMinor))
            .append(",sav=").append(amt(dash.monthNetSavingsMinor))
            .append(",savRate=").append(String.format(Locale.US, "%.1f%%", dash.savingsRatePercent))
            .append(",momExpDelta=").append(amt(dash.comparison.expenseDeltaMinor))
            .append("]\n")

        if (dash.accountBalances.isNotEmpty()) {
            sb.append("ACCOUNTS: ")
            sb.append(
                dash.accountBalances.take(6).joinToString("; ") {
                    "${it.account.name}(${it.account.type.name}):${amt(it.currentBalanceMinor)}"
                }
            )
            sb.append('\n')
        }

        if (dash.categoryBreakdown.isNotEmpty()) {
            sb.append("TOP_SPEND: ")
            sb.append(
                dash.categoryBreakdown.take(5).joinToString("; ") {
                    "${it.category}:${amt(it.netAmountMinor)}(${String.format(Locale.US, "%.0f%%", it.sharePercent)})"
                }
            )
            sb.append('\n')
        }

        if (dash.budgetProgressList.isNotEmpty()) {
            sb.append("BUDGETS: ")
            sb.append(
                dash.budgetProgressList.take(6).joinToString("; ") { b ->
                    val status = when (b.status) {
                        BudgetStatus.EXCEEDED -> "OVER"
                        BudgetStatus.WARNING -> "NEAR"
                        BudgetStatus.HEALTHY -> "OK"
                    }
                    "${b.budget.category}:${amt(b.spentMinor)}/${amt(b.budget.limitMinor)}[$status]"
                }
            )
            sb.append('\n')
        }

        val dueRecurring = bundle.recurring.count { it.lastAppliedMonth != dash.selectedMonth }
        if (bundle.recurring.isNotEmpty()) {
            val recTotal = bundle.recurring.sumOf { it.amountMinor }
            sb.append("RECURRING: ")
                .append(bundle.recurring.size).append(" rules, ")
                .append(dueRecurring).append(" due this month, total=")
                .append(amt(recTotal)).append('\n')
        }

        if (bundle.goalProgressList.isNotEmpty()) {
            sb.append("GOALS: ")
            sb.append(
                bundle.goalProgressList.take(3).joinToString("; ") { g ->
                    "${g.goal.name.take(20)}:${amt(g.goal.savedMinor)}/${amt(g.goal.targetMinor)}(${String.format(Locale.US, "%.0f%%", g.percentComplete)})"
                }
            )
            sb.append('\n')
        }

        val recent = bundle.transactions
            .sortedWith(
                compareByDescending<FinancialTransaction> { it.occurredOn }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )
            .take(8)
        if (recent.isNotEmpty()) {
            sb.append("RECENT_TX(date|type|cat|title|amt):\n")
            recent.forEach { tx ->
                sb.append(tx.occurredOn).append('|')
                    .append(tx.txType).append('|')
                    .append(tx.category).append('|')
                    .append(tx.title.take(28)).append('|')
                    .append(amt(tx.amountMinor)).append('\n')
            }
        } else {
            sb.append("RECENT_TX: none\n")
        }

        return sb.toString().trimEnd()
    }

    fun buildStatusSummary(bundle: FinanceDataBundle): String {
        val dash = bundle.dashboard
        val monthLabel = FinancialEngine.formatMonthLabel(dash.selectedMonth)
        val monthTxCount = bundle.transactions.count {
            it.monthKey == dash.selectedMonth || it.occurredOn.startsWith(dash.selectedMonth)
        }
        val balance = FinancialEngine.formatCompactMinor(dash.totalBalanceMinor, bundle.profile.currency)
        return "$monthLabel · $monthTxCount entries · Net $balance"
    }
}
