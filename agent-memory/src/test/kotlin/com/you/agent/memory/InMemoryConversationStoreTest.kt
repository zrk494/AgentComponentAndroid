package com.you.agent.memory

import com.you.agent.core.chat.Message
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class InMemoryConversationStoreTest {
    @Test
    fun `load unknown session returns empty list`() = runTest {
        val store = InMemoryConversationStore()
        assertTrue(store.load("s1").isEmpty())
    }

    @Test
    fun `append then load returns appended messages`() = runTest {
        val store = InMemoryConversationStore()
        val msgs = listOf(Message.user("hi"), Message.assistant("hello"))
        store.append("s1", msgs)
        assertEquals(msgs, store.load("s1"))
    }

    @Test
    fun `append twice accumulates in order`() = runTest {
        val store = InMemoryConversationStore()
        store.append("s1", listOf(Message.user("first")))
        store.append("s1", listOf(Message.assistant("resp1")))
        val loaded = store.load("s1")
        assertEquals(2, loaded.size)
        assertEquals("first", loaded[0].content)
        assertEquals("resp1", loaded[1].content)
    }

    @Test
    fun `sessions are isolated by id`() = runTest {
        val store = InMemoryConversationStore()
        store.append("s1", listOf(Message.user("a")))
        store.append("s2", listOf(Message.user("b")))
        assertEquals("a", store.load("s1")[0].content)
        assertEquals("b", store.load("s2")[0].content)
    }

    @Test
    fun `clear removes session`() = runTest {
        val store = InMemoryConversationStore()
        store.append("s1", listOf(Message.user("x")))
        store.clear("s1")
        assertTrue(store.load("s1").isEmpty())
    }
}
