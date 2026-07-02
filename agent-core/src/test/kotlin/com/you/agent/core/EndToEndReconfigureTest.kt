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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EndToEndReconfigureTest {
    @Test
    fun `reconfigure routes subsequent run to new provider endpoint`() = runTest {
        val server1 = MockWebServer()
        val server2 = MockWebServer()
        server1.enqueue(MockResponse().setBody(
            """{"model":"model-a","choices":[{"message":{"role":"assistant","content":"from server1"}}]}"""))
        server2.enqueue(MockResponse().setBody(
            """{"model":"model-b","choices":[{"message":{"role":"assistant","content":"from server2"}}]}"""))
        server1.start()
        server2.start()
        try {
            val provider1 = LlmFactory.from(UserLlmConfig(
                providerId = "custom", apiKey = "k1",
                baseUrl = server1.url("/v1").toString().trimEnd('/'), model = "model-a"))
            val provider2 = LlmFactory.from(UserLlmConfig(
                providerId = "custom", apiKey = "k2",
                baseUrl = server2.url("/v1").toString().trimEnd('/'), model = "model-b"))

            val agent = Agent.builder()
                .llm(provider1)
                .persona(Persona("p", "P", "sys"))
                .build()

            // 第一次 run 走 server1
            val events1 = agent.run("q1").toList()
            assertEquals("from server1", (events1.last() as AgentEvent.Answer).text)
            val req1 = server1.takeRequest()
            assertTrue(req1.path!!.startsWith("/v1/"))
            // 请求体含 model-a
            val body1 = req1.body.readUtf8()
            assertTrue(body1.contains("\"model\":\"model-a\""))

            // reconfigure 到 provider2(server2 + model-b + key2)
            agent.reconfigure(provider2)

            // 第二次 run 走 server2
            val events2 = agent.run("q2").toList()
            assertEquals("from server2", (events2.last() as AgentEvent.Answer).text)
            val req2 = server2.takeRequest()
            val body2 = req2.body.readUtf8()
            assertTrue(body2.contains("\"model\":\"model-b\""))
            // server1 不应收到第二次请求
            assertEquals(1, server1.requestCount)
        } finally {
            server1.shutdown()
            server2.shutdown()
        }
    }

    @Test
    fun `reconfigure preserves conversation history across provider switch`() = runTest {
        // 切 provider 后,同 sessionId 的历史应仍可恢复(ConversationStore 不变)
        val conversation = com.you.agent.memory.InMemoryConversationStore()
        val server1 = MockWebServer()
        val server2 = MockWebServer()
        server1.enqueue(MockResponse().setBody(
            """{"model":"a","choices":[{"message":{"role":"assistant","content":"reply A"}}]}"""))
        server2.enqueue(MockResponse().setBody(
            """{"model":"b","choices":[{"message":{"role":"assistant","content":"reply B"}}]}"""))
        server1.start()
        server2.start()
        try {
            val provider1 = LlmFactory.from(UserLlmConfig(
                providerId = "custom", apiKey = "k",
                baseUrl = server1.url("/v1").toString().trimEnd('/'), model = "a"))
            val provider2 = LlmFactory.from(UserLlmConfig(
                providerId = "custom", apiKey = "k",
                baseUrl = server2.url("/v1").toString().trimEnd('/'), model = "b"))

            val agent = Agent.builder()
                .llm(provider1)
                .persona(Persona("p", "P", "sys"))
                .conversation(conversation)
                .build()

            agent.run("first question", sessionId = "s").toList()
            agent.reconfigure(provider2)
            val events2 = agent.run("second question", sessionId = "s").toList()
            assertEquals("reply B", (events2.last() as AgentEvent.Answer).text)

            // 第二次请求体应含第一轮历史(provider 切了,conversation 不变)
            server1.takeRequest() // 消费第一轮
            val body2 = server2.takeRequest().body.readUtf8()
            assertTrue(body2.contains("first question"))
            assertTrue(body2.contains("reply A"))
        } finally {
            server1.shutdown()
            server2.shutdown()
        }
    }
}
