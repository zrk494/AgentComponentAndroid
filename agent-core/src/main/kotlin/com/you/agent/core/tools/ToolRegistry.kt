package com.you.agent.core.tools

/** 发往 LLM 的工具声明(不含 handler,可安全序列化/传输)。 */
data class ToolDeclaration(
    val name: String,
    val description: String,
    val parametersJsonSchema: String,
)

/** Agent 可调用的工具。 */
data class Tool(
    val name: String,
    val description: String,
    val parametersJsonSchema: String,
    val handler: suspend (Map<String, Any?>) -> String,
) {
    /** 转为不含 handler 的声明,用于构造 LLM 请求。 */
    fun toDeclaration(): ToolDeclaration = ToolDeclaration(name, description, parametersJsonSchema)
}

interface ToolRegistry {
    fun register(tool: Tool)
    fun get(name: String): Tool?
    fun all(): List<Tool>
}

/** 默认实现:基于 Map。 */
class MapToolRegistry : ToolRegistry {
    private val map = mutableMapOf<String, Tool>()
    override fun register(tool: Tool) { map[tool.name] = tool }
    override fun get(name: String): Tool? = map[name]
    override fun all(): List<Tool> = map.values.toList()
}

/** Builder 的 tools { } DSL 作用域。 */
class ToolRegistryScope {
    private val tools = mutableListOf<Tool>()
    operator fun Tool.unaryPlus() { tools.add(this) }
    internal fun build(): List<Tool> = tools.toList()
}
