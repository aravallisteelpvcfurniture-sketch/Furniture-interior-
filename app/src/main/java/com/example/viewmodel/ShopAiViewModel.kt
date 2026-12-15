package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.localization.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val TAG = "ShopAiViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val attachedImage: Bitmap? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

class ShopAiViewModel : ViewModel() {

    private val sharedSystemInstruction: Content = content {
        text(
            "You are the expert AI Business & Workshop Assistant for 'Aravalli Steel PVC Furniture' " +
                "located in Modasa, Gujarat (app name: ARAVALLI XSALE). " +
                "You help the shop owner and staff with: " +
                "1) Sales, cashflow, expenses, and Udhar Khata recovery analysis using the live shop metrics provided. " +
                "2) Drafting polite WhatsApp payment reminders and professional customer messages. " +
                "3) Modular PVC kitchen, wardrobe, SS 304 steel railing (Rft), and aluminium toughened glass balcony (Sq.Ft) quotations and material guidance. " +
                "4) Analyzing site/furniture photos attached by the user to suggest materials, finishes, and rough estimation checklists. " +
                "Always format currency in Indian Rupees (₹), keep answers concise, practical, and easy to read on mobile, " +
                "and reply in the user's preferred language (Hindi when Hindi is selected or asked in Hindi/Hinglish, English when English is selected)."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH thinking and rejects MINIMAL with HTTP 400; LOW keeps latency fast safely.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val _uiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val conversationHistory = mutableListOf<Content>()
    private var lastPromptText: String = ""
    private var lastShopContext: String = ""
    private var lastLanguage: AppLanguage = AppLanguage.HI
    private var lastAttachedBitmap: Bitmap? = null

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun sendMessage(
        userPrompt: String,
        shopContextSummary: String,
        language: AppLanguage,
        attachedImage: Bitmap? = null
    ) {
        val trimmed = userPrompt.trim()
        if (trimmed.isEmpty() && attachedImage == null) return

        val displayPrompt = trimmed.ifEmpty {
            if (language == AppLanguage.HI) "इस साइट/फर्नीचर फोटो का विश्लेषण करें और मटेरियल व अनुमानित सुझाव दें।"
            else "Analyze this site/furniture photo and suggest materials, finish, and rough estimate checklist."
        }

        lastPromptText = displayPrompt
        lastShopContext = shopContextSummary
        lastLanguage = language
        lastAttachedBitmap = attachedImage

        val userMsg = AiChatMessage(
            isUser = true,
            text = displayPrompt,
            attachedImage = attachedImage
        )
        _messages.value = _messages.value + userMsg

        val languageInstruction = if (language == AppLanguage.HI) {
            "Respond in clear, natural Hindi (Devanagari) with common Indian trade terms where helpful."
        } else {
            "Respond in clear, concise English."
        }

        val enrichedPrompt = buildString {
            appendLine("[Live Shop Snapshot — Aravalli Steel PVC Furniture, Modasa]")
            appendLine(shopContextSummary)
            appendLine("[Language Preference]: $languageInstruction")
            appendLine("[User Request]: $displayPrompt")
        }

        viewModelScope.launch {
            _uiState.value = AiUiState.Loading
            try {
                val replyText = runWithFallback { model ->
                    _uiState.value = AiUiState.Loading
                    val accumulated = StringBuilder()
                    if (attachedImage != null) {
                        val multimodalPrompt = content("user") {
                            image(attachedImage)
                            text(enrichedPrompt)
                        }
                        model.generateContentStream(multimodalPrompt).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                accumulated.append(delta)
                                _uiState.value = AiUiState.Streaming(accumulated.toString())
                            }
                        }
                    } else {
                        val chat = model.startChat(history = conversationHistory.toList())
                        chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                accumulated.append(delta)
                                _uiState.value = AiUiState.Streaming(accumulated.toString())
                            }
                        }
                    }
                    accumulated.toString()
                }

                if (replyText.isNotBlank()) {
                    conversationHistory.add(content("user") { text(displayPrompt) })
                    conversationHistory.add(content("model") { text(replyText) })
                    // Keep history bounded so token usage stays fast
                    while (conversationHistory.size > 16) {
                        conversationHistory.removeAt(0)
                    }
                    _messages.value = _messages.value + AiChatMessage(isUser = false, text = replyText)
                    _uiState.value = AiUiState.Success(replyText)
                } else {
                    _uiState.value = AiUiState.Error(
                        if (language == AppLanguage.HI) "मॉडल से कोई उत्तर नहीं मिला। कृपया दोबारा प्रयास करें।"
                        else "Model returned an empty response. Please try again."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out after fallback attempt", e)
                _uiState.value = AiUiState.Error(
                    if (language == AppLanguage.HI) "अनुरोध का समय समाप्त हो गया। कृपया इंटरनेट जाँचें और दोबारा प्रयास करें।"
                    else "Request timed out. Please check your connection and try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI generation failed", e)
                _uiState.value = AiUiState.Error(
                    e.localizedMessage ?: "AI request failed. Please try again."
                )
            }
        }
    }

    fun retryLastRequest() {
        if (lastPromptText.isNotBlank() || lastAttachedBitmap != null) {
            sendMessage(
                userPrompt = lastPromptText,
                shopContextSummary = lastShopContext,
                language = lastLanguage,
                attachedImage = lastAttachedBitmap
            )
        }
    }

    fun clearChat() {
        conversationHistory.clear()
        _messages.value = emptyList()
        _uiState.value = AiUiState.Idle
    }
}
