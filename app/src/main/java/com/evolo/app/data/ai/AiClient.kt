package com.evolo.app.data.ai

import kotlinx.serialization.Serializable

data class AiConfig(
    val baseUrl: String,
    val model: String,
    val apiKey: String,
)

@Serializable
data class AiChatMessage(
    val role: String,
    val content: String,
)

enum class AiFailure {
    CONFIGURATION,
    AUTHENTICATION,
    ENDPOINT,
    SERVICE,
    NETWORK,
    RESPONSE_FORMAT,
}

class AiClientException(val failure: AiFailure) : Exception()

interface AiClient {
    suspend fun completeJson(
        config: AiConfig,
        messages: List<AiChatMessage>,
        validate: (String) -> Unit,
    ): String

    suspend fun testConnection(config: AiConfig)
}

interface SecretStore {
    fun read(): String?
    fun write(secret: String)
    fun clear()
}
