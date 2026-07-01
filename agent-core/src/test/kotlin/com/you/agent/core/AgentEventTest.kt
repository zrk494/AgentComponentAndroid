package com.you.agent.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AgentEventTest {
    @Test
    fun `config defaults`() {
        val cfg = AgentConfig()
        assertEquals(8, cfg.maxSteps)
        assertEquals(null, cfg.temperature)
        assertEquals(null, cfg.maxTokens)
    }

    @Test
    fun `event subtypes are distinct`() {
        val events: List<AgentEvent> = listOf(
            AgentEvent.Thought("t"),
            AgentEvent.ToolCall("c", mapOf("x" to 1)),
            AgentEvent.ToolResult("c", "out"),
            AgentEvent.Answer("a"),
            AgentEvent.Error(RuntimeException("e")),
        )
        assertTrue(events[0] is AgentEvent.Thought)
        assertTrue(events[3] is AgentEvent.Answer)
        assertTrue(events[4] is AgentEvent.Error)
    }
}
