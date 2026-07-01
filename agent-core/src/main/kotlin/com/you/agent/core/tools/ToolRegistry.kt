package com.you.agent.core.tools

/** Agent 可调用的工具。M1 仅定义结构;M2 接入 ADK @Tool。 */
data class Tool(
    val name: String,
    val description: String,
    val parametersJsonSchema: String,
    val handler: suspend (Map<String, Any?>) -> String,
)

interface ToolRegistry {
    fun register(tool: Tool)
    fun get(name: String): Tool?
    fun all(): List<Tool>
}

/** Builder 的 tools { } DSL 作用域。 */
class ToolRegistryScope {
    private val tools = mutableListOf<Tool>()
    operator fun Tool.unaryPlus() { tools.add(this) }
    internal fun build(): List<Tool> = tools.toList()
}
