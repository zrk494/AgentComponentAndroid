package com.you.agent.llm.internal

import com.you.agent.core.chat.ChatChunk
import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.ChatResponse
import com.you.agent.core.chat.Message
import com.you.agent.core.chat.ToolCall
import com.you.agent.core.llm.LlmProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class OpenAiCompatibleProvider(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
    private val client: OpenAiClient = OpenAiClient(baseUrl, apiKey),
) : LlmProvider {
    override val modelId: String = model

    private val argsJson = Json { ignoreUnknownKeys = true }

    override suspend fun chat(request: ChatRequest): ChatResponse {
        val resp = client.chat(toDto(request))
        val choice = resp.choices.firstOrNull()
        val msg = choice?.message
        val toolCalls = msg?.toolCalls?.map {
            ToolCall(
                id = it.id,
                name = it.function.name,
                args = parseArgs(it.function.arguments),
            )
        }
        val text = msg?.content ?: ""
        return ChatResponse(
            content = text,
            model = resp.model ?: model,
            finishReason = choice?.finishReason,
            toolCalls = toolCalls,
        )
    }

    override fun streamChat(request: ChatRequest): Flow<ChatChunk> =
        client.streamChunks(toDto(request)).map { chunk ->
            val choice = chunk.choices.firstOrNull()
            ChatChunk(delta = choice?.delta?.content ?: "", done = choice?.finishReason != null)
        }

    private fun toDto(request: ChatRequest): OpenAiChatRequest = OpenAiChatRequest(
        model = request.model,
        messages = request.messages.map { it.toOpenAi() },
        temperature = request.temperature,
        maxTokens = request.maxTokens,
        tools = request.tools?.map {
            OpenAiTool(function = OpenAiFunctionDecl(
                name = it.name,
                description = it.description,
                parameters = argsJson.parseToJsonElement(it.parametersJsonSchema),
            ))
        },
        toolChoice = if (request.tools?.isNotEmpty() == true) "auto" else null,
    )

    private fun Message.toOpenAi(): OpenAiMessage = OpenAiMessage(
        role = role.name.lowercase(),
        content = content.ifEmpty { null },
        toolCalls = toolCalls?.map {
            OpenAiToolCall(
                id = it.id,
                function = OpenAiToolCallFunction(
                    name = it.name,
                    arguments = buildJsonObject {
                        it.args.forEach { (k, v) -> put(k, v.toJsonElement()) }
                    }.toString(),
                ),
            )
        },
        toolCallId = toolCallId,
    )

    private fun parseArgs(s: String): Map<String, Any?> {
        if (s.isBlank()) return emptyMap()
        val obj = argsJson.parseToJsonElement(s).let { it as? JsonObject }
            ?: return emptyMap()
        return obj.mapValues { (_, v) ->
            when (v) {
                is JsonPrimitive ->
                    v.content.toIntOrNull() ?: v.content.toDoubleOrNull() ?: v.content
                else -> v.toString()
            }
        }
    }

    private fun Any?.toJsonElement(): JsonElement = when (this) {
        null -> JsonNull
        is Boolean -> JsonPrimitive(this)
        is Number -> JsonPrimitive(this)
        is String -> JsonPrimitive(this)
        else -> JsonPrimitive(this.toString())
    }
}
