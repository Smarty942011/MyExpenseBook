package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AiHistoryTurn
import com.example.data.firebase.DailyAiLimitExceededException
import com.example.data.firebase.FinanceRepository
import com.example.data.firebase.FinancialAiService
import com.example.domain.FinancialContextCompressor
import com.example.domain.FinancialEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val totalTokens: Int? = null
)

sealed interface AiChatStatus {
    data object Idle : AiChatStatus
    data object Loading : AiChatStatus
    data object Streaming : AiChatStatus
    data class Error(val message: String, val retryPrompt: String?) : AiChatStatus
}

data class AiChatUiState(
    val messages: List<AiChatMessage> = emptyList(),
    val status: AiChatStatus = AiChatStatus.Idle,
    val sessionTotalTokens: Int = 0,
    val usedToday: Int = 0,
    val baseDailyLimit: Int = AiChatViewModel.DAILY_MESSAGE_LIMIT,
    val bonusToday: Int = 0,
    val midnightCountdown: String = FinancialEngine.formatCountdownUntilMidnight()
) {
    val dailyLimit: Int get() = baseDailyLimit + bonusToday
    val remainingToday: Int get() = (dailyLimit - usedToday).coerceAtLeast(0)
    val isLimitReached: Boolean get() = remainingToday <= 0
}

