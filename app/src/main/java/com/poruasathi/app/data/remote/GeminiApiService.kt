package com.poruasathi.app.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Direct REST calls to Google Gemini API.
 * API key is sent strictly via the x-goog-api-key header (never in query params or logs).
 */
interface GeminiApiService {

    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GenerateContentRequest
    ): Response<GenerateContentResponse>

    @POST("v1beta/models/{model}:embedContent")
    suspend fun embedContent(
        @Path("model") model: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: EmbedContentRequest
    ): Response<EmbedContentResponse>

    @POST("v1beta/models/{model}:batchEmbedContents")
    suspend fun batchEmbedContents(
        @Path("model") model: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: BatchEmbedContentsRequest
    ): Response<BatchEmbedContentsResponse>
}
