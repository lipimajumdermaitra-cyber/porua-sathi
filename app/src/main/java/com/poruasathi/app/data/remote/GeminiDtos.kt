package com.poruasathi.app.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class GeminiPart(
    val text: String
)

@Serializable
data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart>
)

@Serializable
data class GenerationConfig(
    val temperature: Float = 0.2f,
    val responseMimeType: String? = null
)

@Serializable
data class GenerateContentRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null,
    val generationConfig: GenerationConfig? = null
)

@Serializable
data class GenerateContentCandidate(
    val content: GeminiContent? = null
)

@Serializable
data class GenerateContentResponse(
    val candidates: List<GenerateContentCandidate> = emptyList()
) {
    fun firstText(): String? = candidates
        .firstOrNull()
        ?.content
        ?.parts
        ?.firstOrNull()
        ?.text
}

@Serializable
data class EmbedContentRequest(
    val model: String,
    val content: GeminiContent,
    val taskType: String? = null,
    val outputDimensionality: Int? = null
)

@Serializable
data class BatchEmbedContentsRequest(
    val requests: List<EmbedContentRequest>
)

@Serializable
data class ContentEmbedding(
    val values: List<Float> = emptyList()
)

@Serializable
data class EmbedContentResponse(
    val embedding: ContentEmbedding? = null
)

@Serializable
data class BatchEmbedContentsResponse(
    val embeddings: List<ContentEmbedding> = emptyList()
)
