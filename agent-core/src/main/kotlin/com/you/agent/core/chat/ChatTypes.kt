package com.you.agent.core.chat

/** 对话中的一条消息。 */
data class Message(
    val role: Role,
    val content: String,
) {
    enum class Role { SYSTEM, USER, ASSISTANT, TOOL }

    companion object {
        fun system(text: String) = Message(Role.SYSTEM, text)
        fun user(text: String) = Message(Role.USER, text)
        fun assistant(text: String) = Message(Role.ASSISTANT, text)
    }
}

/** 发往 LLM Provider 的请求。 */
data class ChatRequest(
    val model: String,
    val messages: List<Message>,
    val temperature: Double? = null,
    val maxTokens: Int? = null,
)

/** LLM Provider 的非流式响应。 */
data class ChatResponse(
    val content: String,
    val model: String,
    val finishReason: String? = null,
)

/** 流式响应中的一个片段。 */
data class ChatChunk(
    val delta: String,
    val done: Boolean = false,
)
