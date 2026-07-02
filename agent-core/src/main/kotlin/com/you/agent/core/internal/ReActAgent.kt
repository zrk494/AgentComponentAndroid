package com.you.agent.core.internal

import com.you.agent.core.Agent
import com.you.agent.core.AgentConfig
import com.you.agent.core.AgentEvent
import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.Message
import com.you.agent.core.conversation.ConversationStore
import com.you.agent.core.llm.LlmProvider
import com.you.agent.core.persona.Persona
import com.you.agent.core.tools.MapToolRegistry
import com.you.agent.core.tools.Tool
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * M2/M3 ReAct 实现: 循环调用 LLM; 若返回 tool_calls 则执行工具、把结果作为 tool 消息喂回,
 * 直到 LLM 返回纯文本 Answer 或达 maxSteps。
 * M3: 可选注入 ConversationStore,按 sessionId 加载历史拼到 system 后、user 前;run 结束 append 本轮新增。
 */
internal class ReActAgent(
    private val llm: LlmProvider,
    private val persona: Persona,
    private val tools: List<Tool>,
    private val config: AgentConfig,
    private val conversation: ConversationStore? = null,
) : Agent {
    override fun run(userInput: String, personaId: String?, sessionId: String?): Flow<AgentEvent> = flow {
        val history = conversation?.let { store -> sessionId?.let { store.load(it) } } ?: emptyList()
        val registry = MapToolRegistry().also { reg -> tools.forEach { reg.register(it) } }
        val declarations = tools.map { it.toDeclaration() }
        val messages = mutableListOf<Message>()
        messages.add(Message.system(persona.systemPrompt))
        messages.addAll(history)
        val historyEnd = messages.size
        messages.add(Message.user(userInput))
        try {
            repeat(config.maxSteps) {
                val resp = llm.chat(ChatRequest(
                    model = llm.modelId,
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
}
