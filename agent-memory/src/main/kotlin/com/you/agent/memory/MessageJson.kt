package com.you.agent.memory

import com.you.agent.core.chat.Message
import com.you.agent.core.chat.ToolCall
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/** Message 的 JSON 序列化形式(完整保留 toolCalls/toolCallId,支持 ReAct 多轮恢复)。 */
@Serializable
data class MessageJson(
    val role: String,
    val content: String,
    @SerialName("tool_calls") val toolCalls: List<ToolCallJson>? = null,
    @SerialName("tool_call_id") val toolCallId: String? = null,
)

@Serializable
data class ToolCallJson(
    val id: String,
    val name: String,
    val args: Map<String, JsonElement> = emptyMap(),
)

internal fun Message.toJson(): MessageJson = MessageJson(
    role = role.name.lowercase(),
    content = content,
    toolCalls = toolCalls?.map { it.toJson() },
    toolCallId = toolCallId,
)

internal fun MessageJson.toMessage(): Message = Message(
    role = Message.Role.valueOf(role.uppercase()),
    content = content,
    toolCalls = toolCalls?.map { it.toToolCall() },
    toolCallId = toolCallId,
)

private fun ToolCall.toJson(): ToolCallJson = ToolCallJson(
    id = id,
    name = name,
    args = args.mapValues { it.value.toJsonElement() },
)

private fun ToolCallJson.toToolCall(): ToolCall = ToolCall(
    id = id,
    name = name,
    args = args.mapValues { it.value.toAny() },
)

/** Any? → JsonElement(null/Boolean/Number/String/else→toString)。 */
private fun Any?.toJsonElement(): JsonElement = when (this) {
    null -> JsonNull
    is Boolean -> JsonPrimitive(this)
    is Number -> JsonPrimitive(this)
    is String -> JsonPrimitive(this)
    else -> JsonPrimitive(this.toString())
}

/** JsonElement → Any?(JsonNull→null;primitive→Int/Double/Boolean/String;else→toString)。 */
private fun JsonElement.toAny(): Any? = when (this) {
    is JsonNull -> null
    is JsonPrimitive -> {
        val c = content
        c.toIntOrNull() ?: c.toDoubleOrNull() ?: c.toBooleanStrictOrNull() ?: c
    }
    else -> toString()
}
