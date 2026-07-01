package com.you.agent.core.llm

import com.you.agent.core.chat.ChatChunk
import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.ChatResponse
import kotlinx.coroutines.flow.Flow

/** LLM 提供方抽象,挡在任何具体 SDK(含未来 ADK Model 适配)之前。 */
interface LlmProvider {
    val modelId: String
    suspend fun chat(request: ChatRequest): ChatResponse
    fun streamChat(request: ChatRequest): Flow<ChatChunk>
}
