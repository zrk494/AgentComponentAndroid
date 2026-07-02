package com.you.agent.core.chat

import com.you.agent.core.tools.ToolDeclaration

/** 对话中的一条消息。 */
data class Message(
    val role: Role,
    val content: String,
    /** assistant 消息携带的 tool_calls(LLM 决定调用工具时)。 */
    val toolCalls: List<ToolCall>? = null,
    /** role=TOOL 时对应的 tool_call_id。 */
    val toolCallId: String? = null,
) {
    enum class Role { SYSTEM, USER, ASSISTANT, TOOL }

    companion object {
        fun system(text: String) = Message(Role.SYSTEM, text)
        fun user(text: String) = Message(Role.USER, text)
        fun assistant(text: String) = Message(Role.ASSISTANT, text)
    }
}

/** LLM 决定调用的工具调用(来自响应或回传给 LLM 的 assistant 消息)。 */
data class ToolCall(
    val id: String,
    val name: String,
    val args: Map<String, Any?>,
)

/** 发往 LLM Provider 的请求。 */
data class ChatRequest(
    val model: String,
    val messages: List<Message>,
    val temperature: Double? = null,
    val maxTokens: Int? = null,
    /** 可用工具声明(OpenAI function calling)。null 表示不启用工具。 */
    val tools: List<ToolDeclaration>? = null,
)

/** LLM Provider 的非流式响应。 */
data class ChatResponse(
    val content: String,
    val model: String,
    val finishReason: String? = null,
    /** 模型决定调用工具时的 tool_calls;非空表示需执行工具后继续循环。 */
    val toolCalls: List<ToolCall>? = null,
)

/** 流式响应中的一个片段。 */
data class ChatChunk(
    val delta: String,
    val done: Boolean = false,
)
