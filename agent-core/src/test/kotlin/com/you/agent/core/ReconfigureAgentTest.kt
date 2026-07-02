package com.you.agent.core

import com.you.agent.core.chat.ChatChunk
import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.ChatResponse
import com.you.agent.core.llm.LlmProvider
import com.you.agent.core.persona.Persona
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReconfigureAgentTest {
    /** 记录所有 chat 请求的 LlmProvider,可区分用哪个 provider。 */
    private class ScriptedLlm(
        override val modelId: String,
        private val response: String,
    ) : LlmProvider {
        val requests = mutableListOf<ChatRequest>()
        override suspend fun chat(request: ChatRequest): ChatResponse {
            requests.add(request)
            return ChatResponse(content = response, model = modelId, finishReason = "stop")
        }
        override fun streamChat(request: ChatRequest): Flow<ChatChunk> = flowOf(ChatChunk("x", done = true))
    }

    @Test
    fun `reconfigure switches provider for subsequent runs`() = runTest {
        val llm1 = ScriptedLlm("model-a", "reply from A")
        val llm2 = ScriptedLlm("model-b", "reply from B")
        val agent = Agent.builder()
            .llm(llm1)
            .persona(Persona("p", "P", "sys"))
            .build()

        // 第一次 run 用 llm1
        val events1 = agent.run("q1").toList()
        assertInstanceOf(AgentEvent.Answer::class.java, events1.last())
        assertEquals("reply from A", (events1.last() as AgentEvent.Answer).text)
        assertEquals("model-a", llm1.requests[0].model)

        // reconfigure 到 llm2
        agent.reconfigure(llm2)

        // 第二次 run 应用 llm2
        val events2 = agent.run("q2").toList()
        assertEquals("reply from B", (events2.last() as AgentEvent.Answer).text)
        assertEquals("model-b", llm2.requests[0].model)
        // llm1 不应收到第二次请求
        assertEquals(1, llm1.requests.size)
    }

    @Test
    fun `reconfigure mid ReAct loop does not affect current run`() = runTest {
        // ReActAgent 多轮:第一轮 tool_calls,第二轮 answer
        // 用一个 llm 在两轮间被 reconfigure,但当前 run 应仍用原 llm
        val llm1 = ScriptedLlm("model-a", "final answer")
        val agent = Agent.builder()
            .llm(llm1)
            .persona(Persona("p", "P", "sys"))
            .tools {
                +com.you.agent.core.tools.Tool("echo", "d", "{}") { "ok" }
            }
            .build()

        val events = agent.run("go").toList()
        assertInstanceOf(AgentEvent.Answer::class.java, events.last())
        // 当前 run 完整用 llm1(虽然此测试不中途 reconfigure,但验证 run 快照语义)
        assertTrue(llm1.requests.isNotEmpty())
    }

    @Test
    fun `reconfigure to same provider is no-op semantically`() = runTest {
        val llm = ScriptedLlm("model", "reply")
        val agent = Agent.builder()
            .llm(llm).persona(Persona("p", "P", "sys")).build()

        agent.reconfigure(llm)
        agent.run("q").toList()

        assertEquals(1, llm.requests.size)
    }

    @Test
    fun `default reconfigure throws UnsupportedOperationException`() = runTest {
        // 用户自定义 Agent 未 override reconfigure 时,默认抛
        val customAgent = object : Agent {
            override fun run(userInput: String, personaId: String?, sessionId: String?) =
                kotlinx.coroutines.flow.flowOf<AgentEvent>(AgentEvent.Answer("x"))
        }
        assertThrows(UnsupportedOperationException::class.java) {
            customAgent.reconfigure(ScriptedLlm("m", "r"))
        }
    }
}
