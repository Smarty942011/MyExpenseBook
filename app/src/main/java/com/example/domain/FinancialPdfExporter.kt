package com.example.domain

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.model.KhataDirection
import com.example.data.model.KhataEntry
import com.example.data.model.KhataStatus
import com.example.ui.viewmodel.FinanceDataBundle
import java.io.OutputStream
import java.util.Locale

/**
 * Generates a clean, CA-ready multi-section Monthly Financial & Tax Statement PDF completely on-device
 * using Android's native PdfDocument API (zero cloud server upload of statement files).
 */
object FinancialPdfExporter {

    private const val PAGE_WIDTH = 595 // A4 @ 72dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun writeMonthlyStatementPdf(
        bundle: FinanceDataBundle,
        khataEntries: List<KhataEntry>,
        outputStream: OutputStream
    ) {
        val doc = PdfDocument()
        val dash = bundle.dashboard
        val currency = bundle.profile.currency
        val monthLabel = FinancialEngine.formatMonthLabel(dash.selectedMonth)

        val emeraldDark = Color.rgb(6, 78, 59)
        val emeraldLight = Color.rgb(236, 253, 245)
        val ink = Color.rgb(15, 23, 42)
        val muted = Color.rgb(100, 116, 139)
        val border = Color.rgb(226, 232, 240)
        val ruby = Color.rgb(190, 18, 60)

        val headerBgPaint = Paint().apply { color = emeraldDark }
        val cardBgPaint = Paint().apply { color = emeraldLight }
        val linePaint = Paint().apply {
            color = border
            strokeWidth = 1f
        }
        val titleWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitleWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(209, 250, 229)
            textSize = 10f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldDark
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 9.5f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 8.5f
        }
        val amountRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas: Canvas = page.canvas
        var y = 0f

        fun drawFooter(c: Canvas, pNum: Int) {
            c.drawLine(MARGIN, PAGE_HEIGHT - 36f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 36f, linePaint)
            c.drawText(
                "MyExpenseBook · Confidential Financial Statement · Generated On-Device",
                MARGIN,
                PAGE_HEIGHT - 20f,
                mutedPaint
            )
            val rightMuted = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText("Page $pNum", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 20f, rightMuted)
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 54f) {
                drawFooter(canvas, pageNum)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                y = MARGIN + 8f
            }
        }

        // Cover Header Band
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 86f, headerBgPaint)
        canvas.drawText("MyExpenseBook · Financial Statement", MARGIN, 36f, titleWhitePaint)
        canvas.drawText(
            "Period: $monthLabel  |  Holder: ${bundle.profile.displayName.take(40)}  |  Currency: ${currency.name}",
            MARGIN,
            56f,
            subtitleWhitePaint
        )
        canvas.drawText(
            "Generated on ${FinancialEngine.todayIsoDate()} · Exact Minor-Unit Ledger Audit",
            MARGIN,
            72f,
            subtitleWhitePaint
        )
        y = 108f

        // Executive Summary KPI Box
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f, 8f, 8f, cardBgPaint)
        val colW = (PAGE_WIDTH - 2 * MARGIN) / 4f
        val kpis = listOf(
            "Total Net Balance" to FinancialEngine.formatMinor(dash.totalBalanceMinor, currency),
            "Month Income" to FinancialEngine.formatMinor(dash.monthIncomeMinor, currency),
            "Month Net Spend" to FinancialEngine.formatMinor(dash.monthNetExpenseMinor, currency),
            "Net Savings (${String.format(Locale.US, "%.0f%%", dash.savingsRatePercent)})" to
                FinancialEngine.formatMinor(dash.monthNetSavingsMinor, currency, signed = true)
        )
        kpis.forEachIndexed { i, (label, value) ->
            val x = MARGIN + 10f + i * colW
            canvas.drawText(label, x, y + 22f, mutedPaint)
            canvas.drawText(value.take(16), x, y + 44f, boldBodyPaint)
        }
        y += 88f

        // Section 1: Account Balances
        canvas.drawText("1. Account Balances", MARGIN, y, sectionPaint)
        y += 16f
        dash.accountBalances.forEach { acc ->
            ensureSpace(18f)
            canvas.drawText("${acc.account.name} (${acc.account.type.label})", MARGIN, y, bodyPaint)
            canvas.drawText(
                FinancialEngine.formatMinor(acc.currentBalanceMinor, currency),
                PAGE_WIDTH - MARGIN,
                y,
                amountRightPaint
            )
            y += 16f
        }
        y += 10f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 18f

        // Section 2: Category Spending Breakdown
        ensureSpace(40f)
        canvas.drawText("2. Expense Breakdown ($monthLabel)", MARGIN, y, sectionPaint)
        y += 16f
        if (dash.categoryBreakdown.isEmpty()) {
            canvas.drawText("No expenses recorded for this month.", MARGIN, y, mutedPaint)
            y += 16f
        } else {
            dash.categoryBreakdown.forEach { cat ->
                ensureSpace(18f)
                val pct = String.format(Locale.US, "%.1f%%", cat.sharePercent)
                canvas.drawText("${cat.category} ($pct)", MARGIN, y, bodyPaint)
                canvas.drawText(
                    FinancialEngine.formatMinor(cat.netAmountMinor, currency),
                    PAGE_WIDTH - MARGIN,
                    y,
                    amountRightPaint
                )
                y += 16f
            }
        }
        y += 10f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 18f

        // Section 3: Open Udhaar / Party Khata Summary
        val openKhata = khataEntries.filter { it.khataStatus != KhataStatus.SETTLED }
        if (openKhata.isNotEmpty()) {
            ensureSpace(44f)
            canvas.drawText("3. Open Udhaar & Party Khata", MARGIN, y, sectionPaint)
            y += 16f
            val totalLent = openKhata.filter { it.khataDirection == KhataDirection.LENT }.sumOf { it.remainingMinor }
            val totalBorrowed = openKhata.filter { it.khataDirection == KhataDirection.BORROWED }.sumOf { it.remainingMinor }
            canvas.drawText(
                "To Receive: ${FinancialEngine.formatMinor(totalLent, currency)}   |   To Pay: ${FinancialEngine.formatMinor(totalBorrowed, currency)}",
                MARGIN,
                y,
                boldBodyPaint
            )
            y += 18f
            openKhata.take(10).forEach { entry ->
                ensureSpace(16f)
                val dir = if (entry.khataDirection == KhataDirection.LENT) "Receivable" else "Payable"
                canvas.drawText(
                    "${entry.partyName.take(28)} · ${entry.scope.label} ($dir)",
                    MARGIN,
                    y,
                    bodyPaint
                )
                val p = Paint(amountRightPaint).apply {
                    color = if (entry.khataDirection == KhataDirection.LENT) emeraldDark else ruby
                }
                canvas.drawText(
                    FinancialEngine.formatMinor(entry.remainingMinor, currency),
                    PAGE_WIDTH - MARGIN,
                    y,
                    p
                )
                y += 15f
            }
            y += 10f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
            y += 18f
        }

        // Section 4: Month Transaction Register
        ensureSpace(40f)
        val monthTxs = bundle.transactions
            .filter { it.monthKey == dash.selectedMonth || it.occurredOn.startsWith(dash.selectedMonth) }
            .sortedByDescending { it.occurredOn }
        canvas.drawText("4. Transaction Register (${monthTxs.size} entries)", MARGIN, y, sectionPaint)
        y += 16f

        if (monthTxs.isEmpty()) {
            canvas.drawText("No transactions recorded in $monthLabel.", MARGIN, y, mutedPaint)
            y += 16f
        } else {
            monthTxs.take(60).forEach { tx ->
                ensureSpace(16f)
                val line = "${tx.occurredOn}  ·  ${tx.title.take(26)}  [${tx.category.take(14)}]"
                canvas.drawText(line, MARGIN, y, bodyPaint)
                val p = Paint(amountRightPaint).apply {
                    color = if (tx.type.name == "EXPENSE") ruby else emeraldDark
                }
                val prefix = if (tx.type.name == "EXPENSE") "-" else "+"
                canvas.drawText(
                    "$prefix${FinancialEngine.formatMinor(tx.amountMinor, currency)}",
                    PAGE_WIDTH - MARGIN,
                    y,
                    p
                )
                y += 15f
            }
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(page)

        try {
            doc.writeTo(outputStream)
            outputStream.flush()
        } finally {
            doc.close()
        }
    }
}
