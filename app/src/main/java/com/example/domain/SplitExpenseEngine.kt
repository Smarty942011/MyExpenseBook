package com.example.domain

import com.example.data.model.CurrencyCode
import com.example.data.model.SplitExpense
import com.example.data.model.SplitGroup

data class MemberSplitBalance(
    val member: String,
    val totalPaidMinor: Long,
    val totalShareMinor: Long,
    val netMinor: Long // Positive = owed to them; Negative = they owe
)

data class SplitSettlementTransfer(
    val fromMember: String,
    val toMember: String,
    val amountMinor: Long
)

data class GroupSplitSummary(
    val group: SplitGroup,
    val expenses: List<SplitExpense>,
    val totalSpendMinor: Long,
    val memberBalances: List<MemberSplitBalance>,
    val simplifiedTransfers: List<SplitSettlementTransfer>
)

/**
 * Exact minor-unit integer Splitwise-style expense splitter engine.
 * Guarantees zero penny loss via fair remainder distribution and computes
 * minimum-transfer settlements using greedy creditor-debtor matching.
 */
object SplitExpenseEngine {

    fun computeGroupSummary(
        group: SplitGroup,
        allExpenses: List<SplitExpense>
    ): GroupSplitSummary {
        val groupExpenses = allExpenses
            .filter { it.groupId == group.id }
            .sortedWith(
                compareByDescending<SplitExpense> { it.occurredOn }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )

        val memberOrder = linkedSetOf<String>()
        group.members.forEach { m -> if (m.isNotBlank()) memberOrder.add(m.trim()) }
        groupExpenses.forEach { exp ->
            if (exp.paidBy.isNotBlank()) memberOrder.add(exp.paidBy.trim())
            exp.participants.forEach { p -> if (p.isNotBlank()) memberOrder.add(p.trim()) }
        }

        val paidMap = mutableMapOf<String, Long>().apply {
            memberOrder.forEach { this[it] = 0L }
        }
        val shareMap = mutableMapOf<String, Long>().apply {
            memberOrder.forEach { this[it] = 0L }
        }

        var totalSpend = 0L
        for (exp in groupExpenses) {
            if (exp.amountMinor <= 0L) continue
            totalSpend += exp.amountMinor
            val payer = exp.paidBy.trim()
            paidMap[payer] = (paidMap[payer] ?: 0L) + exp.amountMinor

            val validParticipants = exp.participants.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            if (validParticipants.isNotEmpty()) {
                val count = validParticipants.size.toLong()
                val baseShare = exp.amountMinor / count
                val remainder = (exp.amountMinor % count).toInt()
                validParticipants.forEachIndexed { idx, participant ->
                    val share = baseShare + if (idx < remainder) 1L else 0L
                    shareMap[participant] = (shareMap[participant] ?: 0L) + share
                }
            }
        }

        val balances = memberOrder.map { member ->
            val paid = paidMap[member] ?: 0L
            val share = shareMap[member] ?: 0L
            MemberSplitBalance(
                member = member,
                totalPaidMinor = paid,
                totalShareMinor = share,
                netMinor = paid - share
            )
        }

        val transfers = computeMinimalTransfers(balances)

        return GroupSplitSummary(
            group = group,
            expenses = groupExpenses,
            totalSpendMinor = totalSpend,
            memberBalances = balances,
            simplifiedTransfers = transfers
        )
    }

    private fun computeMinimalTransfers(balances: List<MemberSplitBalance>): List<SplitSettlementTransfer> {
        data class MutableNode(val name: String, var amount: Long)

        val debtors = balances
            .filter { it.netMinor < 0L }
            .map { MutableNode(it.member, -it.netMinor) }
            .sortedByDescending { it.amount }
            .toMutableList()

        val creditors = balances
            .filter { it.netMinor > 0L }
            .map { MutableNode(it.member, it.netMinor) }
            .sortedByDescending { it.amount }
            .toMutableList()

        val transfers = mutableListOf<SplitSettlementTransfer>()
        var dIdx = 0
        var cIdx = 0
        while (dIdx < debtors.size && cIdx < creditors.size) {
            val debtor = debtors[dIdx]
            val creditor = creditors[cIdx]
            val settle = minOf(debtor.amount, creditor.amount)
            if (settle > 0L) {
                transfers += SplitSettlementTransfer(
                    fromMember = debtor.name,
                    toMember = creditor.name,
                    amountMinor = settle
                )
            }
            debtor.amount -= settle
            creditor.amount -= settle
            if (debtor.amount == 0L) dIdx++
            if (creditor.amount == 0L) cIdx++
        }
        return transfers
    }

    fun buildSettlementShareText(
        summary: GroupSplitSummary,
        currency: CurrencyCode
    ): String = buildString {
        appendLine("${summary.group.name} · Group Settlement Summary")
        appendLine("Total Group Spend: ${FinancialEngine.formatMinor(summary.totalSpendMinor, currency)}")
        appendLine()
        if (summary.simplifiedTransfers.isEmpty()) {
            appendLine("Everyone is settled up!")
        } else {
            appendLine("Simplified Payments:")
            summary.simplifiedTransfers.forEachIndexed { idx, t ->
                appendLine("${idx + 1}. ${t.fromMember} pays ${t.toMember}: ${FinancialEngine.formatMinor(t.amountMinor, currency)}")
            }
        }
        appendLine()
        append("Tracked with MyExpenseBook")
    }
}
