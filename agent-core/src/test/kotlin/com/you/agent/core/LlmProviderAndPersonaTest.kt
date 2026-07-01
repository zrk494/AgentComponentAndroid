package com.you.agent.core

import com.you.agent.core.chat.ChatChunk
import com.you.agent.core.chat.ChatRequest
import com.you.agent.core.chat.ChatResponse
import com.you.agent.core.chat.Message
import com.you.agent.core.llm.LlmProvider
import com.you.agent.core.persona.Persona
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LlmProviderAndPersonaTest {
    private class FakeLlm(override val modelId: String = "fake") : LlmProvider {
        override suspend fun chat(request: ChatRequest): ChatResponse =
            ChatResponse(content = "echo:${request.messages.last().content}", model = modelId)
        override fun streamChat(request: ChatRequest): Flow<ChatChunk> = flowOf(ChatChunk("echo", done = true))
    }

    @Test
    fun `fake provider implements contract`() = runTest {
        val p = FakeLlm()
        val req = ChatRequest(model = "fake", messages = listOf(Message.user("hi")))
        assertEquals("echo:hi", p.chat(req).content)
    }

    @Test
    fun `persona defaults are empty`() {
        val persona = Persona(id = "p1", name = "N", systemPrompt = "sys")
        assertEquals(emptyMap<String, String>(), persona.traits)
        assertEquals(emptyList<String>(), persona.knowledgeSources)
        assertEquals(emptyList<String>(), persona.tools)
    }
}
