package com.you.agent.core

import com.you.agent.core.chat.ChatChunk
import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.ChatResponse
import com.you.agent.core.chat.Message
import com.you.agent.core.conversation.ConversationStore
import com.you.agent.core.conversation.InMemoryConversationStoreShim
import com.you.agent.core.llm.LlmProvider
import com.you.agent.core.persona.Persona
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test

class ConversationAgentTest {
    private class ScriptedLlm(override val modelId: String = "fake") : LlmProvider {
        val requests = mutableListOf<ChatRequest>()
        private val responses = ArrayDeque<ChatResponse>()
        fun enqueue(resp: ChatResponse) { responses.addLast(resp) }
        override suspend fun chat(request: ChatRequest): ChatResponse {
            requests.add(request)
            return responses.removeFirst()
        }
        override fun streamChat(request: ChatRequest): Flow<ChatChunk> = flowOf(ChatChunk("x", done = true))
    }

    @Test
    fun `second turn request includes first turn history`() = runTest {
        val llm = ScriptedLlm().apply {
            enqueue(ChatResponse(content = "你好,我是助手", model = "fake", finishReason = "stop"))
            enqueue(ChatResponse(content = "你刚才说了你好", model = "fake", finishReason = "stop"))
        }
        val store = InMemoryConversationStoreShim()
        val agent = Agent.builder()
            .llm(llm)
            .persona(Persona("p", "P", "sys"))
            .conversation(store)
            .build()

        agent.run("你好", sessionId = "s1").toList()
        agent.run("我刚才说了什么", sessionId = "s1").toList()

        val secondReq = llm.requests[1]
        assertEquals(4, secondReq.messages.size)
        assertEquals(Message.Role.SYSTEM, secondReq.messages[0].role)
        assertEquals("你好", secondReq.messages[1].content)
        assertEquals(Message.Role.ASSISTANT, secondReq.messages[2].role)
        assertEquals("你好,我是助手", secondReq.messages[2].content)
        assertEquals(Message.Role.USER, secondReq.messages[3].role)
        assertEquals("我刚才说了什么", secondReq.messages[3].content)
    }

    @Test
    fun `no conversation store means stateless single turn`() = runTest {
        val llm = ScriptedLlm().apply {
            enqueue(ChatResponse(content = "r1", model = "fake", finishReason = "stop"))
            enqueue(ChatResponse(content = "r2", model = "fake", finishReason = "stop"))
        }
        val agent = Agent.builder()
            .llm(llm)
            .persona(Persona("p", "P", "sys"))
            .build()

        agent.run("a").toList()
        agent.run("b").toList()

        val secondReq = llm.requests[1]
        assertEquals(2, secondReq.messages.size)
        assertEquals("b", secondReq.messages[1].content)
    }

    @Test
    fun `sessionId null with store means stateless`() = runTest {
        val llm = ScriptedLlm().apply {
            enqueue(ChatResponse(content = "r1", model = "fake", finishReason = "stop"))
            enqueue(ChatResponse(content = "r2", model = "fake", finishReason = "stop"))
        }
        val store = InMemoryConversationStoreShim()
        val agent = Agent.builder()
            .llm(llm)
            .persona(Persona("p", "P", "sys"))
            .conversation(store)
            .build()

        agent.run("a").toList()
        agent.run("b").toList()

        val secondReq = llm.requests[1]
        assertEquals(2, secondReq.messages.size)
        assertEquals("b", secondReq.messages[1].content)
        assertEquals(0, store.sessionCount())
    }

    @Test
    fun `ReAct agent with conversation appends tool messages to history`() = runTest {
        val llm = ScriptedLlm().apply {
            enqueue(ChatResponse(content = "", model = "fake", finishReason = "tool_calls",
                toolCalls = listOf(com.you.agent.core.chat.ToolCall("c1", "echo", mapOf("text" to "hi")))))
            enqueue(ChatResponse(content = "done", model = "fake", finishReason = "stop"))
        }
        val store = InMemoryConversationStoreShim()
        val agent = Agent.builder()
            .llm(llm)
            .persona(Persona("p", "P", "sys"))
            .conversation(store)
            .tools {
                +com.you.agent.core.tools.Tool("echo", "d", "{}") { args -> args["text"].toString() }
            }
            .build()

        val events = agent.run("go", sessionId = "s1").toList()
        assertInstanceOf(AgentEvent.Answer::class.java, events.last())

        val history = store.load("s1")
        assertEquals(4, history.size)
        assertEquals(Message.Role.USER, history[0].role)
        assertEquals(Message.Role.ASSISTANT, history[1].role)
        assertEquals(Message.Role.TOOL, history[2].role)
        assertEquals(Message.Role.ASSISTANT, history[3].role)
        assertEquals("done", history[3].content)
    }
}
