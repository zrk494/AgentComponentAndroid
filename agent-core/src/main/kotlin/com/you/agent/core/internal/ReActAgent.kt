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
import com.you.agent.core.tools.MapToolRegistry
import com.you.agent.core.tools.Tool
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * M2/M3 ReAct 实现: 循环调用 LLM; 若返回 tool_calls 则执行工具、把结果作为 tool 消息喂回,
 * 直到 LLM 返回纯文本 Answer 或达 maxSteps。
 * M3: 可选注入 ConversationStore,按 sessionId 加载历史拼到 system 后、user 前;run 结束 append 本轮新增。
 * M4: 可选注入 KnowledgeRetriever,每轮 ReAct 循环按当前 query 检索并增强 system prompt。
 * M6: llm 改 @Volatile var,reconfigure 可运行时切换 provider;run 开头快照 currentLlm,整个 run 用快照。
 */
internal class ReActAgent(
    @Volatile private var llm: LlmProvider,
    private val persona: Persona,
    private val tools: List<Tool>,
    private val config: AgentConfig,
    private val conversation: ConversationStore? = null,
    private val retriever: KnowledgeRetriever? = null,
) : Agent {
    override fun run(userInput: String, personaId: String?, sessionId: String?): Flow<AgentEvent> = flow {
        val currentLlm = llm // 快照:整个 run 用此 provider,reconfigure 不影响当前 run
        val history = conversation?.let { store -> sessionId?.let { store.load(it) } } ?: emptyList()
        val registry = MapToolRegistry().also { reg -> tools.forEach { reg.register(it) } }
        val declarations = tools.map { it.toDeclaration() }
        val messages = mutableListOf<Message>()
        messages.add(Message.system(persona.systemPrompt)) // 占位,首轮 chat 前替换为增强版
        messages.addAll(history)
        val historyEnd = messages.size
        messages.add(Message.user(userInput))
        try {
            repeat(config.maxSteps) {
                // 每轮重新检索注入(基于当前最后一条 user 消息的上下文)
                val systemPrompt = enhanceSystemPrompt(currentQuery(messages))
                messages[0] = Message.system(systemPrompt)
                val resp = currentLlm.chat(ChatRequest(
                    model = currentLlm.modelId,
                    messages = messages.toList(),
                    temperature = config.temperature,
                    maxTokens = config.maxTokens,
                    tools = declarations,
                ))
                val toolCalls = resp.toolCalls
                if (toolCalls.isNullOrEmpty()) {
                    emit(AgentEvent.Answer(resp.content))
                    messages.add(Message.assistant(resp.content))
                    conversation?.let { store -> sessionId?.let { store.append(it, messages.drop(historyEnd)) } }
                    return@flow
                }
                messages.add(Message(Message.Role.ASSISTANT, content = "", toolCalls = toolCalls))
                for (tc in toolCalls) {
                    emit(AgentEvent.ToolCall(tc.name, tc.args))
                    val tool = registry.get(tc.name)
                        ?: run {
                            emit(AgentEvent.Error(IllegalStateException("未注册的工具: ${tc.name}")))
                            conversation?.let { store -> sessionId?.let { store.append(it, messages.drop(historyEnd)) } }
                            return@flow
                        }
                    val result = tool.handler(tc.args)
                    emit(AgentEvent.ToolResult(tc.name, result))
                    messages.add(Message(Message.Role.TOOL, content = result, toolCallId = tc.id))
                }
            }
            emit(AgentEvent.Error(IllegalStateException("达到 maxSteps(${config.maxSteps}) 未收敛")))
            conversation?.let { store -> sessionId?.let { store.append(it, messages.drop(historyEnd)) } }
        } catch (t: Throwable) {
            emit(AgentEvent.Error(t))
        }
    }

    override fun reconfigure(provider: LlmProvider) {
        llm = provider
    }

    private suspend fun enhanceSystemPrompt(query: String): String {
        if (retriever == null) return persona.systemPrompt
        val chunks = retriever.retrieve(query, persona)
        if (chunks.isEmpty()) return persona.systemPrompt
        val context = chunks.joinToString("\n") { "- ${it.text}" }
        return persona.systemPrompt + "\n\n以下是从知识库检索到的参考资料:\n" + context
    }

    /** 取最近一条 user 消息作为检索 query(ReAct 多轮时 tool 结果后可能无新 user,用原始 userInput)。 */
    private fun currentQuery(messages: List<Message>): String =
        messages.lastOrNull { it.role == Message.Role.USER }?.content ?: ""
}
