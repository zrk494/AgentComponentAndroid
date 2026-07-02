package com.you.agent.core

import com.you.agent.core.chat.ChatChunk
import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.ChatResponse
import com.you.agent.core.chat.Message
import com.you.agent.core.chat.ToolCall
import com.you.agent.core.llm.LlmProvider
import com.you.agent.core.persona.Persona
import com.you.agent.core.tools.Tool
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test

class ReActAgentTest {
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

    private fun timeTool() = Tool(
        name = "get_current_time",
        description = "get time",
        parametersJsonSchema = "{}",
    ) { args -> """{"city":"${args["city"]}","time":"10:30"}""" }

    @Test
    fun `tool call then answer emits ToolCall ToolResult Answer`() = runTest {
        val llm = ScriptedLlm().apply {
            enqueue(ChatResponse(content = "", model = "fake", finishReason = "tool_calls",
                toolCalls = listOf(ToolCall("c1", "get_current_time", mapOf("city" to "Beijing")))))
            enqueue(ChatResponse(content = "Beijing 时间是 10:30", model = "fake", finishReason = "stop"))
        }
        val agent = Agent.builder()
            .llm(llm)
            .persona(Persona("p", "P", "sys"))
            .tools { +timeTool() }
            .build()

        val events = agent.run("几点了").toList()

        assertEquals(3, events.size)
        assertInstanceOf(AgentEvent.ToolCall::class.java, events[0])
        assertEquals("get_current_time", (events[0] as AgentEvent.ToolCall).name)
        assertEquals("Beijing", (events[0] as AgentEvent.ToolCall).args["city"])
        assertInstanceOf(AgentEvent.ToolResult::class.java, events[1])
        assertEquals("get_current_time", (events[1] as AgentEvent.ToolResult).name)
        assertInstanceOf(AgentEvent.Answer::class.java, events[2])
        assertEquals("Beijing 时间是 10:30", (events[2] as AgentEvent.Answer).text)
        val secondReq = llm.requests[1]
        assertEquals(Message.Role.TOOL, secondReq.messages.last().role)
        assertEquals("c1", secondReq.messages.last().toolCallId)
    }

    @Test
    fun `no tools falls back to single answer via MinimalAgent`() = runTest {
        val llm = ScriptedLlm().apply {
            enqueue(ChatResponse(content = "hi", model = "fake", finishReason = "stop"))
        }
        val agent = Agent.builder().llm(llm).persona(Persona("p", "P", "sys")).build()
        val events = agent.run("hello").toList()
        assertEquals(1, events.size)
        assertInstanceOf(AgentEvent.Answer::class.java, events[0])
    }

    @Test
    fun `maxSteps exceeded emits Error`() = runTest {
        val llm = ScriptedLlm().apply {
            repeat(10) {
                enqueue(ChatResponse(content = "", model = "fake", finishReason = "tool_calls",
                    toolCalls = listOf(ToolCall("c$it", "get_current_time", mapOf("city" to "x")))))
            }
        }
        val agent = Agent.builder()
            .llm(llm)
            .persona(Persona("p", "P", "sys"))
            .tools { +timeTool() }
            .config { maxSteps = 2 }
            .build()
        val events = agent.run("loop").toList()
        assertInstanceOf(AgentEvent.Error::class.java, events.last())
    }

    @Test
    fun `unknown tool name emits Error`() = runTest {
        val llm = ScriptedLlm().apply {
            enqueue(ChatResponse(content = "", model = "fake", finishReason = "tool_calls",
                toolCalls = listOf(ToolCall("c1", "missing_tool", emptyMap()))))
        }
        val agent = Agent.builder()
            .llm(llm).persona(Persona("p", "P", "sys"))
            .tools { +timeTool() }
            .build()
        val events = agent.run("x").toList()
        assertInstanceOf(AgentEvent.Error::class.java, events.last())
    }
}
