package com.you.agent.llm

import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.Message
import com.you.agent.core.chat.ToolCall
import com.you.agent.core.tools.ToolDeclaration
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OpenAiCompatibleProviderToolsRequestTest {
    private fun provider(server: MockWebServer) =
        com.you.agent.llm.internal.OpenAiCompatibleProvider(
            server.url("/v1").toString().trimEnd('/'), "key", "deepseek-chat")

    @Test
    fun `request body includes tools and tool_choice auto`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(
            """{"model":"deepseek-chat","choices":[{"message":{"role":"assistant","content":"ok"}}]}"""))
        server.start()
        try {
            val decl = ToolDeclaration("get_time", "get time", """{"type":"object","properties":{"city":{"type":"string"}}}""")
            provider(server).chat(ChatRequest(
                model = "deepseek-chat",
                messages = listOf(Message.user("hi")),
                tools = listOf(decl),
            ))
            val body = server.takeRequest().body.readUtf8()
            assertTrue(body.contains("\"tools\""))
            assertTrue(body.contains("\"get_time\""))
            assertTrue(body.contains("\"tool_choice\":\"auto\""))
        } finally { server.shutdown() }
    }

    @Test
    fun `assistant tool_calls message serialized with tool_call_id on tool message`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(
            """{"model":"deepseek-chat","choices":[{"message":{"role":"assistant","content":"done"}}]}"""))
        server.start()
        try {
            val tc = ToolCall(id = "call_9", name = "get_time", args = mapOf("city" to "Beijing"))
            val messages = listOf(
                Message.user("hi"),
                Message(Message.Role.ASSISTANT, content = "", toolCalls = listOf(tc)),
                Message(Message.Role.TOOL, content = "result", toolCallId = "call_9"),
            )
            provider(server).chat(ChatRequest("deepseek-chat", messages))
            val body = server.takeRequest().body.readUtf8()
            assertTrue(body.contains("\"tool_calls\""))
            assertTrue(body.contains("\"call_9\""))
            assertTrue(body.contains("\"get_time\""))
            assertTrue(body.contains("\"tool_call_id\":\"call_9\""))
        } finally { server.shutdown() }
    }
}
