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

/** M1 最小实现: 组装 persona system prompt + 历史(可选) + 用户输入, 调 LlmProvider 一次, 产出 Answer。
 *  M6: llm 改 @Volatile var,reconfigure 可运行时切换 provider;run 开头快照 currentLlm,整个 run 用快照。 */
internal class MinimalAgent(
    @Volatile private var llm: LlmProvider,
    private val persona: Persona,
    private val config: AgentConfig,
    private val conversation: ConversationStore? = null,
    private val retriever: KnowledgeRetriever? = null,
) : Agent {
    override fun run(userInput: String, personaId: String?, sessionId: String?): Flow<AgentEvent> = flow {
        val currentLlm = llm // 快照:整个 run 用此 provider,reconfigure 不影响当前 run
        val history = conversation?.let { store -> sessionId?.let { store.load(it) } } ?: emptyList()
        val systemPrompt = enhanceSystemPrompt(userInput)
        val messages = mutableListOf<Message>()
        messages.add(Message.system(systemPrompt))
        messages.addAll(history)
        val historyEnd = messages.size
        messages.add(Message.user(userInput))
        try {
            val response = currentLlm.chat(ChatRequest(
                model = currentLlm.modelId,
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

    override fun reconfigure(provider: LlmProvider) {
        llm = provider
    }

    private suspend fun enhanceSystemPrompt(userInput: String): String {
        if (retriever == null) return persona.systemPrompt
        val chunks = retriever.retrieve(userInput, persona)
        if (chunks.isEmpty()) return persona.systemPrompt
        val context = chunks.joinToString("\n") { "- ${it.text}" }
        return persona.systemPrompt + "\n\n以下是从知识库检索到的参考资料:\n" + context
    }
}
