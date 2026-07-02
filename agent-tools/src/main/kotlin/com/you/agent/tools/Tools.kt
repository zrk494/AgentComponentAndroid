package com.you.agent.tools

import com.you.agent.core.tools.Tool

/** 便捷工厂:用 schema DSL 构造工具,避免手写 JSON Schema 字符串。 */
fun tool(
    name: String,
    description: String,
    schema: SchemaBuilder.() -> Unit,
    handler: suspend (Map<String, Any?>) -> String,
): Tool = Tool(
    name = name,
    description = description,
    parametersJsonSchema = jsonSchema(schema),
    handler = handler,
)
