package com.example.data.firebase

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.CurrencyCode
import com.example.data.model.FinanceCategories
import com.example.data.model.TxType
import com.example.domain.FinancialEngine
import com.example.ui.viewmodel.FinanceDataBundle
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class ParsedExpenseDraft(
    val title: String,
    val amountMinor: Long,
    val txType: TxType,
    val category: String,
    val occurredOn: String,
    val notes: String,
    val confidenceNote: String
)

data class MoneyLeakItem(
    val name: String,
    val category: String,
    val monthlyCostMinor: Long,
    val annualCostMinor: Long,
    val severity: String, // HIGH, MEDIUM, LOW
    val reason: String
)

data class MoneyLeakAuditReport(
    val healthScore: Int,
    val estimatedAnnualWasteMinor: Long,
    val headline: String,
    val leaks: List<MoneyLeakItem>,
    val actionSteps: List<String>
)

/**
 * Keyless Firebase AI Logic Power Studio powered by gemini-3.5-flash-lite + App Check:
 *  1. Multimodal Receipt Scanner (Bitmap -> strict JSON schema -> prefilled TransactionDraft)
 *  2. Natural-Language Voice/Text Expense Parser (English + Hinglish -> TransactionDraft)
 *  3. AI Subscription & "Money Leak" Radar (Ledger + Recurring -> structured Waste & Health Score)
 */
class AiPowerService {

