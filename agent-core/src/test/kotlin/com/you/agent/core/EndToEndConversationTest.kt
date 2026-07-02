package com.you.agent.core

import com.you.agent.core.persona.Persona
import com.you.agent.llm.LlmFactory
import com.you.agent.llm.UserLlmConfig
import com.you.agent.memory.InMemoryConversationStore
import com.you.agent.memory.PresetPersonaStore
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EndToEndConversationTest {
    @Test
    fun `multi-turn conversation carries history across runs`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(
            """{"model":"deepseek-chat","choices":[{"message":{"role":"assistant","content":"你好,我是助手"}}]}"""))
        server.enqueue(MockResponse().setBody(
            """{"model":"deepseek-chat","choices":[{"message":{"role":"assistant","content":"你刚才说了你好"}}]}"""))
        server.start()
        try {
            val provider = LlmFactory.from(UserLlmConfig(
                providerId = "custom",
                apiKey = "key",
                baseUrl = server.url("/v1").toString().trimEnd('/'),
                model = "deepseek-chat",
            ))
            val persona = PresetPersonaStore().load("assistant_v1")
            val store = InMemoryConversationStore()
            val agent = Agent.builder()
                .llm(provider)
                .persona(persona)
                .conversation(store)
                .build()

            val e1 = agent.run("你好", sessionId = "s1").toList()
            val e2 = agent.run("我刚才说了什么", sessionId = "s1").toList()

            assertInstanceOf(AgentEvent.Answer::class.java, e1.last())
            assertEquals("你好,我是助手", (e1.last() as AgentEvent.Answer).text)
            assertInstanceOf(AgentEvent.Answer::class.java, e2.last())
            assertEquals("你刚才说了你好", (e2.last() as AgentEvent.Answer).text)

            // 第二轮请求体应含第一轮的历史(user+assistant)
            server.takeRequest() // 第一轮
            val secondBody = server.takeRequest().body.readUtf8()
            assertTrue(secondBody.contains("\"role\":\"user\""))
            assertTrue(secondBody.contains("你好"))
            assertTrue(secondBody.contains("\"role\":\"assistant\""))
            assertTrue(secondBody.contains("你好,我是助手"))
            assertTrue(secondBody.contains("我刚才说了什么"))
        } finally { server.shutdown() }
    }
}
