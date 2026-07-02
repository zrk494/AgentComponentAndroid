package com.you.agent.core

import com.you.agent.core.persona.Persona
import com.you.agent.llm.LlmFactory
import com.you.agent.llm.UserLlmConfig
import com.you.agent.tools.getCurrentTime
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EndToEndToolAgentTest {
    @Test
    fun `tool call loop completes end to end`() = runTest {
        val server = MockWebServer()
        // 第一轮:模型决定调用工具
        server.enqueue(MockResponse().setBody("""
            {"model":"deepseek-chat","choices":[{"index":0,"message":{"role":"assistant","content":null,"tool_calls":[{"id":"call_1","type":"function","function":{"name":"get_current_time","arguments":"{\"city\":\"Beijing\"}"}}]},"finish_reason":"tool_calls"}]}
        """.trimIndent()))
        // 第二轮:模型给出最终答案
        server.enqueue(MockResponse().setBody("""
            {"model":"deepseek-chat","choices":[{"message":{"role":"assistant","content":"Beijing 现在是 10:30"}}]}""".trimIndent()))
        server.start()
        try {
            val provider = LlmFactory.from(UserLlmConfig(
                providerId = "custom",
                apiKey = "key",
                baseUrl = server.url("/v1").toString().trimEnd('/'),
                model = "deepseek-chat",
            ))
            val agent = Agent.builder()
                .llm(provider)
                .persona(Persona("p", "P", "You can tell time."))
                .tools { +getCurrentTime() }
                .build()

            val events = agent.run("Beijing 几点了?").toList()

            assertEquals(3, events.size)
            assertInstanceOf(AgentEvent.ToolCall::class.java, events[0])
            assertEquals("get_current_time", (events[0] as AgentEvent.ToolCall).name)
            assertInstanceOf(AgentEvent.ToolResult::class.java, events[1])
            assertInstanceOf(AgentEvent.Answer::class.java, events[2])
            assertEquals("Beijing 现在是 10:30", (events[2] as AgentEvent.Answer).text)

            // 第二轮请求体应含 tool 结果消息
            server.takeRequest() // 第一轮
            val secondReq = server.takeRequest()
            val body = secondReq.body.readUtf8()
            assertTrue(body.contains("\"role\":\"tool\""))
            assertTrue(body.contains("\"tool_call_id\":\"call_1\""))
            assertTrue(body.contains("\"get_current_time\""))
        } finally { server.shutdown() }
    }
}
