package com.you.agent.core

import com.you.agent.core.persona.Persona
import com.you.agent.llm.LlmFactory
import com.you.agent.llm.UserLlmConfig
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test

class EndToEndMinimalAgentTest {
    @Test
    fun `user input flows through provider to Answer`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("""
            {"model":"deepseek-chat","choices":[{"message":{"role":"assistant","content":"hi there"}}]}
        """.trimIndent()))
        server.start()
        try {
            val provider = LlmFactory.from(
                UserLlmConfig(
                    providerId = "custom",
                    apiKey = "key",
                    baseUrl = server.url("/v1").toString().trimEnd('/'),
                    model = "deepseek-chat",
                )
            )
            val agent = Agent.builder()
                .llm(provider)
                .persona(Persona(id = "p", name = "P", systemPrompt = "sys"))
                .build()

            val events = agent.run("ping").toList()

            assertEquals(1, events.size)
            assertInstanceOf(AgentEvent.Answer::class.java, events[0])
            assertEquals("hi there", (events[0] as AgentEvent.Answer).text)
            // 验证 persona system prompt 被发送
            val recorded = server.takeRequest()
            val body = recorded.body.readUtf8()
            assert(body.contains("\"role\":\"system\""))
            assert(body.contains("\"content\":\"sys\""))
        } finally { server.shutdown() }
    }
}
