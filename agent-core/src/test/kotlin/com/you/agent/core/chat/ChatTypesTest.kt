package com.you.agent.core.chat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChatTypesTest {
    @Test
    fun `message factory sets role`() {
        assertEquals(Message.Role.SYSTEM, Message.system("s").role)
        assertEquals(Message.Role.USER, Message.user("u").role)
        assertEquals(Message.Role.ASSISTANT, Message.assistant("a").role)
    }

    @Test
    fun `chat request carries model and messages`() {
        val req = ChatRequest(model = "m", messages = listOf(Message.user("hi")))
        assertEquals("m", req.model)
        assertEquals(1, req.messages.size)
        assertEquals(null, req.temperature)
        assertEquals(null, req.maxTokens)
    }

    @Test
    fun `chat response and chunk defaults`() {
        val resp = ChatResponse(content = "hello", model = "m")
        assertEquals("hello", resp.content)
        assertEquals(null, resp.finishReason)
        val chunk = ChatChunk(delta = "he")
        assertEquals(false, chunk.done)
    }
}
