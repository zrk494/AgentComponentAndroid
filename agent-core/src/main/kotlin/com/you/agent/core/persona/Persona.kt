package com.you.agent.core.persona

/** Agent 所扮演的角色。 */
data class Persona(
    val id: String,
    val name: String,
    val systemPrompt: String,
    val traits: Map<String, String> = emptyMap(),
    val knowledgeSources: List<String> = emptyList(),
    val tools: List<String> = emptyList(),
)

/** 角色存储。M1 仅定义接口;M3 提供预设实现,M5 提供可写实现。 */
interface PersonaStore {
    suspend fun load(id: String): Persona
    fun list(): List<Persona>
    suspend fun save(persona: Persona)
}

/** 角色知识库检索(M4 实现 LangChain4j 版)。 */
interface KnowledgeRetriever {
    suspend fun retrieve(query: String, persona: Persona, topK: Int = 0): List<KnowledgeChunk>
}

/** 检索到的一条知识片段。 */
data class KnowledgeChunk(
    val text: String,
    val source: String,
    val score: Double? = null,
)
