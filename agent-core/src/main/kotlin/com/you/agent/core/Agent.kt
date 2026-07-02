package com.you.agent.core

import com.you.agent.core.llm.LlmProvider
import kotlinx.coroutines.flow.Flow

sealed interface AgentEvent {
    data class Thought(val text: String) : AgentEvent
    data class ToolCall(val name: String, val args: Map<String, Any?>) : AgentEvent
    data class ToolResult(val name: String, val output: String) : AgentEvent
    data class Answer(val text: String) : AgentEvent
    data class Error(val cause: Throwable) : AgentEvent
}

data class AgentConfig(
    var maxSteps: Int = 8,
    var temperature: Double? = null,
    var maxTokens: Int? = null,
)

interface Agent {
    /**
     * 运行一轮对话。
     * @param userInput 用户输入
     * @param personaId 角色 ID(M5 按 ID 加载;M3 仍用 Builder 已设 persona)
     * @param sessionId 会话 ID;非空 + Builder 注入了 ConversationStore 时启用多轮历史。null 表示无状态单轮。
     */
    fun run(userInput: String, personaId: String? = null, sessionId: String? = null): Flow<AgentEvent>

    /**
     * 运行时切换 LLM Provider(BYO Key 场景:用户换 key/厂商/模型)。
     * 影响后续 run,不影响进行中的 run(进行中的 run 用开始时的快照)。
     * 默认抛 UnsupportedOperationException;MinimalAgent/ReActAgent 实现真正切换。
     */
    fun reconfigure(provider: LlmProvider) {
        throw UnsupportedOperationException("此 Agent 不支持 reconfigure")
    }

    companion object
}
