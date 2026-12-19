package com.poruasathi.app.data.remote

import com.poruasathi.app.data.prefs.ApiKeyStore
import com.poruasathi.app.data.prefs.AppPreferences
import com.poruasathi.app.data.prefs.UserSettings
import com.poruasathi.app.domain.RetryPolicy
import com.poruasathi.app.domain.model.RateLimitStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Throttled, retry-aware wrapper around GeminiApiService.
 * Handles free-tier rate limits with exponential backoff and exposes UI status.
 */
@Singleton
class GeminiRepository @Inject constructor(
    private val api: GeminiApiService,
    private val apiKeyStore: ApiKeyStore,
    private val appPreferences: AppPreferences,
    private val networkMonitor: NetworkMonitor
) {
    private val _rateLimitStatus = MutableStateFlow<RateLimitStatus>(RateLimitStatus.Idle)
    val rateLimitStatus: StateFlow<RateLimitStatus> = _rateLimitStatus.asStateFlow()

    suspend fun testApiKey(candidateKey: String): Result<Boolean> {
        if (!networkMonitor.isOnline()) {
            return Result.failure(OfflineException())
        }
        val settings = appPreferences.settingsFlow.first()
        return runCatching {
            val response = api.generateContent(
                model = settings.textModel,
                apiKey = candidateKey.trim(),
                request = GenerateContentRequest(
                    contents = listOf(GeminiContent(parts = listOf(GeminiPart("Reply with OK")))),
                    generationConfig = GenerationConfig(temperature = 0f)
                )
            )
            if (response.isSuccessful) {
                true
            } else {
                throw ApiException(response.code(), "API key test failed (HTTP ${response.code()})")
            }
        }
    }

    suspend fun generateText(
        prompt: String,
        systemPrompt: String? = null,
        temperature: Float = 0.2f,
        jsonMode: Boolean = false
    ): Result<String> {
        if (!networkMonitor.isOnline()) {
            return Result.failure(OfflineException())
        }
        val apiKey = apiKeyStore.getApiKey()
        if (apiKey.isBlank()) {
            return Result.failure(MissingApiKeyException())
        }
        val settings = appPreferences.settingsFlow.first()

        val request = GenerateContentRequest(
            contents = listOf(GeminiContent(role = "user", parts = listOf(GeminiPart(prompt)))),
            systemInstruction = systemPrompt?.let { GeminiContent(parts = listOf(GeminiPart(it))) },
            generationConfig = GenerationConfig(
                temperature = temperature,
                responseMimeType = if (jsonMode) "application/json" else null
            )
        )

        return executeWithBackoff {
            api.generateContent(settings.textModel, apiKey, request)
        }.mapCatching { body ->
            body.firstText()?.trim().orEmpty().ifBlank {
                throw ApiException(200, "Empty response from Gemini.")
            }
        }
    }

    suspend fun embedQuery(text: String): Result<FloatArray> {
        if (!networkMonitor.isOnline()) {
            return Result.failure(OfflineException())
        }
        val apiKey = apiKeyStore.getApiKey()
        if (apiKey.isBlank()) {
            return Result.failure(MissingApiKeyException())
        }
        val settings = appPreferences.settingsFlow.first()
        val modelId = settings.embeddingModel
        val req = EmbedContentRequest(
            model = "models/$modelId",
            content = GeminiContent(parts = listOf(GeminiPart(text))),
            taskType = "RETRIEVAL_QUERY",
            outputDimensionality = UserSettings.DEFAULT_EMBEDDING_DIM
        )
        return executeWithBackoff {
            api.embedContent(modelId, apiKey, req)
        }.mapCatching { body ->
            body.embedding?.values?.toFloatArray()
                ?: throw ApiException(200, "Empty embedding returned.")
        }
    }

    suspend fun batchEmbedDocuments(texts: List<String>): Result<List<FloatArray>> {
        if (texts.isEmpty()) return Result.success(emptyList())
        if (!networkMonitor.isOnline()) {
            return Result.failure(OfflineException())
        }
        val apiKey = apiKeyStore.getApiKey()
        if (apiKey.isBlank()) {
            return Result.failure(MissingApiKeyException())
        }
        val settings = appPreferences.settingsFlow.first()
        val modelId = settings.embeddingModel
        val requests = texts.map { text ->
            EmbedContentRequest(
                model = "models/$modelId",
                content = GeminiContent(parts = listOf(GeminiPart(text))),
                taskType = "RETRIEVAL_DOCUMENT",
                outputDimensionality = UserSettings.DEFAULT_EMBEDDING_DIM
            )
        }
        return executeWithBackoff {
            api.batchEmbedContents(modelId, apiKey, BatchEmbedContentsRequest(requests))
        }.mapCatching { body ->
            body.embeddings.map { it.values.toFloatArray() }
        }
    }

    private suspend fun <T> executeWithBackoff(
        block: suspend () -> Response<T>
    ): Result<T> {
        var attempt = 0
        var lastError: Throwable? = null
        while (attempt < RetryPolicy.DEFAULT_MAX_ATTEMPTS) {
            attempt++
            try {
                val response = block()
                if (response.isSuccessful) {
                    val body = response.body()
                    _rateLimitStatus.value = RateLimitStatus.Idle
                    if (body != null) {
                        return Result.success(body)
                    }
                    return Result.failure(ApiException(response.code(), "Empty response body"))
                }

                val code = response.code()
                if (RetryPolicy.isRetryableStatus(code) && attempt < RetryPolicy.DEFAULT_MAX_ATTEMPTS) {
                    val retryAfter = response.headers()["Retry-After"]?.toLongOrNull()
                    val delayMs = RetryPolicy.computeDelayMs(
                        attempt = attempt,
                        retryAfterHeaderSeconds = retryAfter
                    )
                    val waitSec = ((delayMs + 999) / 1000).toInt()
                    _rateLimitStatus.value = RateLimitStatus.Retrying(waitSec, attempt)
                    delay(delayMs)
                    continue
                }

                _rateLimitStatus.value = RateLimitStatus.Idle
                return Result.failure(ApiException(code, "HTTP $code from Gemini API"))
            } catch (e: Throwable) {
                lastError = e
                if (attempt < RetryPolicy.DEFAULT_MAX_ATTEMPTS) {
                    val delayMs = RetryPolicy.computeDelayMs(attempt = attempt)
                    val waitSec = ((delayMs + 999) / 1000).toInt()
                    _rateLimitStatus.value = RateLimitStatus.Retrying(waitSec, attempt)
                    delay(delayMs)
                }
            }
        }
        _rateLimitStatus.value = RateLimitStatus.Idle
        return Result.failure(lastError ?: ApiException(0, "Gemini request failed after retries"))
    }
}

class OfflineException : Exception("Internet connection required")
class MissingApiKeyException : Exception("Gemini API key is not configured")
class ApiException(val code: Int, message: String) : Exception(message)
