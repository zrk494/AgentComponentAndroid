package com.you.agent.tools

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** 类型安全的 JSON Schema 构造器,产出 OpenAI function calling 的 parameters 字符串。 */
class SchemaBuilder {
    private val properties = mutableMapOf<String, JsonObject>()
    private val required = mutableListOf<String>()

    /** 声明一个参数。 */
    fun prop(
        name: String,
        type: String,
        description: String,
        required: Boolean = false,
        enum: List<String>? = null,
    ) {
        val prop = buildJsonObject {
            put("type", type)
            put("description", description)
            if (enum != null) put("enum", JsonArray(enum.map { JsonPrimitive(it) }))
        }
        properties[name] = prop
        if (required) this.required.add(name)
    }

    internal fun build(): JsonObject = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") {
            properties.forEach { (k, v) -> put(k, v) }
        }
        if (required.isNotEmpty()) {
            put("required", JsonArray(required.map { JsonPrimitive(it) }))
        }
    }
}

/** DSL 入口:构造一个 JSON Schema 字符串。 */
fun jsonSchema(block: SchemaBuilder.() -> Unit): String =
    SchemaBuilder().apply(block).build().toString()
