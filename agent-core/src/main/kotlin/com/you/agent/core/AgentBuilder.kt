package com.you.agent.core

import com.you.agent.core.internal.MinimalAgent
import com.you.agent.core.internal.ReActAgent
import com.you.agent.core.llm.LlmProvider
import com.you.agent.core.persona.KnowledgeRetriever
import com.you.agent.core.persona.Persona
import com.you.agent.core.persona.PersonaStore
import com.you.agent.core.tools.Tool
import com.you.agent.core.tools.ToolRegistryScope

class AgentBuilder {
    private var llm: LlmProvider? = null
    private var persona: Persona = DEFAULT_PERSONA
    private var personaStore: PersonaStore? = null
    private var retriever: KnowledgeRetriever? = null
    private var tools: List<Tool> = emptyList()
    private val config = AgentConfig()

    fun llm(provider: LlmProvider): AgentBuilder = apply { this.llm = provider }
    fun persona(persona: Persona): AgentBuilder = apply { this.persona = persona }
    fun memory(store: PersonaStore): AgentBuilder = apply { this.personaStore = store }
    fun rag(retriever: KnowledgeRetriever): AgentBuilder = apply { this.retriever = retriever }
    fun tools(block: ToolRegistryScope.() -> Unit): AgentBuilder =
        apply { this.tools = ToolRegistryScope().apply(block).build() }
    fun config(block: AgentConfig.() -> Unit): AgentBuilder = apply { config.block() }

    fun build(): Agent {
        val provider = llm
            ?: error("Agent requires an LlmProvider. 未配置 LLM 时绝不静默使用默认 Provider。")
        return if (tools.isNotEmpty()) {
            ReActAgent(llm = provider, persona = persona, tools = tools, config = config)
        } else {
            MinimalAgent(llm = provider, persona = persona, config = config)
        }
    }

    companion object {
        val DEFAULT_PERSONA = Persona(
            id = "default",
            name = "Assistant",
            systemPrompt = "You are a helpful assistant.",
        )
    }
}

/** 入口 DSL: Agent.builder() */
fun Agent.Companion.builder(): AgentBuilder = AgentBuilder()
