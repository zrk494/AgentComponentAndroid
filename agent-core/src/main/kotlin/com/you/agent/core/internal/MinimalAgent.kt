package com.you.agent.core.internal

import com.you.agent.core.Agent
import com.you.agent.core.AgentConfig
import com.you.agent.core.AgentEvent
import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.Message
import com.you.agent.core.llm.LlmProvider
import com.you.agent.core.persona.Persona
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** M1 最小实现: 组装 persona system prompt + 用户输入, 调 LlmProvider 一次, 产出 Answer。 */
internal class MinimalAgent(
    private val llm: LlmProvider,
    private val persona: Persona,
    private val config: AgentConfig,
) : Agent {
    override fun run(userInput: String, personaId: String?): Flow<AgentEvent> = flow {
        val messages = listOf(
            Message.system(persona.systemPrompt),
            Message.user(userInput),
        )
        val request = ChatRequest(
            model = llm.modelId,
            messages = messages,
            temperature = config.temperature,
            maxTokens = config.maxTokens,
        )
        try {
            val response = llm.chat(request)
            emit(AgentEvent.Answer(response.content))
        } catch (t: Throwable) {
            emit(AgentEvent.Error(t))
        }
    }
}