@OptIn(ExperimentalCoroutinesApi::class)
class AiChatViewModel(
    private val repository: FinanceRepository,
    private val currentUserId: String,
    private val aiService: FinancialAiService = FinancialAiService()
) : ViewModel() {

    private val _todayDateKey = MutableStateFlow(FinancialEngine.todayIsoDate())

    private val _uiState = MutableStateFlow(AiChatUiState())
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null

    init {
        // Real-time Firestore observer for today's AI usage counter (automatically switches at midnight)
        viewModelScope.launch {
            _todayDateKey
                .flatMapLatest { dateKey ->
                    repository.observeAiUsageToday(currentUserId, dateKey)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Unable to observe daily AI quota", e)
                }
                .collect { usage ->
                    val bonus = (usage?.bonusLimit ?: 0L).toInt().coerceIn(0, 45)
                    val maxAllowed = DAILY_MESSAGE_LIMIT + bonus
                    val count = (usage?.messageCount ?: 0L).toInt().coerceIn(0, maxAllowed)
                    _uiState.update { state ->
                        state.copy(
                            usedToday = count,
                            bonusToday = bonus
                        )
                    }
                }
        }

        // Lightweight 30-second ticker to refresh countdown and auto-unlock right after local midnight
        viewModelScope.launch {
            while (isActive) {
                val nowDate = FinancialEngine.todayIsoDate()
                if (_todayDateKey.value != nowDate) {
                    _todayDateKey.value = nowDate
                }
                val countdown = FinancialEngine.formatCountdownUntilMidnight()
                _uiState.update { state ->
                    if (state.midnightCountdown != countdown) {
                        state.copy(midnightCountdown = countdown)
                    } else state
                }
                delay(30_000L)
            }
        }
    }

    fun sendMessage(rawPrompt: String, bundle: FinanceDataBundle?) {
        val prompt = rawPrompt.trim().take(MAX_USER_INPUT_CHARS)
        if (prompt.isEmpty()) return

        // Refresh date key in case user returned right after midnight
        val todayKey = FinancialEngine.todayIsoDate()
        if (_todayDateKey.value != todayKey) {
            _todayDateKey.value = todayKey
        }

        if (_uiState.value.isLimitReached) {
            return
        }

        if (bundle == null) {
            _uiState.update {
                it.copy(
                    status = AiChatStatus.Error(
                        message = "Waiting for your ledger to finish syncing before starting AI analysis.",
                        retryPrompt = prompt
                    )
                )
            }
            return
        }

        // Prevent overlapping concurrent requests
        if (_uiState.value.status is AiChatStatus.Loading || _uiState.value.status is AiChatStatus.Streaming) {
            return
        }

        val priorHistory = _uiState.value.messages
            .filter { !it.isStreaming && it.text.isNotBlank() }
            .map { AiHistoryTurn(isUser = it.isUser, text = it.text) }

        val ledgerSnapshot = FinancialContextCompressor.buildCompactSnapshot(bundle)

        _uiState.update { it.copy(status = AiChatStatus.Loading) }

        activeJob = viewModelScope.launch {
            // Atomically reserve 1 daily message slot in Firestore (server-rule-enforced <= 15/day)
            val quotaResult = repository.consumeAiMessageQuota(
                userId = currentUserId,
                dateKey = todayKey,
                dailyLimit = DAILY_MESSAGE_LIMIT
            )

            val updatedCount = quotaResult.getOrElse { err ->
                if (err is DailyAiLimitExceededException) {
                    _uiState.update { state ->
                        state.copy(
                            usedToday = err.dailyLimit,
                            status = AiChatStatus.Idle,
                            midnightCountdown = FinancialEngine.formatCountdownUntilMidnight()
                        )
                    }
                } else {
                    Log.e(TAG, "Failed to reserve AI quota slot", err)
                    _uiState.update {
                        it.copy(
                            status = AiChatStatus.Error(
                                message = err.localizedMessage ?: "Could not verify daily chat quota. Check your connection and retry.",
                                retryPrompt = prompt
                            )
                        )
                    }
                }
                return@launch
            }

            val userMsg = AiChatMessage(isUser = true, text = prompt)
            val assistantMsgId = UUID.randomUUID().toString()
            val assistantPlaceholder = AiChatMessage(
                id = assistantMsgId,
                isUser = false,
                text = "",
                isStreaming = true
            )

            _uiState.update { state ->
                state.copy(
                    usedToday = updatedCount.coerceIn(0, state.dailyLimit),
                    messages = state.messages + userMsg + assistantPlaceholder,
                    status = AiChatStatus.Loading
                )
            }

            val accumulated = StringBuilder()
            var finalTotalTokens: Int? = null

            try {
                withTimeout(INFERENCE_TIMEOUT_MS) {
                    aiService.streamReply(
                        ledgerSnapshot = ledgerSnapshot,
                        recentHistory = priorHistory,
                        userMessage = prompt
                    ).collect { chunk ->
                        if (chunk.textDelta.isNotEmpty()) {
                            accumulated.append(chunk.textDelta)
                        }
                        if (chunk.totalTokens != null && chunk.totalTokens > 0) {
                            finalTotalTokens = chunk.totalTokens
                        }
                        val currentText = accumulated.toString()
                        _uiState.update { state ->
                            state.copy(
                                status = AiChatStatus.Streaming,
                                messages = state.messages.map { msg ->
                                    if (msg.id == assistantMsgId) {
                                        msg.copy(
                                            text = currentText,
                                            isStreaming = true,
                                            totalTokens = finalTotalTokens ?: msg.totalTokens
                                        )
                                    } else msg
                                }
                            )
                        }
                    }
                }

                val finalText = accumulated.toString().trim()
                if (finalText.isEmpty()) {
                    removeEmptyAssistantPlaceholder(assistantMsgId)
                    _uiState.update {
                        it.copy(
                            status = AiChatStatus.Error(
                                message = "The assistant returned an empty response. Please try again.",
                                retryPrompt = prompt
                            )
                        )
                    }
                } else {
                    _uiState.update { state ->
                        state.copy(
                            status = AiChatStatus.Idle,
                            sessionTotalTokens = state.sessionTotalTokens + (finalTotalTokens ?: 0),
                            messages = state.messages.map { msg ->
                                if (msg.id == assistantMsgId) {
                                    msg.copy(
                                        text = finalText,
                                        isStreaming = false,
                                        totalTokens = finalTotalTokens
                                    )
                                } else msg
                            }
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                finalizeOrRemoveOnError(assistantMsgId, accumulated.toString())
                _uiState.update {
                    it.copy(
                        status = AiChatStatus.Error(
                            message = "Response timed out after 60 seconds. Tap Retry to try again.",
                            retryPrompt = prompt
                        )
                    )
                }
            } catch (e: CancellationException) {
                val partial = accumulated.toString().trim()
                if (partial.isNotEmpty()) {
                    _uiState.update { state ->
                        state.copy(
                            status = AiChatStatus.Idle,
                            messages = state.messages.map { msg ->
                                if (msg.id == assistantMsgId) msg.copy(text = partial, isStreaming = false) else msg
                            }
                        )
                    }
                } else {
                    removeEmptyAssistantPlaceholder(assistantMsgId)
                    _uiState.update { it.copy(status = AiChatStatus.Idle) }
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI Logic generation failed", e)
                finalizeOrRemoveOnError(assistantMsgId, accumulated.toString())
                _uiState.update {
                    it.copy(
                        status = AiChatStatus.Error(
                            message = e.localizedMessage ?: "AI request failed. Please verify connectivity and try again.",
                            retryPrompt = prompt
                        )
                    )
                }
            }
        }
    }

    fun stopGeneration() {
        activeJob?.cancel()
        activeJob = null
    }

    fun clearChat() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update { state ->
            state.copy(
                messages = emptyList(),
                status = AiChatStatus.Idle,
                sessionTotalTokens = 0
            )
        }
    }

    fun dismissError() {
        _uiState.update { state ->
            if (state.status is AiChatStatus.Error) state.copy(status = AiChatStatus.Idle) else state
        }
    }

    private fun removeEmptyAssistantPlaceholder(assistantMsgId: String) {
        _uiState.update { state ->
            state.copy(messages = state.messages.filterNot { it.id == assistantMsgId })
        }
    }

    private fun finalizeOrRemoveOnError(assistantMsgId: String, partial: String) {
        val trimmed = partial.trim()
        if (trimmed.isEmpty()) {
            removeEmptyAssistantPlaceholder(assistantMsgId)
        } else {
            _uiState.update { state ->
                state.copy(
                    messages = state.messages.map { msg ->
                        if (msg.id == assistantMsgId) msg.copy(text = trimmed, isStreaming = false) else msg
                    }
                )
            }
        }
    }

    companion object {
        private const val TAG = "AiChatViewModel"
        private const val INFERENCE_TIMEOUT_MS = 60_000L
        const val DAILY_MESSAGE_LIMIT = 15
        const val MAX_USER_INPUT_CHARS = 400
    }
}
