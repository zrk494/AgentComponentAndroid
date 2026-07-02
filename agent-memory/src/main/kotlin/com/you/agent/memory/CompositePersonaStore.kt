package com.you.agent.memory

import com.you.agent.core.persona.Persona
import com.you.agent.core.persona.PersonaStore

/**
 * 组合 PersonaStore:primary(自定义,可写)+ fallback(预设,只读)。
 * load:先 primary 命中返回,miss 查 fallback,两者 miss 抛。
 * list:合并去重(同 id primary 优先)。
 * save:只入 primary(预设只读,不污染)。
 * 适用:预设打底 + 用户自定义扩展的常见宿主形态。
 */
class CompositePersonaStore(
    private val primary: PersonaStore,
    private val fallback: PersonaStore,
) : PersonaStore {
    override suspend fun load(id: String): Persona {
        // primary 命中?
        val fromPrimary = runCatching { primary.load(id) }.getOrNull()
        if (fromPrimary != null) return fromPrimary
        // fallback
        return fallback.load(id)
    }

    override fun list(): List<Persona> {
        val primaryList = primary.list()
        val primaryIds = primaryList.map { it.id }.toSet()
        val fallbackList = fallback.list().filter { it.id !in primaryIds }
        return primaryList + fallbackList
    }

    override suspend fun save(persona: Persona) {
        primary.save(persona)
    }
}
