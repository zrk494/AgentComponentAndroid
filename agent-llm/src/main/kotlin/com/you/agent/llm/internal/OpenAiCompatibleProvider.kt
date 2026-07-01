package com.you.agent.llm.internal

import com.you.agent.core.chat.ChatChunk
import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.ChatResponse
import com.you.agent.core.llm.LlmProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class OpenAiCompatibleProvider(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
    private val client: OpenAiClient = OpenAiClient(baseUrl, apiKey),
) : LlmProvider {
    override val modelId: String = model

    override suspend fun chat(request: ChatRequest): ChatResponse {
        val resp = client.chat(toDto(request))
        val choice = resp.choices.firstOrNull()
        val text = choice?.message?.content ?: error("OpenAI 兼容响应无内容: $resp")
        return ChatResponse(content = text, model = resp.model ?: model, finishReason = choice.finishReason)
    }

    override fun streamChat(request: ChatRequest): Flow<ChatChunk> =
        client.streamChunks(toDto(request)).map { chunk ->
            val choice = chunk.choices.firstOrNull()
            ChatChunk(delta = choice?.delta?.content ?: "", done = choice?.finishReason != null)
        }

    private fun toDto(request: ChatRequest): OpenAiChatRequest =
        OpenAiChatRequest(
            model = request.model,
            messages = request.messages.map { OpenAiMessage(role = it.role.name.lowercase(), content = it.content) },
            temperature = request.temperature,
            maxTokens = request.maxTokens,
        )
}
