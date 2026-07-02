package com.you.agent.core

import com.you.agent.core.persona.Persona
import com.you.agent.llm.LlmFactory
import com.you.agent.llm.UserLlmConfig
import com.you.agent.memory.CompositePersonaStore
import com.you.agent.memory.FileConversationStore
import com.you.agent.memory.PresetPersonaStore
import com.you.agent.memory.WritablePersonaStore
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class EndToEndPersistenceTest {
    @TempDir
    lateinit var baseDir: Path

    @Test
    fun `custom persona persists and is usable by new agent instance`() = runTest {
        // 第一实例:保存自定义角色
        val personaStore = WritablePersonaStore(baseDir)
        personaStore.save(Persona(
            id = "my_geographer",
            name = "地理专家",
            systemPrompt = "You are a geography expert.",
        ))

        // 新实例同目录加载(模拟重启)
        val reopened = WritablePersonaStore(baseDir)
        val persona = reopened.load("my_geographer")

        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(
            """{"model":"m","choices":[{"message":{"role":"assistant","content":"Paris"}}]}"""))
        server.start()
        try {
            val provider = LlmFactory.from(UserLlmConfig(
                providerId = "custom",
                apiKey = "k",
                baseUrl = server.url("/v1").toString().trimEnd('/'),
                model = "m",
            ))
            val agent = Agent.builder()
                .llm(provider)
                .persona(persona)
                .build()

            val events = agent.run("capital of France?").toList()
            assertInstanceOf(AgentEvent.Answer::class.java, events.last())
            assertEquals("Paris", (events.last() as AgentEvent.Answer).text)

            // 请求体含自定义角色的 system prompt
            val body = server.takeRequest().body.readUtf8()
            assertTrue(body.contains("You are a geography expert."))
        } finally { server.shutdown() }
    }

    @Test
    fun `conversation persists across agent instances via FileConversationStore`() = runTest {
        val conversation = FileConversationStore(baseDir)

        val server = MockWebServer()
        // 第一轮 + 第二轮响应
        server.enqueue(MockResponse().setBody(
            """{"model":"m","choices":[{"message":{"role":"assistant","content":"first reply"}}]}"""))
        server.enqueue(MockResponse().setBody(
            """{"model":"m","choices":[{"message":{"role":"assistant","content":"second reply"}}]}"""))
        server.start()
        try {
            val provider = LlmFactory.from(UserLlmConfig(
                providerId = "custom",
                apiKey = "k",
                baseUrl = server.url("/v1").toString().trimEnd('/'),
                model = "m",
            ))

            // 第一实例:对话一轮
            val agent1 = Agent.builder()
                .llm(provider)
                .persona(Persona("p", "P", "sys"))
                .conversation(conversation)
                .build()
            agent1.run("first question", sessionId = "sess_A").toList()

            // 第二实例(模拟重启):同 sessionId 继续对话,应能看到历史
            val agent2 = Agent.builder()
                .llm(provider)
                .persona(Persona("p", "P", "sys"))
                .conversation(conversation)
                .build()
            val events2 = agent2.run("second question", sessionId = "sess_A").toList()

            assertInstanceOf(AgentEvent.Answer::class.java, events2.last())
            assertEquals("second reply", (events2.last() as AgentEvent.Answer).text)

            // 第二实例请求体应含第一轮的历史(user: first question, assistant: first reply)
            // MockWebServer 按请求到达顺序返回:第一次 takeRequest 消费第一轮,第二次取第二轮请求体
            server.takeRequest() // 消费第一轮请求
            val secondReqBody = server.takeRequest().body.readUtf8()
            assertTrue(secondReqBody.contains("first question"))
            assertTrue(secondReqBody.contains("first reply"))
        } finally { server.shutdown() }
    }

    @Test
    fun `composite store loads custom and preset in one agent`() = runTest {
        val primary = WritablePersonaStore(baseDir)
        primary.save(Persona("my_role", "我的角色", "custom sys"))
        val composite = CompositePersonaStore(primary = primary, fallback = PresetPersonaStore())

        // 自定义角色可用
        val custom = composite.load("my_role")
        assertEquals("custom sys", custom.systemPrompt)

        // 预设角色也可用
        val preset = composite.load("assistant_v1")
        assertEquals("assistant_v1", preset.id)

        // list 合并
        val ids = composite.list().map { it.id }
        assertTrue(ids.contains("my_role"))
        assertTrue(ids.contains("assistant_v1"))
    }
}
