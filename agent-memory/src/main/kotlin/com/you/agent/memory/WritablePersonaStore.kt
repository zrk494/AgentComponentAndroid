package com.you.agent.memory

import com.you.agent.core.persona.Persona
import com.you.agent.core.persona.PersonaStore
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

/**
 * 可写 PersonaStore:把自定义角色持久化到文件系统 `<baseDir>/personas/<id>.json`。
 * save 覆盖同名;load 不存在抛 IllegalStateException;list 列目录所有 .json。
 * 非线程安全(单测足够,生产并发留宿主加锁)。
 *
 * @param baseDir 持久化根目录(宿主提供,如 app filesDir/personas)
 */
class WritablePersonaStore(
    private val baseDir: Path,
) : PersonaStore {
    private val json = Json { prettyPrint = true }
    private val dir: Path = baseDir.resolve("personas")

    override suspend fun load(id: String): Persona {
        val file = dir.resolve("$id.json")
        if (!Files.exists(file)) error("自定义角色不存在: $id, 可用: ${listIds()}")
        val text = Files.readString(file)
        return json.decodeFromString(PersonaJson.serializer(), text).toPersona()
    }

    override fun list(): List<Persona> {
        if (!Files.exists(dir)) return emptyList()
        return Files.list(dir).use { stream ->
            stream
                .filter { it.toString().endsWith(".json") }
                .map { parseFile(it) }
                .toList()
        }
    }

    override suspend fun save(persona: Persona) {
        Files.createDirectories(dir)
        val file = dir.resolve("${persona.id}.json")
        val text = json.encodeToString(PersonaJson.serializer(), persona.toPersonaJson())
        Files.writeString(file, text)
    }

    private fun parseFile(file: Path): Persona {
        val text = Files.readString(file)
        return json.decodeFromString(PersonaJson.serializer(), text).toPersona()
    }

    private fun listIds(): List<String> = list().map { it.id }
}
