package com.you.agent.llm

import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.Message
import com.you.agent.llm.internal.OpenAiCompatibleProvider
import com.you.agent.llm.internal.OpenAiException
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OpenAiCompatibleProviderChatTest {
    private fun provider(server: MockWebServer) =
        OpenAiCompatibleProvider(server.url("/v1").toString().trimEnd('/'), "key", "deepseek-chat")

    @Test
    fun `chat parses completion content`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("""
            {"id":"1","model":"deepseek-chat","choices":[{"index":0,"message":{"role":"assistant","content":"hello back"},"finish_reason":"stop"}]}
        """.trimIndent()))
        server.start()
        try {
            val resp = provider(server).chat(
                ChatRequest(model = "deepseek-chat", messages = listOf(Message.user("hi")))
            )
            assertEquals("hello back", resp.content)
            assertEquals("deepseek-chat", resp.model)
            assertEquals("stop", resp.finishReason)
        } finally { server.shutdown() }
    }

    @Test
    fun `chat sends bearer auth and json body`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("""
            {"choices":[{"message":{"role":"assistant","content":"ok"}}]}
        """.trimIndent()))
        server.start()
        try {
            provider(server).chat(ChatRequest("deepseek-chat", listOf(Message.user("hi"))))
            val recorded = server.takeRequest()
            assertEquals("/v1/chat/completions", recorded.path)
            assertEquals("Bearer key", recorded.getHeader("Authorization"))
            val body = recorded.body.readUtf8()
            assertTrue(body.contains("\"model\":\"deepseek-chat\""))
            assertTrue(body.contains("\"content\":\"hi\""))
        } finally { server.shutdown() }
    }

    @Test
    fun `non-2xx throws OpenAiException with status`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"message":"bad key"}}"""))
        server.start()
        try {
            val ex = assertThrows(OpenAiException::class.java) {
                kotlinx.coroutines.runBlocking {
                    provider(server).chat(ChatRequest("deepseek-chat", listOf(Message.user("hi"))))
                }
            }
            assertEquals(401, ex.statusCode)
            assertEquals("bad key", ex.message)
        } finally { server.shutdown() }
    }
}
