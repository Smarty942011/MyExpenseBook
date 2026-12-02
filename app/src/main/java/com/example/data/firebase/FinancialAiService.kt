package com.example.data.firebase

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AiStreamChunk(
    val textDelta: String,
    val promptTokens: Int?,
    val outputTokens: Int?,
    val totalTokens: Int?
)

data class AiHistoryTurn(
    val isUser: Boolean,
    val text: String
)

/**
 * Low-token, MyExpenseBook-specialized Gemini assistant powered by Firebase AI Logic.
 * Uses gemini-3.5-flash-lite with tight output caps and sliding-window history.
 */
class FinancialAiService {

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_ID,
            generationConfig = generationConfig {
                temperature = 0.25f
                maxOutputTokens = MAX_OUTPUT_TOKENS
            },
            systemInstruction = content {
                text(SYSTEM_INSTRUCTION)
            }
        )
    }

    fun streamReply(
        ledgerSnapshot: String,
        recentHistory: List<AiHistoryTurn>,
        userMessage: String
    ): Flow<AiStreamChunk> {
        val trimmedHistory = recentHistory.takeLast(MAX_HISTORY_TURNS)
        val contents = mutableListOf<Content>()
        for (turn in trimmedHistory) {
            contents += content(role = if (turn.isUser) "user" else "model") {
                text(turn.text.take(MAX_HISTORY_CHARS_PER_TURN))
            }
        }
        contents += content(role = "user") {
            text(
                buildString {
                    append(ledgerSnapshot)
                    append("\nQ: ")
                    append(userMessage.trim())
                }
            )
        }

        return model.generateContentStream(contents).map { response ->
            val usage = response.usageMetadata
            AiStreamChunk(
                textDelta = response.text.orEmpty(),
                promptTokens = usage?.promptTokenCount,
                outputTokens = usage?.candidatesTokenCount,
                totalTokens = usage?.totalTokenCount
            )
        }
    }

    companion object {
        const val MODEL_ID = "gemini-3.5-flash-lite"
        const val MAX_OUTPUT_TOKENS = 380
        const val MAX_HISTORY_TURNS = 6
        const val MAX_HISTORY_CHARS_PER_TURN = 500

        private const val SYSTEM_INSTRUCTION =
            "You are MyExpenseBook AI, a concise personal finance coach inside the MyExpenseBook app. " +
                "Use ONLY the LEDGER snapshot provided in the user's message—never invent balances, transactions, or budgets. " +
                "Accounting rules: TRANSFER moves money between accounts without counting as income or expense; REFUND offsets category spend. " +
                "Reply in short, scannable bullets (max 120 words unless asked for more) with exact figures in the user's currency. " +
                "If ledger has no transactions, briefly guide the user to record entries or load sample data. " +
                "For non-finance topics, politely redirect to MyExpenseBook finance help in one sentence."
    }
}
