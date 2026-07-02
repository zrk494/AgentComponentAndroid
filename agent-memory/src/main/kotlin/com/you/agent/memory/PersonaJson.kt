package com.you.agent.memory

import com.you.agent.core.persona.Persona
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 预设角色的 JSON 序列化形式(与 Persona 字段对齐)。 */
@Serializable
data class PersonaJson(
    val id: String,
    val name: String,
    @SerialName("systemPrompt") val systemPrompt: String,
    val traits: Map<String, String> = emptyMap(),
    @SerialName("knowledgeSources") val knowledgeSources: List<String> = emptyList(),
    val tools: List<String> = emptyList(),
)

internal fun PersonaJson.toPersona(): Persona = Persona(
    id = id,
    name = name,
    systemPrompt = systemPrompt,
    traits = traits,
    knowledgeSources = knowledgeSources,
    tools = tools,
)

internal fun Persona.toPersonaJson(): PersonaJson = PersonaJson(
    id = id,
    name = name,
    systemPrompt = systemPrompt,
    traits = traits,
    knowledgeSources = knowledgeSources,
    tools = tools,
)
