package com.you.agent.llm

import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.Message
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class OpenAiCompatibleProviderToolsResponseTest {
    private fun provider(server: MockWebServer) =
        com.you.agent.llm.internal.OpenAiCompatibleProvider(
            server.url("/v1").toString().trimEnd('/'), "key", "deepseek-chat")

    @Test
    fun `parses tool_calls response`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("""
            {"model":"deepseek-chat","choices":[{"index":0,"message":{"role":"assistant","content":null,"tool_calls":[{"id":"call_1","type":"function","function":{"name":"get_current_time","arguments":"{\"city\":\"Beijing\"}"}}]},"finish_reason":"tool_calls"}]}
        """.trimIndent()))
        server.start()
        try {
            val resp = provider(server).chat(ChatRequest("deepseek-chat", listOf(Message.user("几点了"))))
            assertEquals("tool_calls", resp.finishReason)
            assertEquals(1, resp.toolCalls!!.size)
            val tc = resp.toolCalls!![0]
            assertEquals("call_1", tc.id)
            assertEquals("get_current_time", tc.name)
            assertEquals("Beijing", tc.args["city"])
        } finally { server.shutdown() }
    }

    @Test
    fun `plain answer has no tool_calls`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("""
            {"model":"deepseek-chat","choices":[{"message":{"role":"assistant","content":"hello"}}]}
        """.trimIndent()))
        server.start()
        try {
            val resp = provider(server).chat(ChatRequest("deepseek-chat", listOf(Message.user("hi"))))
            assertEquals("hello", resp.content)
            assertNull(resp.toolCalls)
        } finally { server.shutdown() }
    }

    @Test
    fun `empty arguments parsed to empty map`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("""
            {"choices":[{"message":{"role":"assistant","content":null,"tool_calls":[{"id":"c2","type":"function","function":{"name":"no_args","arguments":""}}]}}]}
        """.trimIndent()))
        server.start()
        try {
            val resp = provider(server).chat(ChatRequest("deepseek-chat", listOf(Message.user("go"))))
            assertEquals(0, resp.toolCalls!![0].args.size)
        } finally { server.shutdown() }
    }
}
