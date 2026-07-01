package com.you.agent.core

import com.you.agent.core.chat.ChatChunk
import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.ChatResponse
import com.you.agent.core.chat.Message
import com.you.agent.core.llm.LlmProvider
import com.you.agent.core.persona.Persona
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class MinimalAgentTest {
    private class FakeLlm(override val modelId: String = "fake") : LlmProvider {
        var lastRequest: ChatRequest? = null
        var throwOnChat: Throwable? = null
        override suspend fun chat(request: ChatRequest): ChatResponse {
            lastRequest = request
            throwOnChat?.let { throw it }
            return ChatResponse(content = "answer:${request.messages.last().content}", model = modelId)
        }
        override fun streamChat(request: ChatRequest): Flow<ChatChunk> = flowOf(ChatChunk("x", done = true))
    }

    @Test
    fun `run emits single Answer with persona and user input`() = runTest {
        val llm = FakeLlm()
        val agent = Agent.builder()
            .llm(llm)
            .persona(Persona(id = "p", name = "P", systemPrompt = "be nice"))
            .build()

        val events = agent.run("hello").toList()

        assertEquals(1, events.size)
        assertInstanceOf(AgentEvent.Answer::class.java, events[0])
        assertEquals("answer:hello", (events[0] as AgentEvent.Answer).text)
        // persona system prompt 作为第一条消息
        val req = llm.lastRequest!!
        assertEquals(2, req.messages.size)
        assertEquals(Message.Role.SYSTEM, req.messages[0].role)
        assertEquals("be nice", req.messages[0].content)
        assertEquals(Message.Role.USER, req.messages[1].role)
    }

    @Test
    fun `run emits Error when llm throws`() = runTest {
        val llm = FakeLlm().apply { throwOnChat = RuntimeException("boom") }
        val agent = Agent.builder().llm(llm).build()

        val events = agent.run("hi").toList()

        assertEquals(1, events.size)
        assertInstanceOf(AgentEvent.Error::class.java, events[0])
    }

    @Test
    fun `build without llm throws`() {
        assertThrows(IllegalStateException::class.java) { Agent.builder().build() }
    }

    @Test
    fun `config is applied to request`() = runTest {
        val llm = FakeLlm()
        Agent.builder().llm(llm).config { temperature = 0.3; maxTokens = 100 }.build().run("q").toList()
        assertEquals(0.3, llm.lastRequest!!.temperature)
        assertEquals(100, llm.lastRequest!!.maxTokens)
    }
}
