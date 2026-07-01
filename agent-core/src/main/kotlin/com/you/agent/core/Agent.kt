package com.you.agent.core

import kotlinx.coroutines.flow.Flow

/** Agent 运行期间发出的事件流。 */
sealed interface AgentEvent {
    data class Thought(val text: String) : AgentEvent
    data class ToolCall(val name: String, val args: Map<String, Any?>) : AgentEvent
    data class ToolResult(val name: String, val output: String) : AgentEvent
    data class Answer(val text: String) : AgentEvent
    data class Error(val cause: Throwable) : AgentEvent
}

/** Agent 配置。 */
data class AgentConfig(
    var maxSteps: Int = 8,
    var temperature: Double? = null,
    var maxTokens: Int? = null,
)

/** Agent 门面。M1 最小循环:单次 LLM 调用 → Answer。 */
interface Agent {
    fun run(userInput: String, personaId: String? = null): Flow<AgentEvent>

    companion object
}
