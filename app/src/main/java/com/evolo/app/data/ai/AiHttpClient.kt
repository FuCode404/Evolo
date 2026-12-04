package com.evolo.app.data.ai

import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class AiHttpClient @Inject constructor() : AiClient {
    private val json = Json { isLenient = false }
    private val http = OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    override suspend fun completeJson(
        config: AiConfig,
        messages: List<AiChatMessage>,
        validate: (String) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        validateConfig(config)
        val endpoint = endpoint(config.baseUrl)
        repeat(MAX_RESPONSE_ATTEMPTS) { attempt ->
            val requestMessages = if (attempt == 0) messages else messages + AiChatMessage(
                "user",
                "上次返回未通过 JSON 和字段校验。请重新核对所有字段后，只输出一个完整 JSON 对象。",
            )
            try {
                val content = requestCompletion(endpoint, config, requestMessages)
                json.parseToJsonElement(content).jsonObject
                validate(content)
                return@withContext content
            } catch (error: AiClientException) {
                if (error.failure != AiFailure.RESPONSE_FORMAT || attempt == MAX_RESPONSE_ATTEMPTS - 1) {
                    throw error
                }
            } catch (_: Exception) {
                if (attempt == MAX_RESPONSE_ATTEMPTS - 1) {
                    throw AiClientException(AiFailure.RESPONSE_FORMAT)
                }
            }
        }
        throw AiClientException(AiFailure.RESPONSE_FORMAT)
    }

    override suspend fun testConnection(config: AiConfig) {
        completeJson(
            config = config,
            messages = listOf(AiChatMessage("user", "请只返回 JSON 对象：{\"ok\":true}")),
            validate = { raw ->
                val result = json.parseToJsonElement(raw).jsonObject["ok"]?.jsonPrimitive
                require(result != null && !result.isString && result.content == "true")
            },
        )
    }

    private fun requestCompletion(
        endpoint: String,
        config: AiConfig,
        messages: List<AiChatMessage>,
    ): String {
        val body = buildJsonObject {
            put("model", config.model.trim())
            putJsonArray("messages") {
                messages.forEach { message ->
                    add(buildJsonObject {
                        put("role", message.role)
                        put("content", message.content)
                    })
                }
            }
            put("temperature", 0.5)
            putJsonObject("response_format") { put("type", "json_object") }
        }.toString().toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${config.apiKey}")
            .header("Accept", "application/json")
            .post(body)
            .build()

        return try {
            http.newCall(request).execute().use { response ->
                if (response.code == 401 || response.code == 403) {
                    throw AiClientException(AiFailure.AUTHENTICATION)
                }
                if (response.code == 404) throw AiClientException(AiFailure.ENDPOINT)
                if (!response.isSuccessful) throw AiClientException(AiFailure.SERVICE)
                val responseBody = response.body?.string() ?: throw AiClientException(AiFailure.RESPONSE_FORMAT)
                val choices = json.parseToJsonElement(responseBody).jsonObject["choices"]?.jsonArray
                    ?: throw AiClientException(AiFailure.RESPONSE_FORMAT)
                val message = choices.firstOrNull()?.jsonObject?.get("message")?.jsonObject
                    ?: throw AiClientException(AiFailure.RESPONSE_FORMAT)
                message["content"]?.jsonPrimitive?.content
                    ?: throw AiClientException(AiFailure.RESPONSE_FORMAT)
            }
        } catch (error: AiClientException) {
            throw error
        } catch (error: CancellationException) {
            throw error
        } catch (_: IOException) {
            throw AiClientException(AiFailure.NETWORK)
        } catch (_: Exception) {
            throw AiClientException(AiFailure.RESPONSE_FORMAT)
        }
    }

    private fun validateConfig(config: AiConfig) {
        if (config.model.isBlank() || config.apiKey.isBlank()) {
            throw AiClientException(AiFailure.CONFIGURATION)
        }
        try {
            endpoint(config.baseUrl)
        } catch (_: Exception) {
            throw AiClientException(AiFailure.CONFIGURATION)
        }
    }

    private fun endpoint(baseUrl: String): String {
        val uri = URI(baseUrl.trim().trimEnd('/'))
        val isLocalTest = uri.scheme.equals("http", ignoreCase = true) && uri.host in LOCAL_TEST_HOSTS
        require(uri.scheme.equals("https", ignoreCase = true) || isLocalTest)
        require(!uri.host.isNullOrBlank() && uri.rawUserInfo == null)
        require(uri.rawQuery == null && uri.rawFragment == null)
        return "${uri.toASCIIString().trimEnd('/')}/chat/completions"
    }

    companion object {
        private const val CONNECT_TIMEOUT_SECONDS = 15L
        private const val READ_TIMEOUT_SECONDS = 60L
        private const val MAX_RESPONSE_ATTEMPTS = 2
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val LOCAL_TEST_HOSTS = setOf("localhost", "127.0.0.1", "::1")
    }
}
