package com.you.agent.core.internal

import com.you.agent.core.Agent
import com.you.agent.core.AgentConfig
import com.you.agent.core.AgentEvent
import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.Message
import com.you.agent.core.conversation.ConversationStore
import com.you.agent.core.llm.LlmProvider
import com.you.agent.core.persona.KnowledgeRetriever
import com.you.agent.core.persona.Persona
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** M1 最小实现: 组装 persona system prompt + 历史(可选) + 用户输入, 调 LlmProvider 一次, 产出 Answer。 */
internal class MinimalAgent(
    private val llm: LlmProvider,
    private val persona: Persona,
    private val config: AgentConfig,
    private val conversation: ConversationStore? = null,
    private val retriever: KnowledgeRetriever? = null,
) : Agent {
    override fun run(userInput: String, personaId: String?, sessionId: String?): Flow<AgentEvent> = flow {
        val history = conversation?.let { store -> sessionId?.let { store.load(it) } } ?: emptyList()
        val systemPrompt = enhanceSystemPrompt(userInput)
        val messages = mutableListOf<Message>()
        messages.add(Message.system(systemPrompt))
        messages.addAll(history)
        val historyEnd = messages.size
        messages.add(Message.user(userInput))
        try {
            val response = llm.chat(ChatRequest(
                model = llm.modelId,
                messages = messages.toList(),
                temperature = config.temperature,
                maxTokens = config.maxTokens,
            ))
            emit(AgentEvent.Answer(response.content))
            messages.add(Message.assistant(response.content))
            conversation?.let { store -> sessionId?.let { store.append(it, messages.drop(historyEnd)) } }
        } catch (t: Throwable) {
            emit(AgentEvent.Error(t))
        }
    }

    private suspend fun enhanceSystemPrompt(userInput: String): String {
        if (retriever == null) return persona.systemPrompt
        val chunks = retriever.retrieve(userInput, persona)
        if (chunks.isEmpty()) return persona.systemPrompt
        val context = chunks.joinToString("\n") { "- ${it.text}" }
        return persona.systemPrompt + "\n\n以下是从知识库检索到的参考资料:\n" + context
    }
}
