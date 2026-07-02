package com.you.agent.memory

import com.you.agent.core.persona.Persona
import com.you.agent.core.persona.PersonaStore
import kotlinx.serialization.json.Json

/**
 * Phase 1 预设角色存储:从 classpath `personas/<id>.json` 加载,只读。
 * 构造时一次性加载所有角色到内存(避免 list() 的 runBlocking)。
 * save() 抛 UnsupportedOperationException(M5 提供可写实现)。
 */
class PresetPersonaStore(
    private val classLoader: ClassLoader = Thread.currentThread().contextClassLoader
        ?: PresetPersonaStore::class.java.classLoader,
) : PersonaStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val personas: Map<String, Persona> = loadAll()

    override suspend fun load(id: String): Persona =
        personas[id] ?: error("预设角色不存在: $id, 可用: ${personas.keys}")

    override fun list(): List<Persona> = personas.values.toList()

    override suspend fun save(persona: Persona): Unit =
        throw UnsupportedOperationException("PresetPersonaStore 只读,M5 提供可写实现")

    private fun loadAll(): Map<String, Persona> {
        val index = classLoader.getResourceAsStream("personas/index.txt")
            ?.bufferedReader()?.use { it.readLines().map(String::trim).filter(String::isNotBlank) }
            ?: emptyList()
        return index.associateWith { id ->
            val stream = classLoader.getResourceAsStream("personas/$id.json")
                ?: error("预设角色文件缺失: personas/$id.json")
            val text = stream.bufferedReader().use { it.readText() }
            json.decodeFromString(PersonaJson.serializer(), text).toPersona()
        }
    }
}
