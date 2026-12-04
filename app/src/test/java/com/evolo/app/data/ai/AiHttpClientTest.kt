package com.evolo.app.data.ai

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import com.evolo.app.domain.ai.InterviewResponseParser
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AiHttpClientTest {
    private lateinit var server: MockWebServer
    private val client = AiHttpClient()

    @Before
    fun startServer() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stopServer() {
        server.close()
    }

    @Test
    fun `sends compatible request and returns validated json`() = runBlocking {
        val content = """{"type":"question","text":"每天有多少时间？","options":["10 分钟","半小时"]}"""
        server.enqueue(completion(content))

        val result = client.completeJson(config(), listOf(AiChatMessage("user", "开始"))) { }
        val request = server.takeRequest()

        assertEquals(content, result)
        assertEquals("Bearer test-secret", request.headers["Authorization"])
        assertEquals("POST", request.method)
        val requestBody = requireNotNull(request.body).utf8()
        assertTrue(requestBody.contains("\"model\":\"deepseek-chat\""))
        assertTrue(requestBody.contains("\"response_format\":{\"type\":\"json_object\"}"))
    }

    @Test
    fun `retries malformed model json one time`() = runBlocking {
        server.enqueue(completion("not-json"))
        val valid = """{"type":"question","text":"目标是什么？","options":["学习","运动"]}"""
        server.enqueue(completion(valid))

        val result = client.completeJson(config(), listOf(AiChatMessage("user", "开始"))) {
            InterviewResponseParser.parse(it)
        }

        assertEquals(valid, result)
        assertEquals(2, server.requestCount)
        server.takeRequest()
        assertTrue(requireNotNull(server.takeRequest().body).utf8().contains("只输出一个完整 JSON 对象"))
    }

    @Test
    fun `retries invalid fields and reports invalid json after second failure`() {
        server.enqueue(completion("{}"))
        server.enqueue(completion("{}"))

        val error = assertThrows(AiClientException::class.java) {
            runBlocking {
                client.completeJson(config(), listOf(AiChatMessage("user", "开始"))) {
                    InterviewResponseParser.parse(it)
                }
            }
        }

        assertEquals(AiFailure.RESPONSE_FORMAT, error.failure)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `does not retry authentication errors`() {
        server.enqueue(MockResponse.Builder().code(401).build())

        val error = assertThrows(AiClientException::class.java) {
            runBlocking { client.completeJson(config(), emptyList()) { } }
        }

        assertEquals(AiFailure.AUTHENTICATION, error.failure)
        assertEquals(1, server.requestCount)
    }

    private fun config() = AiConfig(
        baseUrl = server.url("/v1").toString().trimEnd('/'),
        model = "deepseek-chat",
        apiKey = "test-secret",
    )

    private fun completion(content: String): MockResponse {
        val body = buildJsonObject {
            putJsonArray("choices") {
                add(buildJsonObject {
                    putJsonObject("message") { put("content", content) }
                })
            }
        }.toString()
        return MockResponse.Builder().code(200).body(body).build()
    }
}
