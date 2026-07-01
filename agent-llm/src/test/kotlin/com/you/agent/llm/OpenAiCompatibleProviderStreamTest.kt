package com.you.agent.llm

import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.Message
import com.you.agent.llm.internal.OpenAiCompatibleProvider
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class OpenAiCompatibleProviderStreamTest {
    @Test
    fun `streamChat emits deltas and final done`() = runTest {
        val server = MockWebServer()
        val sse = """
            data: {"choices":[{"index":0,"delta":{"role":"assistant","content":"Hel"}}]}

            data: {"choices":[{"index":0,"delta":{"content":"lo"}}]}

            data: {"choices":[{"index":0,"delta":{},"finish_reason":"stop"}]}

            data: [DONE]

        """.trimIndent()
        server.enqueue(MockResponse().setHeader("Content-Type", "text/event-stream").setBody(sse))
        server.start()
        try {
            val provider = OpenAiCompatibleProvider(server.url("/v1").toString().trimEnd('/'), "key", "deepseek-chat")
            val chunks = provider.streamChat(ChatRequest("deepseek-chat", listOf(Message.user("hi")))).toList()
            assertEquals(listOf("Hel", "lo", ""), chunks.map { it.delta })
            assertEquals(listOf(false, false, true), chunks.map { it.done })
        } finally { server.shutdown() }
    }
}