    private val receiptAndVoiceSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Short merchant or payee name (1-80 chars)"),
                "amountMajor" to Schema.double(description = "Positive numeric total amount in major currency units"),
                "txType" to Schema.enumeration(
                    values = listOf("EXPENSE", "INCOME", "REFUND"),
                    description = "Transaction direction"
                ),
                "category" to Schema.enumeration(
                    values = FinanceCategories.allCategories,
                    description = "Best matching category"
                ),
                "occurredOn" to Schema.string(description = "YYYY-MM-DD date on receipt, or empty string if unknown"),
                "notes" to Schema.string(description = "Brief item summary or payment method note (max 150 chars)"),
                "confidenceNote" to Schema.string(description = "1-line summary of what was extracted")
            ),
            optionalProperties = listOf("occurredOn", "notes")
        )
    }

    private val leakAuditSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "healthScore" to Schema.integer(description = "Overall financial health score from 0 to 100"),
                "estimatedAnnualWasteMajor" to Schema.double(description = "Estimated yearly avoidable spend/subscription waste in major currency units"),
                "headline" to Schema.string(description = "One crisp executive insight sentence"),
                "leaks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "name" to Schema.string(description = "Subscription, recurring charge, or spending leak name"),
                            "category" to Schema.string(description = "Category name"),
                            "monthlyCostMajor" to Schema.double(description = "Estimated monthly cost in major currency units"),
                            "severity" to Schema.enumeration(values = listOf("HIGH", "MEDIUM", "LOW")),
                            "reason" to Schema.string(description = "Short explanation why this is a money leak")
                        )
                    ),
                    description = "Top 1 to 4 subscription or spending leaks found"
                ),
                "actionSteps" to Schema.array(
                    items = Schema.string(),
                    description = "Exactly 3 concrete, actionable steps to save money next month"
                )
            )
        )
    }

    private val expenseExtractorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_ID,
            generationConfig = generationConfig {
                temperature = 0.1f
                maxOutputTokens = 320
                responseMimeType = "application/json"
                responseSchema = receiptAndVoiceSchema
            }
        )
    }

    private val leakRadarModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_ID,
            generationConfig = generationConfig {
                temperature = 0.25f
                maxOutputTokens = 700
                responseMimeType = "application/json"
                responseSchema = leakAuditSchema
            }
        )
    }

    suspend fun scanReceipt(bitmap: Bitmap, currency: CurrencyCode): Result<ParsedExpenseDraft> {
        return try {
            val scaled = downscaleForVision(bitmap, maxDim = 1024)
            val today = FinancialEngine.todayIsoDate()
            val response = withTimeout(TIMEOUT_MS) {
                expenseExtractorModel.generateContent(
                    content {
                        image(scaled)
                        text(
                            "Extract the receipt or payment screenshot details for an expense tracker. " +
                                "User currency is ${currency.name} (${currency.symbol}). Today is $today. " +
                                "Return exact final payable total in amountMajor, concise merchant title, best category, and YYYY-MM-DD date if visible."
                        )
                    }
                )
            }
            val raw = response.text?.trim() ?: throw IllegalStateException("AI returned an empty receipt response.")
            Result.success(parseExpenseJson(raw, today))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Receipt scan timed out", e)
            Result.failure(IllegalStateException("Receipt scan timed out. Please try a clearer photo."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Receipt scan failed", e)
            Result.failure(e)
        }
    }

    suspend fun parseVoiceExpense(transcript: String, currency: CurrencyCode): Result<ParsedExpenseDraft> {
        val cleaned = transcript.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Speak or type an expense phrase first."))
        }
        return try {
            val today = FinancialEngine.todayIsoDate()
            val response = withTimeout(TIMEOUT_MS) {
                expenseExtractorModel.generateContent(
                    "Parse this spoken personal finance entry (may be English or Hinglish/Hindi) into a single transaction. " +
                        "User currency: ${currency.name} (${currency.symbol}). Today's date: $today. " +
                        "Input: \"$cleaned\""
                )
            }
            val raw = response.text?.trim() ?: throw IllegalStateException("AI returned an empty voice parse response.")
            Result.success(parseExpenseJson(raw, today))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Voice parse timed out", e)
            Result.failure(IllegalStateException("Voice parsing timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice parse failed", e)
            Result.failure(e)
        }
    }

    suspend fun runMoneyLeakAudit(bundle: FinanceDataBundle): Result<MoneyLeakAuditReport> {
        return try {
            val dash = bundle.dashboard
            val currency = bundle.profile.currency
            val month = dash.selectedMonth
            val recentExpenses = bundle.transactions
                .filter { it.type == TxType.EXPENSE }
                .sortedByDescending { it.occurredOn }
                .take(40)

            val summaryPrompt = buildString {
                appendLine("You are MyExpenseBook's AI Subscription & Money Leak Radar.")
                appendLine("Analyze this user's real financial data and detect forgotten subscriptions, recurring drain, impulse leaks, and savings opportunities.")
                appendLine("Currency: ${currency.name} (${currency.symbol}). Selected Month: $month")
                appendLine("Monthly Income: ${FinancialEngine.minorToEditableMajor(dash.monthIncomeMinor)}")
                appendLine("Monthly Net Expense: ${FinancialEngine.minorToEditableMajor(dash.monthNetExpenseMinor)}")
                appendLine("Savings Rate: ${dash.savingsRatePercent.roundToInt()}%")
                appendLine("Category Breakdown:")
                dash.categoryBreakdown.take(8).forEach { c ->
                    appendLine("- ${c.category}: ${FinancialEngine.minorToEditableMajor(c.netAmountMinor)} (${c.sharePercent.roundToInt()}%)")
                }
                appendLine("Recurring Bills (${bundle.recurring.size}):")
                bundle.recurring.take(15).forEach { r ->
                    appendLine("- ${r.title} [${r.category}]: ${FinancialEngine.minorToEditableMajor(r.amountMinor)}/mo (day ${r.dayOfMonth})")
                }
                appendLine("Recent Expenses (${recentExpenses.size}):")
                recentExpenses.forEach { t ->
                    appendLine("- ${t.occurredOn} | ${t.title} [${t.category}]: ${FinancialEngine.minorToEditableMajor(t.amountMinor)}")
                }
                if (recentExpenses.isEmpty() && bundle.recurring.isEmpty()) {
                    appendLine("NOTE: User has very few entries yet; provide a starter health score and 3 practical leak-prevention tips with 0 waste.")
                }
            }

            val response = withTimeout(TIMEOUT_MS) {
                leakRadarModel.generateContent(summaryPrompt)
            }
            val raw = response.text?.trim() ?: throw IllegalStateException("AI returned an empty audit report.")
            val json = JSONObject(raw)

            val score = json.optInt("healthScore", 70).coerceIn(0, 100)
            val wasteMajor = json.optDouble("estimatedAnnualWasteMajor", 0.0).coerceAtLeast(0.0)
            val headline = json.optString("headline", "Your spending radar is ready.").take(180)

            val leaksArray = json.optJSONArray("leaks")
            val leaks = mutableListOf<MoneyLeakItem>()
            if (leaksArray != null) {
                for (i in 0 until leaksArray.length()) {
                    val obj = leaksArray.optJSONObject(i) ?: continue
                    val monthlyMajor = obj.optDouble("monthlyCostMajor", 0.0).coerceAtLeast(0.0)
                    val monthlyMinor = (monthlyMajor * 100.0).roundToLong().coerceAtLeast(0L)
                    leaks += MoneyLeakItem(
                        name = obj.optString("name", "Recurring Spend").take(60),
                        category = obj.optString("category", "Subscriptions").take(40),
                        monthlyCostMinor = monthlyMinor,
                        annualCostMinor = monthlyMinor * 12L,
                        severity = obj.optString("severity", "MEDIUM").uppercase(),
                        reason = obj.optString("reason", "Review frequency and necessity.").take(160)
                    )
                }
            }

            val stepsArray = json.optJSONArray("actionSteps")
            val steps = mutableListOf<String>()
            if (stepsArray != null) {
                for (i in 0 until stepsArray.length()) {
                    val s = stepsArray.optString(i).trim()
                    if (s.isNotEmpty()) steps += s.take(180)
                }
            }

            Result.success(
                MoneyLeakAuditReport(
                    healthScore = score,
                    estimatedAnnualWasteMinor = (wasteMajor * 100.0).roundToLong().coerceAtLeast(0L),
                    headline = headline,
                    leaks = leaks,
                    actionSteps = steps.ifEmpty {
                        listOf("Review recurring bills weekly and cancel unused subscriptions.")
                    }
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Money leak audit timed out", e)
            Result.failure(IllegalStateException("AI Money Leak Audit timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Money leak audit failed", e)
            Result.failure(e)
        }
    }

    private fun parseExpenseJson(rawJson: String, fallbackDate: String): ParsedExpenseDraft {
        val json = JSONObject(rawJson)
        val title = json.optString("title", "Scanned Receipt").trim().ifBlank { "Scanned Receipt" }.take(100)
        val amountMajor = json.optDouble("amountMajor", 0.0)
        val amountMinor = (amountMajor * 100.0).roundToLong().coerceAtLeast(100L)
        val txType = TxType.fromRaw(json.optString("txType", TxType.EXPENSE.name))
        val rawCategory = json.optString("category", "General").trim()
        val category = if (rawCategory in FinanceCategories.allCategories) rawCategory else "General"
        val rawDate = json.optString("occurredOn", "").trim()
        val validDate = if (FinancialEngine.isValidIsoDate(rawDate)) rawDate else fallbackDate
        val notes = json.optString("notes", "").trim().take(300)
        val confidence = json.optString("confidenceNote", "Extracted via MyExpenseBook AI").trim().take(120)

        return ParsedExpenseDraft(
            title = title,
            amountMinor = amountMinor,
            txType = if (txType == TxType.TRANSFER) TxType.EXPENSE else txType,
            category = category,
            occurredOn = validDate,
            notes = notes,
            confidenceNote = confidence
        )
    }

    private fun downscaleForVision(source: Bitmap, maxDim: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDim) return source
        val scale = maxDim.toFloat() / largest.toFloat()
        val targetW = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (source.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    companion object {
        private const val TAG = "AiPowerService"
        const val MODEL_ID = "gemini-3.5-flash-lite"
        private const val TIMEOUT_MS = 60_000L
    }
}
