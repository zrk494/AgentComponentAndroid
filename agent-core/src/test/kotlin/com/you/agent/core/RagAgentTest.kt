package com.you.agent.core

import com.you.agent.core.chat.ChatChunk
import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.ChatResponse
import com.you.agent.core.llm.LlmProvider
import com.you.agent.core.persona.KnowledgeChunk
import com.you.agent.core.persona.KnowledgeRetriever
import com.you.agent.core.persona.Persona
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RagAgentTest {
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

    private class FakeRetriever(private val chunks: List<KnowledgeChunk>) : KnowledgeRetriever {
        override suspend fun retrieve(query: String, persona: Persona, topK: Int): List<KnowledgeChunk> = chunks
    }

    @Test
    fun `retriever injects knowledge into system prompt`() = runTest {
        val llm = ScriptedLlm().apply {
            enqueue(ChatResponse(content = "based on knowledge", model = "fake", finishReason = "stop"))
        }
        val retriever = FakeRetriever(listOf(
            KnowledgeChunk(text = "Beijing is the capital of China", source = "geo"),
        ))
        val agent = Agent.builder()
            .llm(llm)
            .persona(Persona("p", "P", "You are a helpful assistant."))
            .rag(retriever)
            .build()

        agent.run("What is the capital?").toList()

        val systemMsg = llm.requests[0].messages[0]
        assertEquals(com.you.agent.core.chat.Message.Role.SYSTEM, systemMsg.role)
        assertTrue(systemMsg.content.contains("You are a helpful assistant."))
        assertTrue(systemMsg.content.contains("Beijing is the capital of China"))
    }

    @Test
    fun `no retriever means plain system prompt`() = runTest {
        val llm = ScriptedLlm().apply {
            enqueue(ChatResponse(content = "ok", model = "fake", finishReason = "stop"))
        }
        val agent = Agent.builder()
            .llm(llm)
            .persona(Persona("p", "P", "base system"))
            .build()

        agent.run("hi").toList()

        val systemMsg = llm.requests[0].messages[0]
        assertEquals("base system", systemMsg.content)
    }

    @Test
    fun `retriever with empty results keeps plain system prompt`() = runTest {
        val llm = ScriptedLlm().apply {
            enqueue(ChatResponse(content = "ok", model = "fake", finishReason = "stop"))
        }
        val retriever = FakeRetriever(emptyList())
        val agent = Agent.builder()
            .llm(llm)
            .persona(Persona("p", "P", "base system"))
            .rag(retriever)
            .build()

        agent.run("hi").toList()

        val systemMsg = llm.requests[0].messages[0]
        assertEquals("base system", systemMsg.content)
    }

    @Test
    fun `ReAct agent with retriever injects knowledge before tool loop`() = runTest {
        val llm = ScriptedLlm().apply {
            enqueue(ChatResponse(content = "", model = "fake", finishReason = "tool_calls",
                toolCalls = listOf(com.you.agent.core.chat.ToolCall("c1", "echo", emptyMap()))))
            enqueue(ChatResponse(content = "done", model = "fake", finishReason = "stop"))
        }
        val retriever = FakeRetriever(listOf(
            KnowledgeChunk(text = "KNOWLEDGE_FACT", source = "s"),
        ))
        val agent = Agent.builder()
            .llm(llm)
            .persona(Persona("p", "P", "sys"))
            .rag(retriever)
            .tools {
                +com.you.agent.core.tools.Tool("echo", "d", "{}") { "result" }
            }
            .build()

        val events = agent.run("go").toList()
        assertInstanceOf(AgentEvent.Answer::class.java, events.last())
        // 第一轮请求的 system 应含知识
        assertTrue(llm.requests[0].messages[0].content.contains("KNOWLEDGE_FACT"))
        // 第二轮请求的 system 也应含知识(每轮重新检索注入)
        assertTrue(llm.requests[1].messages[0].content.contains("KNOWLEDGE_FACT"))
    }
}
